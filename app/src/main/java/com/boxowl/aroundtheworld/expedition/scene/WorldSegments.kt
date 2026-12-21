package com.boxowl.aroundtheworld.expedition.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import com.boxowl.aroundtheworld.expedition.ScenePalette
import com.boxowl.aroundtheworld.expedition.arcade
import com.boxowl.aroundtheworld.expedition.bales
import com.boxowl.aroundtheworld.expedition.bigArch
import com.boxowl.aroundtheworld.expedition.clockTower
import com.boxowl.aroundtheworld.expedition.crane
import com.boxowl.aroundtheworld.expedition.dome
import com.boxowl.aroundtheworld.expedition.embankment
import com.boxowl.aroundtheworld.expedition.frac
import com.boxowl.aroundtheworld.expedition.glow
import com.boxowl.aroundtheworld.expedition.horizonHaze
import com.boxowl.aroundtheworld.expedition.lamppost
import com.boxowl.aroundtheworld.expedition.lighthouse
import com.boxowl.aroundtheworld.expedition.mast
import com.boxowl.aroundtheworld.expedition.minaret
import com.boxowl.aroundtheworld.expedition.mix
import com.boxowl.aroundtheworld.expedition.smoke
import com.boxowl.aroundtheworld.expedition.spire
import com.boxowl.aroundtheworld.expedition.train
import com.boxowl.aroundtheworld.expedition.tunnel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The ten world segments of chapter 1 (P07). Every decorative object lives at a
 * fixed world X with a stable procedural seed, so nothing rebuilds or shifts when
 * the camera moves; neighbours share anchor edges (ground profile, sea bands
 * butt-jointed at anchors), which keeps joints constructive instead of blended.
 */

/** Draw context: converts world coordinates to screen pixels for one camera frame. */
private class Ctx(
    val d: DrawScope,
    val layout: WorldLayout,
    val cam: Float,
    val viewW: Float,
    val p: ScenePalette,
    val pairedTravellers: Boolean,
) {
    val h: Float = d.size.height
    fun sx(wx: Float, layer: SceneLayer): Float =
        (JourneyCamera.HERO_FRACTION * viewW + (wx - cam) * layer.parallax) * h
    fun gy(wx: Float): Float = TerrainProfile.groundYAt(layout, wx) * h
    fun anchor(i: Int): Float = layout.anchorX(i)
}

private fun hash(seed: Int, index: Int, salt: Double): Float =
    frac(sin((index + seed * 37) * salt) * 43758.5453)

private const val S = SEGMENT_LENGTH

/** Solid ground strip whose top edge follows the terrain profile (NEAR layer). */
private fun Ctx.groundStrip(x0: Float, x1: Float, color: Color) {
    val path = Path()
    val steps = 28
    for (s in 0..steps) {
        val wx = x0 + (x1 - x0) * s / steps
        val x = sx(wx, SceneLayer.NEAR)
        val y = gy(wx)
        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.lineTo(sx(x1, SceneLayer.NEAR), h)
    path.lineTo(sx(x0, SceneLayer.NEAR), h)
    path.close()
    d.drawPath(path, color)
}

/** Accent line along the terrain profile (platform edge, snow line, deck edge). */
private fun Ctx.edgeLine(x0: Float, x1: Float, color: Color, alpha: Float) {
    if (alpha <= 0f) return
    val path = Path()
    val steps = 28
    for (s in 0..steps) {
        val wx = x0 + (x1 - x0) * s / steps
        val x = sx(wx, SceneLayer.NEAR)
        val y = gy(wx) + h * 0.008f
        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    d.drawPath(path, color, alpha = alpha, style = Stroke(width = h * 0.006f))
}

/** Lighter winding road ribbon weaving along the ground's top edge (P08). */
private fun Ctx.roadRibbon(x0: Float, x1: Float, color: Color) {
    fun inset(wx: Float) = h * (0.004f + 0.004f * (1f + sin(wx * 3.7f + 0.9f)))
    val path = Path()
    val steps = 60
    // Keep both verges centred on the track as it fades into the adjoining terrain.
    fun edge(s: Int, side: Float) {
        val wx = x0 + (x1 - x0) * s / steps
        val width = h * (0.0175f + 0.0035f * sin(wx * 2.3f + 2.1f))
        val t = (minOf(s, steps - s) / 7f).coerceAtMost(1f)
        val taper = t * t * (3f - 2f * t)
        val x = sx(wx, SceneLayer.NEAR)
        val y = gy(wx) + inset(wx) + width * 0.5f * (1f + side * taper)
        if (s == 0 && side < 0f) path.moveTo(x, y) else path.lineTo(x, y)
    }
    for (s in 0..steps) edge(s, -1f)
    for (s in steps - 1 downTo 1) edge(s, 1f)
    path.close()
    d.drawPath(path, color)
}

/** Haycocks, bushes and rocks scattered on the terrain profile, seeded (P08). */
private fun Ctx.scatterW(x0: Float, x1: Float, color: Color, seed: Int) {
    var wx = x0 + 0.05f * hash(seed, 0, 3.3)
    var i = 0
    while (wx < x1) {
        val x = sx(wx, SceneLayer.NEAR)
        val g = gy(wx)
        when ((hash(seed, i, 5.1) * 3f).toInt()) {
            0 -> {
                // Haycock: a small dome with a pointed top.
                val r = h * (0.02f + 0.012f * hash(seed, i, 7.7))
                d.drawPath(Path().apply {
                    moveTo(x - r, g)
                    quadraticTo(x - r * 0.7f, g - r * 1.5f, x, g - r * 1.7f)
                    quadraticTo(x + r * 0.7f, g - r * 1.5f, x + r, g)
                    close()
                }, color)
            }
            1 -> {
                // Bush: a low two-lobed clump.
                val r = h * (0.014f + 0.01f * hash(seed, i, 9.3))
                d.drawCircle(color, r, Offset(x - r * 0.5f, g - r * 0.6f))
                d.drawCircle(color, r * 0.8f, Offset(x + r * 0.6f, g - r * 0.5f))
            }
            else -> {
                // Rock: a small angular shard.
                val r = h * (0.012f + 0.01f * hash(seed, i, 11.9))
                d.drawPath(Path().apply {
                    moveTo(x - r, g)
                    lineTo(x - r * 0.4f, g - r * (0.8f + 0.5f * hash(seed, i, 13.1)))
                    lineTo(x + r * 0.3f, g - r * 0.6f)
                    lineTo(x + r, g)
                    close()
                }, color)
            }
        }
        wx += 0.13f + 0.14f * hash(seed, i, 4.4)
        i++
    }
}

/**
 * Roofline strip anchored in world coordinates: gable, mansard and parapet
 * houses of varying heights, optional chimneys and an occasional spire.
 */
private fun Ctx.roofsW(
    layer: SceneLayer, x0: Float, x1: Float, gyFrac: Float, baseHFrac: Float,
    color: Color, seed: Int, chimneys: Boolean, taperEnd: Boolean = false, sparse: Boolean = false,
) {
    val gyPx = gyFrac * h
    // Connect dense blocks to the street below the undulating foreground.
    // Isolated houses already sit on the departure hills.
    if (pairedTravellers && !sparse) {
        val left = sx(x0, layer)
        val top = gyPx - 0.003f * h
        d.drawRect(color, Offset(left, top), Size(sx(x1, layer) - left, 0.72f * h - top))
    }
    var wx = x0
    var i = 0
    while (wx < x1) {
        val wd = 0.11f * (0.75f + 0.3f * hash(seed, i, 3.31)) * h * layer.parallax
        if (!sparse || hash(seed, i, 4.77) > 0.4f) {
            val taper = if (taperEnd) 1f - 0.55f * ((wx - x0) / (x1 - x0)).coerceIn(0f, 1f) else 1f
            val hh = baseHFrac * h * taper * (0.7f + 0.5f * hash(seed, i, 7.13))
            val x = sx(wx, layer)
            d.drawRect(color, topLeft = Offset(x, gyPx - hh), size = Size(wd, hh))
            when ((hash(seed, i, 9.17) * 3f).toInt()) {
                0 -> d.drawPath(Path().apply {
                    moveTo(x - wd * 0.06f, gyPx - hh)
                    lineTo(x + wd * 0.5f, gyPx - hh - wd * 0.28f)
                    lineTo(x + wd * 1.06f, gyPx - hh)
                    close()
                }, color)
                1 -> d.drawPath(Path().apply {
                    moveTo(x - wd * 0.02f, gyPx - hh)
                    lineTo(x + wd * 0.22f, gyPx - hh - wd * 0.18f)
                    lineTo(x + wd * 0.78f, gyPx - hh - wd * 0.18f)
                    lineTo(x + wd * 1.02f, gyPx - hh)
                    close()
                }, color)
                else -> d.drawRect(color, topLeft = Offset(x - wd * 0.02f, gyPx - hh - wd * 0.05f),
                    size = Size(wd * 1.04f, wd * 0.06f))
            }
            if (chimneys) {
                val count = (hash(seed, i, 6.47) * 3f).toInt()
                for (ch in 0 until count) {
                    val cx = x + wd * (0.2f + 0.5f * hash(seed + ch, i, 4.53))
                    d.drawRect(color, topLeft = Offset(cx, gyPx - hh - wd * 0.28f - hh * 0.1f),
                        size = Size(wd * 0.09f, hh * 0.14f + wd * 0.2f))
                }
                if (hash(seed, i, 11.31) > 0.9f) {
                    d.drawRect(color, topLeft = Offset(x + wd * 0.46f, gyPx - hh - hh * 0.5f),
                        size = Size(wd * 0.06f, hh * 0.5f))
                    d.drawPath(Path().apply {
                        moveTo(x + wd * 0.42f, gyPx - hh - hh * 0.5f)
                        lineTo(x + wd * 0.49f, gyPx - hh - hh * 0.66f)
                        lineTo(x + wd * 0.56f, gyPx - hh - hh * 0.5f)
                        close()
                    }, color)
                }
            }
        }
        wx += 0.11f * (0.75f + 0.3f * hash(seed, i, 3.31)) * (if (sparse) 2.1f else 1.02f)
        i++
    }
}

// Sample the same quadratic Bézier as the hill outline. The control point
// sits above the crest, so using it as a tree base leaves gaps in the sky.
private fun Path.crestTrees(start: Offset, control: Offset, end: Offset, amp: Float, hill: Int) {
    val count = 3 + (hash(32, hill, 4.7) * 3f).toInt()
    repeat(count) { i ->
        val t = 0.22f + 0.56f * (i + hash(hill, i, 3.1)) / count
        val u = 1f - t
        val foot = start * (u * u) + control * (2f * u * t) + end * (t * t)
        val height = amp * (0.09f + 0.14f * hash(hill, i, 7.7))
        val base = foot.y + height * 0.22f
        moveTo(foot.x - height * 0.36f, base)
        lineTo(foot.x, foot.y - height)
        lineTo(foot.x + height * 0.36f, base)
        close()
    }
}

/**
 * Rolling ridge spanning a world interval (P08): a main crest line of varying
 * peaks, a lower foothill spur in front of it, and small conifer teeth along
 * the crests — instead of the plain repeated humps of P07. Ends at the baseline.
 */
private fun Ctx.humpsW(
    layer: SceneLayer, x0: Float, x1: Float, gyFrac: Float, ampFrac: Float,
    seed: Double, color: Color, conifers: Boolean = true,
) {
    val gyPx = gyFrac * h
    val amp = ampFrac * h
    val peaks = mutableListOf<Offset>()
    val teeth = Path()
    val path = Path()
    var wx = x0
    var k = 0
    path.moveTo(sx(wx, layer), gyPx + 2f)
    while (wx < x1) {
        val segW = 0.4f * (0.7f + 0.6f * frac(sin(seed + k * 5.7) * 43.1))
        val peakY = gyPx - amp * (0.5f + 0.5f * frac(sin(seed + k * 9.3) * 71.7))
        val peakX = sx(wx + segW * (0.35f + 0.3f * frac(sin(seed + k * 3.9) * 19.3)), layer)
        val control = Offset(peakX, peakY - amp * 0.35f)
        val end = Offset(sx(wx + segW, layer), gyPx)
        path.quadraticTo(control.x, control.y, end.x, end.y)
        if (!pairedTravellers) {
            peaks += Offset(peakX, peakY)
        } else if (conifers) {
            val start = Offset(sx(wx, layer), if (k == 0) gyPx + 2f else gyPx)
            teeth.crestTrees(start, control, end, amp, k)
        }
        wx += segW
        k++
    }
    path.lineTo(sx(x1, layer), h)
    path.lineTo(sx(x0, layer), h)
    path.close()
    d.drawPath(path, color)
    // Foothill spur: a second, lower ridge with its own rhythm.
    val spur = Path()
    var swx = x0
    var sk = 0
    spur.moveTo(sx(swx, layer), gyPx + 2f)
    while (swx < x1) {
        val segW = 0.27f * (0.7f + 0.6f * frac(sin(seed * 1.7 + sk * 7.1) * 29.7))
        val peakY = gyPx - amp * 0.45f * (0.5f + 0.5f * frac(sin(seed * 1.7 + sk * 11.3) * 53.9))
        spur.quadraticTo(sx(swx + segW * 0.5f, layer), peakY - amp * 0.2f, sx(swx + segW, layer), gyPx)
        swx += segW
        sk++
    }
    spur.lineTo(sx(x1, layer), h)
    spur.lineTo(sx(x0, layer), h)
    spur.close()
    d.drawPath(spur, color)
    if (!conifers) return
    // Original v1 conifers.
    peaks.forEachIndexed { pi, peak ->
        val n = 2 + (frac(sin(seed + pi * 13.7) * 91.3) * 2.9).toInt()
        for (ti in 0 until n) {
            val tx = peak.x + (frac(sin(seed + pi * 7.3 + ti * 3.1) * 61.7) - 0.5f) * amp * 0.9f
            val th = amp * (0.10f + 0.10f * frac(sin(seed + pi * 5.9 + ti * 7.7) * 37.1))
            val ty = peak.y + amp * 0.18f
            teeth.moveTo(tx - th * 0.45f, ty)
            teeth.lineTo(tx, ty - th)
            teeth.lineTo(tx + th * 0.45f, ty)
            teeth.close()
        }
    }
    d.drawPath(teeth, color)
}

/** Jagged mountain ridge with snow caps, anchored in world coordinates. */
private fun Ctx.peaksW(layer: SceneLayer, x0: Float, x1: Float, gyFrac: Float, ampFrac: Float, seed: Double, color: Color, snow: Color) {
    val gyPx = gyFrac * h
    val amp = ampFrac * h
    val tops = mutableListOf<Pair<Offset, Float>>()
    val path = Path()
    var wx = x0
    var k = 0
    path.moveTo(sx(wx, layer), gyPx)
    while (wx < x1) {
        val peakH = amp * (0.55f + 0.45f * frac(sin(seed + k * 7.9) * 51.3))
        val peakWx = wx + 0.18f * (0.45f + 0.55f * frac(sin(seed + k * 3.3) * 77.1))
        path.lineTo(sx(peakWx, layer), gyPx - peakH)
        tops += Offset(sx(peakWx, layer), gyPx - peakH) to peakH
        val valleyY = gyPx - amp * 0.3f * (0.4f + 0.6f * frac(sin(seed + k * 5.1) * 23.7))
        wx = peakWx + 0.14f * (0.45f + 0.55f * frac(sin(seed + k * 9.7) * 41.3))
        path.lineTo(sx(wx, layer), valleyY)
        k++
    }
    path.lineTo(sx(x1, layer), gyPx)
    path.lineTo(sx(x1, layer), h)
    path.lineTo(sx(x0, layer), h)
    path.close()
    d.drawPath(path, color)
    for ((top, ph) in tops) {
        d.drawPath(Path().apply {
            moveTo(top.x - ph * 0.26f, top.y + ph * 0.3f)
            lineTo(top.x, top.y)
            lineTo(top.x + ph * 0.26f, top.y + ph * 0.3f)
            lineTo(top.x + ph * 0.14f, top.y + ph * 0.36f)
            lineTo(top.x, top.y + ph * 0.27f)
            lineTo(top.x - ph * 0.17f, top.y + ph * 0.38f)
            close()
        }, snow)
    }
}

/**
 * Water band with a dissolving top edge. Ends can taper horizontally into the
 * horizon haze, or butt-joint exactly (taper 0) with a neighbouring water band.
 */
private fun Ctx.seaW(
    layer: SceneLayer, x0: Float, x1: Float, topFrac: Float, bottomFrac: Float,
    color: Color, taperStart: Float = 0.25f, taperEnd: Float = 0.25f,
) {
    val xa = sx(x0, layer)
    val xb = sx(x1, layer)
    val top = topFrac * h
    val bottom = bottomFrac * h
    val ts = taperStart * h * layer.parallax
    val te = taperEnd * h * layer.parallax
    d.drawRect(
        Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.45f to color, startY = top, endY = bottom),
        topLeft = Offset(xa + ts, top),
        size = Size((xb - te) - (xa + ts), bottom - top),
    )
    val taperTop = top + (bottom - top) * 0.2f
    if (ts > 0f) {
        d.drawRect(
            Brush.horizontalGradient(0f to color.copy(alpha = 0f), 1f to color, startX = xa, endX = xa + ts),
            topLeft = Offset(xa, taperTop),
            size = Size(ts, bottom - taperTop),
        )
    }
    if (te > 0f) {
        d.drawRect(
            Brush.horizontalGradient(0f to color, 1f to color.copy(alpha = 0f), startX = xb - te, endX = xb),
            topLeft = Offset(xb - te, taperTop),
            size = Size(te, bottom - taperTop),
        )
    }
}

/** Telegraph poles with sagging wires; broken rhythm, lean and gaps (P08). */
private fun Ctx.telegraphW(x0: Float, x1: Float, color: Color) {
    val sw = h * 0.007f
    val tops = mutableListOf<Offset>()
    var wx = x0
    var i = 0
    while (wx < x1) {
        if (hash(97, i, 6.1) > 0.12f) { // an occasional missing pole
            val x = sx(wx, SceneLayer.NEAR)
            val g = gy(wx)
            val hgt = h * (0.15f + 0.07f * hash(97, i, 3.7))
            val lean = (hash(97, i, 8.9) - 0.5f) * hgt * 0.12f
            d.drawLine(color, Offset(x, g), Offset(x + lean, g - hgt), strokeWidth = sw)
            d.drawLine(color, Offset(x + lean - hgt * 0.12f, g - hgt * 0.85f),
                Offset(x + lean + hgt * 0.12f, g - hgt * 0.85f), strokeWidth = sw)
            tops += Offset(x + lean, g - hgt * 0.85f)
        }
        wx += 0.22f + 0.16f * hash(97, i, 5.3)
        i++
    }
    for (j in 0 until tops.size - 1) {
        val a0 = tops[j]
        val b0 = tops[j + 1]
        d.drawPath(Path().apply {
            moveTo(a0.x, a0.y)
            quadraticTo((a0.x + b0.x) / 2, maxOf(a0.y, b0.y) + h * 0.035f, b0.x, b0.y)
        }, color, style = Stroke(width = sw * 0.6f))
    }
}

/** Low fence following the terrain profile; uneven posts and an occasional gap. */
private fun Ctx.fenceW(x0: Float, x1: Float, color: Color) {
    val sw = h * 0.005f
    var wx = x0
    var i = 0
    val rail = Path()
    var railOpen = false
    while (wx <= x1) {
        val gap = hash(71, i, 4.9) < 0.1f
        if (!gap) {
            val x = sx(wx, SceneLayer.NEAR)
            val g = gy(wx)
            val hgt = h * (0.03f + 0.012f * hash(71, i, 7.3))
            d.drawLine(color, Offset(x, g), Offset(x, g - hgt), strokeWidth = sw)
            if (railOpen) rail.lineTo(x, g - hgt * 0.9f) else rail.moveTo(x, g - hgt * 0.9f)
            railOpen = true
        } else {
            railOpen = false
        }
        wx += 0.055f + 0.03f * hash(71, i, 3.1)
        i++
    }
    d.drawPath(rail, color, style = Stroke(width = sw))
}

/** Railing following a surface profile (promenade, deck) in the NEAR layer. */
private fun Ctx.railingW(x0: Float, x1: Float, hgtFrac: Float, color: Color) {
    val sw = h * 0.006f
    val steps = 28
    for (rail in listOf(1f, 0.5f)) {
        val path = Path()
        for (s in 0..steps) {
            val wx = x0 + (x1 - x0) * s / steps
            val x = sx(wx, SceneLayer.NEAR)
            val y = gy(wx) - hgtFrac * h * rail
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        d.drawPath(path, color, style = Stroke(width = sw))
    }
    var wx = x0
    while (wx <= x1) {
        val x = sx(wx, SceneLayer.NEAR)
        val g = gy(wx)
        d.drawLine(color, Offset(x, g), Offset(x, g - hgtFrac * h), strokeWidth = sw)
        wx += 0.07f
    }
}

/** Sparse warm windows over a world interval; lit only at dusk and night. */
private fun Ctx.windowsW(layer: SceneLayer, x0: Float, x1: Float, bandTopFrac: Float, bandBottomFrac: Float, seed: Int) {
    if (p.lightAlpha <= 0f) return
    var wx = x0
    var i = 0
    while (wx < x1) {
        if (hash(seed, i, 5.77) >= 0.45f) {
            val x = sx(wx, layer)
            val y = (bandTopFrac + (bandBottomFrac - bandTopFrac) * hash(seed, i, 8.41)) * h
            d.drawRect(p.light, topLeft = Offset(x, y), size = Size(h * 0.008f, h * 0.012f),
                alpha = 0.5f * p.lightAlpha)
        }
        wx += 0.035f
        i++
    }
}

/** A row of warm port lights along a pier, lit at dusk and night. */
private fun Ctx.pierLightsW(layer: SceneLayer, x0: Float, x1: Float, yFrac: Float) {
    if (p.lightAlpha <= 0f) return
    var wx = x0
    while (wx <= x1) {
        d.glow(sx(wx, layer), yFrac * h, h * 0.007f, p, 1f)
        wx += (x1 - x0) / 7f
    }
}

/** Two or three distant gulls per world interval, only by day and dusk. */
private fun Ctx.birdsW(layer: SceneLayer, x0: Float, x1: Float, seed: Int) {
    if (p.starAlpha > 0.4f) return
    val col = lerp(p.far, p.skyTop, 0.3f)
    for (i in 0..2) {
        val wx = x0 + (x1 - x0) * (0.2f + 0.6f * hash(seed, i, 7.7))
        val bx = sx(wx, layer)
        val by = h * (0.16f + 0.12f * hash(seed, i, 3.1))
        val wing = Stroke(width = h * 0.004f, cap = StrokeCap.Round)
        d.drawArc(col, 205f, 55f, useCenter = false, topLeft = Offset(bx - h * 0.024f, by),
            size = Size(h * 0.024f, h * 0.02f), alpha = 0.55f, style = wing)
        d.drawArc(col, 280f, 55f, useCenter = false, topLeft = Offset(bx, by),
            size = Size(h * 0.024f, h * 0.02f), alpha = 0.55f, style = wing)
    }
}

/**
 * Near water surface (P08): a gradient fill to the bottom of the screen, two
 * seeded crest rows with varying scallops, and world-seeded glints. The surface
 * moves only with the camera — in a still world it is frozen.
 */
private fun Ctx.waterFrontW(
    x0: Float, x1: Float, topFrac: Float, color: Color, fadeAtBow: Boolean = false,
) {
    val y0 = topFrac * h
    val xa = sx(x0, SceneLayer.NEAR)
    val xb = sx(x1, SceneLayer.NEAR)
    // The deck is lower than the basin horizon. Dissolve the surface into
    // the roadstead behind the bow instead of cutting it off above the rail.
    val fill = if (fadeAtBow) {
        Brush.horizontalGradient(
            listOf(color, color.copy(alpha = 0f)), startX = xb - 0.32f * h, endX = xb,
        )
    } else {
        Brush.verticalGradient(0f to color.copy(alpha = 0.55f), 0.25f to color, startY = y0, endY = h)
    }
    d.drawRect(
        fill,
        topLeft = Offset(xa, y0), size = Size(xb - xa, h - y0),
    )
    for (row in 0..1) {
        val y = y0 + h * (0.004f + 0.02f * row)
        val path = Path()
        var wx = x0
        var i = row * 31
        path.moveTo(sx(wx, SceneLayer.NEAR), y)
        while (wx < x1) {
            val w = 0.07f + 0.06f * hash(23 + row, i, 3.7)
            val amp = h * (0.008f + 0.008f * hash(23 + row, i, 5.3))
            path.quadraticTo(sx(wx + w / 2, SceneLayer.NEAR), y - amp, sx(wx + w, SceneLayer.NEAR), y)
            wx += w
            i++
        }
        d.drawPath(path, lerp(color, Color.White, 0.25f), alpha = 0.5f - row * 0.15f,
            style = Stroke(width = h * 0.005f, cap = StrokeCap.Round))
    }
    glintsW(SceneLayer.NEAR, x0, x1, topFrac + 0.012f, p.celestial, 0.25f + p.lightAlpha * 0.5f)
}

/** Boarding gangway (P08): plank walkway on piles over open water, with rails. */
private fun Ctx.gangwayW(x0: Float, x1: Float, color: Color) {
    val wood = lerp(color, Color(0xFF8A6B4A), 0.22f)
    // Piles reaching from the walkway underside down into the water.
    var wx = x0 + 0.04f
    var i = 0
    while (wx < x1) {
        val x = sx(wx, SceneLayer.NEAR)
        d.drawLine(color, Offset(x, gy(wx) + h * 0.02f), Offset(x, 0.97f * h), strokeWidth = h * 0.009f)
        wx += 0.09f + 0.03f * hash(61, i, 3.3)
        i++
    }
    // Plank walkway following the terrain profile.
    val path = Path()
    val steps = 24
    for (s in 0..steps) {
        val wx2 = x0 + (x1 - x0) * s / steps
        val x = sx(wx2, SceneLayer.NEAR)
        val y = gy(wx2)
        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    for (s in steps downTo 0) {
        val wx2 = x0 + (x1 - x0) * s / steps
        path.lineTo(sx(wx2, SceneLayer.NEAR), gy(wx2) + h * 0.02f)
    }
    path.close()
    d.drawPath(path, wood)
    // Cross planks.
    var wx3 = x0 + 0.02f
    var j = 0
    while (wx3 < x1 - 0.01f) {
        val x = sx(wx3, SceneLayer.NEAR)
        val g = gy(wx3)
        d.drawLine(lerp(wood, Color.Black, 0.35f), Offset(x, g + h * 0.002f), Offset(x, g + h * 0.02f),
            strokeWidth = h * 0.003f)
        wx3 += 0.045f + 0.015f * hash(67, j, 4.1)
        j++
    }
    railingW(x0 + 0.01f, x1 - 0.01f, 0.05f, color)
}

/**
 * The near side of the hero's own ship (P08): deck lip along the terrain
 * profile, a rounded bow at [x0] and a rounded stern at [x1], porthole row and
 * a boot stripe at the waterline. Open water shows below the hull.
 */
private fun Ctx.shipHullW(x0: Float, x1: Float, color: Color) {
    val bottom = 0.95f * h
    val waterline = 0.93f * h
    val hull = Path()
    val steps = 24
    for (s in 0..steps) {
        val wx = x0 + (x1 - x0) * s / steps
        val x = sx(wx, SceneLayer.NEAR)
        val y = gy(wx)
        if (s == 0) hull.moveTo(x, y) else hull.lineTo(x, y)
    }
    hull.quadraticTo(sx(x1 + 0.04f, SceneLayer.NEAR), gy(x1) + h * 0.07f, sx(x1 - 0.05f, SceneLayer.NEAR), bottom)
    hull.lineTo(sx(x0 + 0.07f, SceneLayer.NEAR), bottom)
    hull.quadraticTo(sx(x0 - 0.03f, SceneLayer.NEAR), gy(x0) + h * 0.06f, sx(x0, SceneLayer.NEAR), gy(x0))
    hull.close()
    d.drawPath(hull, color)
    d.drawLine(lerp(color, Color.White, 0.3f), Offset(sx(x0 + 0.05f, SceneLayer.NEAR), waterline),
        Offset(sx(x1 - 0.03f, SceneLayer.NEAR), waterline), strokeWidth = h * 0.005f, alpha = 0.5f)
    val port = if (p.lightAlpha > 0f) p.light else lerp(color, Color.White, 0.35f)
    val pa = if (p.lightAlpha > 0f) 0.8f * p.lightAlpha else 0.4f
    var wx = x0 + 0.1f
    while (wx < x1 - 0.08f) {
        d.drawCircle(port, h * 0.006f, Offset(sx(wx, SceneLayer.NEAR), 0.865f * h), alpha = pa)
        wx += 0.09f
    }
}

/** Wave scallop rows on open water, anchored in world coordinates. */
private fun Ctx.wavesW(layer: SceneLayer, x0: Float, x1: Float, yFrac: Float, color: Color) {
    val y = yFrac * h
    val stepPx = 0.1f * h * layer.parallax
    val path = Path()
    var wx = x0
    path.moveTo(sx(wx, layer), y)
    while (wx < x1) {
        path.quadraticTo(sx(wx + 0.05f, layer), y - h * 0.02f, sx(wx + 0.1f, layer), y)
        wx += 0.1f
    }
    d.drawPath(path, color, style = Stroke(width = h * 0.006f, cap = StrokeCap.Round))
    if (stepPx <= 0f) return
}

/** Sun/moon glints on water, seeded by world position. */
private fun Ctx.glintsW(layer: SceneLayer, x0: Float, x1: Float, yTopFrac: Float, color: Color, a: Float) {
    if (a <= 0f) return
    var wx = x0
    var i = 0
    while (wx < x1) {
        if (hash(53, i, 4.77) > 0.35f) {
            val x = sx(wx, layer)
            val y = (yTopFrac + 0.09f * hash(53, i, 9.13)) * h
            d.drawLine(color, Offset(x, y), Offset(x + h * 0.025f, y),
                strokeWidth = h * 0.004f, cap = StrokeCap.Round, alpha = 0.5f * a)
        }
        wx += 0.11f
        i++
    }
}

/** Layered cloud banks drifting with the far layer, seeded by world position. */
private fun Ctx.cloudsW(layer: SceneLayer, x0: Float, x1: Float, color: Color) {
    var wx = x0
    var i = 0
    while (wx < x1) {
        val cx = sx(wx, layer)
        val cy = h * (0.09f + 0.15f * hash(71, i, 3.3))
        val wd = h * (0.14f + 0.09f * hash(71, i, 5.9))
        d.cloudBank(cx, cy, wd, color, seed = wx)
        wx += 1.1f + 0.5f * hash(71, i, 7.7)
        i++
    }
}

// One shared sky across segment boundaries. Each bank keeps its position
// when panning, even as the first visible segment changes.
private fun Ctx.panoramaClouds() {
    val tint = lerp(p.skyBottom, Color.White, 0.54f)
    val opacity = 0.44f - 0.33f * p.starAlpha
    val spacing = 1.65f
    val first = floor((cam - JourneyCamera.HERO_FRACTION * viewW / SceneLayer.FAR.parallax) / spacing).toInt() - 1
    val last = floor((cam + (1f - JourneyCamera.HERO_FRACTION) * viewW / SceneLayer.FAR.parallax) / spacing).toInt()
    for (i in first..last) {
        val x = sx((i + 0.14f * hash(73, i, 3.2)) * spacing, SceneLayer.FAR)
        val y = h * (0.24f + 0.13f * hash(73, i, 5.9))
        val width = h * (0.20f + 0.13f * hash(73, i, 8.3))
        val rise = h * (0.028f + 0.045f * hash(73, i, 4.1))
        val peak = x + width * (0.32f + 0.34f * hash(73, i, 7.7))
        val bank = Path().apply {
            moveTo(x, y)
            quadraticTo(x + width * 0.09f, y - rise * 0.4f, peak - width * 0.14f, y - rise * 0.39f)
            cubicTo(peak - width * 0.06f, y - rise, peak + width * 0.05f, y - rise,
                peak + width * 0.13f, y - rise * 0.48f)
            quadraticTo(peak + width * 0.23f, y - rise * 0.63f, x + width * 0.89f, y - rise * 0.2f)
            lineTo(x + width, y)
            quadraticTo(peak, y + rise * 0.12f, x, y)
            close()
        }
        d.drawPath(bank, Brush.verticalGradient(
            listOf(tint, tint.copy(alpha = 0.25f)), startY = y - rise, endY = y,
        ), alpha = opacity)
        d.drawLine(tint, Offset(x + width * 0.18f, y + rise * 0.18f),
            Offset(peak + width * 0.06f, y + rise * 0.18f),
            strokeWidth = h * 0.004f, cap = StrokeCap.Round, alpha = opacity * 0.6f)
    }
}

// --- Segments ---------------------------------------------------------------

private fun Ctx.londonPlatform(origin: Float) {
    val x = sx(origin, SceneLayer.NEAR)
    // Include the smoke drifting beyond the end of the canopy.
    if (x + 0.1f * h < 0f) return
    val ground = gy(origin)
    fun at(dx: Float, up: Float) = Offset(x + dx * h, ground - up * h)
    val iron = p.near
    steamEngine(origin - 0.315f, 0.18f)

    // Riveted canopy above the engine. Its clock is a painted station landmark.
    d.drawLine(iron, at(-0.43f, 0f), at(-0.43f, 0.44f), h * 0.019f)
    d.drawLine(iron, at(-0.43f, 0.26f), at(-0.28f, 0.405f), h * 0.009f)
    d.drawLine(iron, at(-0.56f, 0.465f), at(-0.045f, 0.465f), h * 0.023f)
    d.drawLine(iron, at(-0.56f, 0.405f), at(-0.045f, 0.405f), h * 0.012f)
    for (i in 0 until 10) {
        val left = -0.55f + i * 0.05f
        val up = if (i % 2 == 0) 0.405f else 0.465f
        d.drawLine(iron, at(left, up), at(left + 0.05f, 0.87f - up), h * 0.006f)
    }
    val clock = at(-0.12f, 0.315f)
    d.drawLine(iron, at(-0.12f, 0.41f), clock, h * 0.009f)
    d.drawCircle(iron, h * 0.057f, clock)
    d.drawCircle(p.light, h * 0.046f, clock)
    for (hour in 0 until 12) {
        val angle = hour * PI / 6
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        val inner = if (hour % 3 == 0) 0.034f else 0.039f
        d.drawLine(iron, clock + direction * (inner * h), clock + direction * (0.043f * h), 0.003f * h)
    }
    d.drawLine(iron, clock, at(-0.14f, 0.327f), h * 0.006f, StrokeCap.Round)
    d.drawLine(iron, clock, at(-0.12f, 0.349f), h * 0.005f, StrokeCap.Round)
    d.drawCircle(iron, h * 0.005f, clock)
}

// The fittings share the coordinate system of DrawScope.train, including
// the cab window and the centres of its three driving wheels.
private fun Ctx.steamEngine(wx: Float, scale: Float) {
    val x = sx(wx, SceneLayer.NEAR)
    val ground = gy(wx)
    val unit = scale * h
    fun at(dx: Float, up: Float) = Offset(x + dx * unit, ground - up * unit)
    val brass = lerp(p.near, p.light, 0.52f)
    val iron = lerp(p.near, p.mid, 0.32f)
    d.train(x, ground, scale, iron, p, 1f)

    // Overhanging roof, window frame, boiler bands and flared chimney lip.
    d.drawLine(p.near, at(-0.43f, 0.85f), at(0.08f, 0.85f), unit * 0.06f)
    d.drawRect(brass, at(-0.295f, 0.755f), Size(0.17f * unit, 0.18f * unit),
        style = Stroke(width = 0.025f * unit))
    d.drawRect(p.skyBottom, at(-0.28f, 0.74f), Size(0.14f * unit, 0.15f * unit),
        alpha = (1f - p.lightAlpha) * 0.65f)
    for (band in listOf(0.2f, 0.62f)) {
        d.drawLine(brass, at(band, 0.58f), at(band, 0.24f), unit * 0.026f)
    }
    d.drawLine(p.near, at(0.71f, 0.82f), at(0.93f, 0.82f), unit * 0.06f)
    val lamp = at(0.95f, 0.46f)
    d.drawCircle(brass, 0.065f * unit, lamp)
    d.glow(lamp.x, lamp.y, 0.045f * unit, p, 1f)

    fun hub(i: Int) = at(0.02f + 0.36f * i, 0.11f)
    for (i in 0..2) {
        d.drawCircle(brass, unit * 0.085f, hub(i), style = Stroke(unit * 0.017f))
        d.drawCircle(brass, unit * 0.028f, hub(i))
    }
    d.drawLine(brass, hub(0), hub(2), unit * 0.022f, StrokeCap.Round)
}

private fun Ctx.seg0London(layer: SceneLayer) {
    val a0 = anchor(0)
    val a1 = anchor(1)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            if (!pairedTravellers) cloudsW(layer, a0 - 2.2f, a1 + 1.6f, lerp(p.skyBottom, Color.White, 0.35f))
            roofsW(layer, a0 - 3.2f, a1 + 0.4f, 0.64f, 0.14f, far, seed = 3, chimneys = true, taperEnd = true)
            d.spire(sx(a0 - 0.7f, layer), 0.64f * h, 0.32f * h, far)
            d.clockTower(sx(a0 + 0.42f, layer), 0.64f * h, 0.26f * h, far, p, 1f)
        }
        SceneLayer.MID -> {
            roofsW(layer, a0 - 1.2f, a1 + 0.1f, 0.665f, 0.17f, mid, seed = 11, chimneys = true, taperEnd = true)
            d.bigArch(sx(a0 + 0.12f, layer), 0.665f * h, 0.42f * h, 0.2f * h, mid)
            windowsW(layer, a0 - 1.0f, a1, 0.55f, 0.65f, seed = 5)
        }
        SceneLayer.NEAR -> {
            groundStrip(a0 - 0.6f, a1 + 0.05f, near)
            // Platform edge catching the lamplight.
            edgeLine(a0 - 0.6f, a0 + 1.0f, lerp(near, p.light, 0.35f), 0.35f * p.lightAlpha.coerceAtLeast(0.25f))
            if (pairedTravellers) {
                londonPlatform(a0)
            } else {
                d.train(sx(a0 - 0.15f, layer), gy(a0 - 0.15f), 0.26f, near, p, 1f)
                d.lamppost(sx(a0 - 0.35f, layer), gy(a0 - 0.35f), 0.26f * h, near, p, 1f)
            }
            val firstLamp = a0 + if (pairedTravellers) 0.45f else 0.3f
            d.lamppost(sx(firstLamp, layer), gy(firstLamp), 0.21f * h, near, p, 1f)
            d.lamppost(sx(a0 + 0.85f, layer), gy(a0 + 0.85f), 0.19f * h, near, p, 1f)
            d.tree(sx(a1 - 0.2f, layer), gy(a1 - 0.2f), 0.12f * h, near, seed = a1 - 0.2f)
        }
    }
}

private fun Ctx.seg1Departure(layer: SceneLayer) {
    val a1 = anchor(1)
    val a2 = anchor(2)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            if (!pairedTravellers) cloudsW(layer, a1 - 0.6f, a2 + 1.4f, lerp(p.skyBottom, Color.White, 0.35f))
            humpsW(layer, a1 - 0.5f, a2 + 0.7f, 0.66f, 0.10f, 2.7, far)
            roofsW(layer, a1 - 0.3f, a1 + 0.6f, 0.65f, 0.07f, far, seed = 5, chimneys = false, sparse = true)
        }
        SceneLayer.MID -> {
            humpsW(layer, a1 - 0.3f, a2 + 0.4f, 0.672f, 0.05f, 5.1, mid)
            roofsW(layer, a1 - 0.1f, a1 + 0.5f, 0.668f, 0.11f, mid, seed = 9, chimneys = true, sparse = true)
            d.tree(sx(a1 + 0.7f, layer), 0.672f * h, 0.10f * h, mid, seed = a1 + 0.7f)
            d.tree(sx(a1 + 1.05f, layer), 0.672f * h, 0.08f * h, mid, seed = a1 + 1.05f)
        }
        SceneLayer.NEAR -> {
            groundStrip(a1 - 0.05f, a2 + 0.1f, near)
            // End before the overlapping ground strip at the start of the quay.
            roadRibbon(a1 - 0.05f, a2 - 0.1f, lerp(near, far, 0.5f))
            telegraphW(a1 + 0.05f, a2 + 0.25f, near)
            fenceW(a1 + 0.35f, a1 + 0.95f, near)
            scatterW(a1 + 0.1f, a2 + 0.05f, near, seed = 13)
            d.tree(sx(a1 + 0.25f, layer), gy(a1 + 0.25f), 0.12f * h, near, seed = a1 + 0.25f)
            d.tree(sx(a2 - 0.3f, layer), gy(a2 - 0.3f), 0.15f * h, near, seed = a2 - 0.3f)
        }
    }
}

private fun Ctx.channelCrossing(dover: Float, calais: Float) {
    val layer = SceneLayer.FAR
    val left = sx(dover, layer)
    val right = sx(calais + 0.86f, layer)
    val water = lerp(p.skyBottom, p.mid, 0.48f)
    val clear = water.copy(alpha = 0f)
    d.drawRect(
        Brush.horizontalGradient(
            0f to clear, 0.20f to water, 0.88f to water, 1f to clear,
            startX = left, endX = right,
        ),
        topLeft = Offset(left, 0.535f * h), size = Size(right - left, 0.185f * h),
    )
    glintsW(layer, dover + 0.65f, calais + 0.22f, 0.56f, p.celestial, 0.85f)

    val x = sx(dover + 1.01f, layer)
    val y = 0.564f * h
    val hull = Path().apply {
        moveTo(x - 0.049f * h, y - 0.016f * h)
        lineTo(x + 0.052f * h, y - 0.018f * h)
        lineTo(x + 0.03f * h, y)
        lineTo(x - 0.035f * h, y)
        close()
    }
    d.drawPath(hull, p.mid)
    d.drawLine(p.mid, Offset(x, y), Offset(x, y - 0.11f * h), strokeWidth = 0.004f * h)
    val sail = Path().apply {
        moveTo(x - 0.005f * h, y - 0.102f * h)
        quadraticTo(x - 0.041f * h, y - 0.063f * h, x - 0.044f * h, y - 0.028f * h)
        lineTo(x - 0.005f * h, y - 0.023f * h)
        close()
        moveTo(x + 0.005f * h, y - 0.09f * h)
        lineTo(x + 0.043f * h, y - 0.028f * h)
        lineTo(x + 0.005f * h, y - 0.024f * h)
        close()
    }
    d.drawPath(sail, lerp(p.celestial, p.far, 0.15f + 0.64f * p.starAlpha))
    d.glow(x, y - 0.11f * h, 0.005f * h, p, 1f)
    repeat(3) { i ->
        val halfWidth = (0.03f - 0.007f * i) * h
        val wy = y + (i + 1) * 0.009f * h
        d.drawLine(p.mid, Offset(x - halfWidth, wy), Offset(x + halfWidth, wy),
            strokeWidth = 0.004f * h, alpha = 0.65f - 0.2f * i)
    }
}

private fun Ctx.seg2Dover(layer: SceneLayer) {
    val a2 = anchor(2)
    val a3 = anchor(3)
    val far = p.far
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            if (!pairedTravellers) cloudsW(layer, a2 - 0.4f, a3 + 1.2f, lerp(p.skyBottom, Color.White, 0.35f))
            humpsW(layer, a2 - 0.5f, a2 + 0.35f, 0.66f, 0.08f, 8.2, far)
            if (pairedTravellers) {
                channelCrossing(a2, a3)
            } else {
                // The Channel: tucked behind the cliffs on the left, open water
                // mid-crossing, dissolving into the Calais haze on the right.
                seaW(layer, a2 + 0.25f, a3 + 0.55f, 0.50f, 0.68f, lerp(p.skyBottom, far, 0.55f),
                    taperStart = 0f, taperEnd = 0.3f)
                val boatX = sx(a2 + 1.15f, layer)
                val boatY = 0.54f * h
                d.drawRect(far, topLeft = Offset(boatX, boatY - h * 0.015f), size = Size(h * 0.05f, h * 0.015f))
                d.drawLine(far, Offset(boatX + h * 0.025f, boatY - h * 0.015f),
                    Offset(boatX + h * 0.025f, boatY - h * 0.045f), strokeWidth = h * 0.006f)
            }
            birdsW(layer, a2 + 0.2f, a3 + 0.3f, seed = 2)
        }
        SceneLayer.MID -> {
            // White cliffs of Dover (P08): a composite chalk massif — jagged
            // crest, stratified face and shadowed foot — standing on the shore
            // between a2+0.1 and a2+1.0; the open Channel takes over beyond.
            val gyPx = 0.68f * h
            val chalk = lerp(lerp(far, Color(0xFFF2EFE8), 0.55f), far, p.starAlpha * 0.85f)
            val x0c = a2 + 0.1f
            val x1c = a2 + 1.0f
            fun crestH(f: Float): Float {
                val up = (f / 0.16f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                val down = ((1f - f) / 0.16f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                val plateau = up * down
                val cell = (f * 40f).toInt()
                val jag = (hash(41, cell, 5.7) - 0.5f) * 0.05f
                val notch = if (hash(41, cell, 9.1) > 0.9f) 0.04f else 0f
                return (0.06f + 0.21f * plateau) * (1f + jag) - notch * plateau
            }
            val stepsC = 18
            val cliff = Path()
            cliff.moveTo(sx(x0c, layer), gyPx)
            for (s in 0..stepsC) {
                val f = s / stepsC.toFloat()
                cliff.lineTo(sx(x0c + (x1c - x0c) * f, layer), gyPx - crestH(f) * h)
            }
            cliff.lineTo(sx(x1c, layer), gyPx)
            cliff.close()
            d.drawPath(cliff, chalk)
            d.clipPath(cliff) {
                // Each fissure stays attached to the same part of the cliff during a pan.
                val faces = Path()
                val shadows = Path()
                for (i in 1..8) {
                    val f = (i + hash(47, i, 3.2) * 0.45f) / 10f
                    val x = sx(x0c + (x1c - x0c) * f, layer)
                    val top = gyPx - crestH(f) * h
                    val width = h * (0.014f + 0.03f * hash(47, i, 6.1))
                    val ledge = top + (gyPx - top) * (0.32f + 0.4f * hash(47, i, 8.3))
                    faces.moveTo(x, top)
                    faces.lineTo(x + width, top - h * 0.018f)
                    faces.lineTo(x + width * 0.65f, ledge)
                    faces.lineTo(x - width * 0.45f, gyPx)
                    faces.lineTo(x + width * 0.18f, ledge)
                    faces.close()
                    shadows.moveTo(x, top)
                    shadows.lineTo(x + width * 0.18f, ledge)
                    shadows.lineTo(x - width * 0.45f, gyPx)
                    shadows.lineTo(x - width * 0.33f, ledge)
                    shadows.close()
                }
                d.drawPath(faces, lerp(chalk, p.skyBottom, 0.64f))
                d.drawPath(shadows, lerp(chalk, far, 0.53f))
                // Chalk strata following the crest, slightly undulating.
                val strataCol = lerp(chalk, far, 0.4f)
                for (level in listOf(0.32f, 0.56f, 0.8f)) {
                    val strata = Path()
                    for (s in 0..stepsC) {
                        val f = s / stepsC.toFloat()
                        val x = sx(x0c + (x1c - x0c) * f, layer)
                        val y = gyPx - crestH(f) * h * level - h * 0.004f * sin(f * 21f + level * 9f)
                        if (s == 0) strata.moveTo(x, y) else strata.lineTo(x, y)
                    }
                    d.drawPath(strata, strataCol, alpha = 0.55f, style = Stroke(width = h * 0.0035f))
                }
                // Shadowed talus foot.
                d.drawRect(lerp(chalk, Color.Black, 0.2f),
                    topLeft = Offset(sx(x0c, layer), gyPx - h * 0.018f),
                    size = Size(sx(x1c, layer) - sx(x0c, layer), h * 0.018f), alpha = 0.5f)
            }
        }
        SceneLayer.NEAR -> {
            groundStrip(a2 - 0.1f, a3 + 0.05f, near)
            railingW(a2 - 0.05f, a2 + 0.45f, 0.06f, near)
            scatterW(a2 + 0.15f, a3 - 0.1f, near, seed = 29)
            d.lighthouse(sx(a2 + 0.55f, layer), gy(a2 + 0.55f), 0.3f * h, near, p, 1f,
                gallery = true, masonry = if (pairedTravellers) lerp(p.mid, far, 0.42f) else near)
        }
    }
}

private fun Ctx.quayCargo(wx: Float) {
    d.bales(
        sx(wx, SceneLayer.NEAR), gy(wx),
        color = if (pairedTravellers) lerp(p.mid, p.light, 0.21f) else p.near,
        binding = if (pairedTravellers) p.near else null,
    )
}

private fun Ctx.seg3Calais(layer: SceneLayer) {
    val a3 = anchor(3)
    val a4 = anchor(4)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            roofsW(layer, a3 + 0.3f, a4 + 0.3f, 0.63f, 0.05f, far, seed = 21, chimneys = false)
            val tower = sx(a3 + 0.52f, layer)
            fun tier(y: Float, width: Float, height: Float, color: Color = far) {
                d.drawRect(color, Offset(tower - width * h / 2, y * h), Size(width * h, height * h))
            }
            tier(0.46f, 0.03f, 0.17f)
            tier(0.472f, 0.044f, 0.008f)
            tier(0.439f, 0.036f, 0.034f)
            val opening = lerp(p.skyBottom, p.light, p.lightAlpha)
            for (side in listOf(-1f, 1f)) {
                val x = tower + side * h * 0.008f
                d.drawLine(opening, Offset(x, h * 0.45f), Offset(x, h * 0.463f),
                    strokeWidth = h * 0.008f, cap = StrokeCap.Round, alpha = 0.72f)
            }
            d.drawPath(Path().apply {
                moveTo(tower - h * 0.025f, 0.442f * h)
                lineTo(tower - h * 0.009f, 0.418f * h)
                lineTo(tower, 0.385f * h)
                lineTo(tower + h * 0.009f, 0.418f * h)
                lineTo(tower + h * 0.025f, 0.442f * h)
                close()
            }, far)
            d.drawCircle(far, h * 0.005f, Offset(tower, 0.388f * h))
            birdsW(layer, a3 + 0.1f, a3 + 0.6f, seed = 7)
        }
        SceneLayer.MID -> {
            if (pairedTravellers) {
                val pier = sx(a3 + 0.08f, layer)
                val width = (0.6f - 0.08f) * h * layer.parallax
                d.drawRect(mid, Offset(pier, 0.65f * h), Size(width, 0.01f * h))
                repeat(7) { i ->
                    val x = sx(a3 + 0.1f + i * 0.14f, layer)
                    d.drawLine(mid, Offset(x, 0.655f * h), Offset(x, 0.72f * h), strokeWidth = 0.009f * h)
                }
            }
            fun dockCrane(wx: Float, height: Float) {
                val x = sx(wx, layer)
                val rise = height * h
                val top = 0.66f * h - rise
                fun point(dx: Float, dy: Float) = Offset(x + dx * rise, top + dy * rise)
                d.crane(x, 0.66f * h, rise, mid)
                // Tension stays, counterweight and a suspended cargo block.
                d.drawLine(mid, point(-0.34f, 0f), point(0f, -0.29f), 0.022f * rise)
                d.drawLine(mid, point(0f, -0.29f), point(0.49f, 0f), 0.022f * rise)
                d.drawLine(mid, point(0f, -0.31f), point(0f, 0f), 0.036f * rise)
                d.drawRect(mid, point(-0.35f, 0f), Size(0.19f * rise, 0.11f * rise))
                d.drawLine(mid, point(0.4f, 0.19f), point(0.4f, 0.43f), 0.019f * rise)
                d.drawCircle(mid, 0.047f * rise, point(0.4f, 0.44f))
                d.drawRect(mid, point(-0.14f, 0.22f), Size(0.24f * rise, 0.2f * rise))
                d.drawRect(far, point(-0.09f, 0.25f), Size(0.14f * rise, 0.085f * rise))
                d.drawLine(mid, point(0f, 0.42f), point(-0.17f, 1f), 0.043f * rise)
            }
            dockCrane(a3 + 0.15f, 0.16f)
            dockCrane(a3 + 0.5f, 0.13f)
            val quay = sx(a3 + 0.6f, layer)
            val end = sx(a3 + 1f, layer)
            d.drawRect(mid, Offset(quay, 0.6f * h), Size(end - quay, 0.06f * h))
            d.drawLine(mid, Offset(quay, 0.59f * h), Offset(end, 0.59f * h), 0.004f * h)
            repeat(8) { i ->
                val x = sx(a3 + 0.62f + i * (0.36f / 7f), layer)
                d.drawLine(mid, Offset(x, 0.585f * h), Offset(x, 0.602f * h), 0.005f * h)
                if (i % 3 == 0 || i == 7) {
                    d.drawLine(mid, Offset(x, 0.655f * h), Offset(x, 0.72f * h), 0.01f * h)
                }
            }
            pierLightsW(layer, a3 + 0.62f, a3 + 0.98f, 0.585f)
        }
        SceneLayer.NEAR -> {
            groundStrip(a3 - 0.05f, a4 + 0.1f, near)
            val ship = if (pairedTravellers) lerp(mid, far, 0.38f) else near
            d.steamer(sx(a3 + 0.1f, layer), sx(a3 + 0.78f, layer), 0.69f * h, ship, p, 1f, seed = a3 + 0.1f)
            d.lamppost(sx(a3 + 0.14f, layer), gy(a3 + 0.14f), 0.12f * h, near, p, 1f)
            d.lamppost(sx(a3 + 0.9f, layer), gy(a3 + 0.9f), 0.12f * h, near, p, 1f)
            quayCargo(a3 + 0.32f)
        }
    }
}

private fun Ctx.parisArch(wx: Float) {
    val cx = sx(wx, SceneLayer.NEAR)
    val ground = gy(wx)
    val stone = lerp(p.near, p.mid, 0.48f)
    val trim = lerp(lerp(stone, p.skyBottom, 0.24f), p.light, 0.22f * p.lightAlpha)
    val relief = lerp(stone, p.light, 0.24f + 0.18f * p.lightAlpha)
    fun block(x: Float, y: Float, width: Float, height: Float, color: Color) {
        d.drawRect(color, Offset(cx + (x - width / 2) * h, ground - y * h), Size(width * h, height * h))
    }

    // A single contour leaves the street and skyline visible through the vault.
    val vault = Path().apply {
        moveTo(cx - 0.17f * h, ground + 0.02f * h)
        lineTo(cx - 0.17f * h, ground - 0.32f * h)
        lineTo(cx + 0.17f * h, ground - 0.32f * h)
        lineTo(cx + 0.17f * h, ground + 0.02f * h)
        lineTo(cx + 0.088f * h, ground + 0.02f * h)
        lineTo(cx + 0.088f * h, ground - 0.15f * h)
        cubicTo(cx + 0.088f * h, ground - 0.272f * h, cx - 0.088f * h, ground - 0.272f * h,
            cx - 0.088f * h, ground - 0.15f * h)
        lineTo(cx - 0.088f * h, ground + 0.02f * h)
        close()
    }
    d.drawPath(vault, stone)
    block(0f, 0.36f, 0.334f, 0.05f, stone)
    block(0f, 0.36f, 0.35f, 0.008f, trim)
    block(0f, 0.319f, 0.37f, 0.014f, p.near)
    block(0f, 0.322f, 0.37f, 0.006f, trim)
    block(0f, 0.28f, 0.35f, 0.007f, trim)
    for (i in -5..5) block(i * 0.029f, 0.347f, 0.018f, 0.018f, p.near)
    for (side in listOf(-1f, 1f)) {
        val x = side * 0.129f
        block(x, 0.159f, 0.093f, 0.01f, trim)
        block(x, 0.14f, 0.055f, 0.092f, p.near)
        block(x, 0.036f, 0.091f, 0.038f, p.near)
        block(x, 0.041f, 0.091f, 0.007f, trim)
        val center = Offset(cx + x * h, ground - 0.105f * h)
        d.drawArc(relief, -52f, 284f, useCenter = false,
            topLeft = center - Offset(0.018f * h, 0.02f * h), size = Size(0.036f * h, 0.04f * h),
            style = Stroke(width = 0.005f * h))
        d.drawCircle(relief, 0.007f * h, center)
        block(x, 0.072f, 0.032f, 0.005f, relief)
    }
}

// A continuous street behind the arch. Window positions and lights belong to each house.
private fun Ctx.parisStreet(start: Float, end: Float) {
    val left = sx(start, SceneLayer.MID)
    val houses = 10
    val width = (sx(end, SceneLayer.MID) - left) / houses
    val slate = lerp(p.mid, p.near, 0.48f)
    val trim = lerp(p.mid, p.far, 0.55f)
    repeat(houses) { i ->
        val x = left + i * width
        if (x + width < 0f || x > d.size.width) return@repeat
        val taper = 1f - 0.55f * i / (houses - 1)
        val height = (0.115f + 0.058f * hash(23, i, 7.13)) * h * taper
        val eave = 0.668f * h - height
        val ridge = eave - width * 0.32f
        val wall = if (i % 2 == 0) p.mid else lerp(p.mid, p.far, 0.19f)
        d.drawRect(wall, Offset(x, eave), Size(width + 1f, 0.72f * h - eave))
        d.drawPath(Path().apply {
            moveTo(x, eave)
            lineTo(x + width * 0.13f, ridge)
            lineTo(x + width * 0.87f, ridge)
            lineTo(x + width, eave)
            close()
        }, slate)
        d.drawRect(trim, Offset(x, eave), Size(width, h * 0.004f))
        val chimney = x + width * (if (i % 2 == 0) 0.2f else 0.74f)
        d.drawRect(slate, Offset(chimney, ridge - width * 0.18f), Size(width * 0.09f, width * 0.2f))
        d.drawRect(wall, Offset(x + width * 0.4f, eave - width * 0.21f), Size(width * 0.2f, width * 0.22f))
        d.drawCircle(trim, width * 0.06f, Offset(x + width * 0.5f, eave - width * 0.14f))
        repeat(3) { row ->
            val y = eave + (0.013f + 0.032f * row) * h
            if (y + 0.017f * h < 0.668f * h) {
                repeat(3) { column ->
                    val lit = hash(8, i * 9 + row * 3 + column, 5.77) > 0.72f
                    val glass = if (lit) lerp(slate, p.light, p.lightAlpha * 0.66f) else slate
                    d.drawRect(glass, Offset(x + width * (0.14f + column * 0.29f), y),
                        Size(width * 0.13f, 0.017f * h))
                }
            }
        }
    }
}

private fun Ctx.seg4Paris(layer: SceneLayer) {
    val a4 = anchor(4)
    val a5 = anchor(5)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            roofsW(layer, a4 - 0.4f, a5 + 0.4f, 0.65f, 0.12f, far, seed = 17, chimneys = true, taperEnd = true)
            d.dome(sx(a4 + 0.3f, layer), 0.65f * h, 0.11f * h, far)
            d.spire(sx(a4 + 0.7f, layer), 0.65f * h, 0.28f * h, far)
        }
        SceneLayer.MID -> {
            if (pairedTravellers) {
                parisStreet(a4 - 0.2f, a5 + 0.1f)
            } else {
                roofsW(layer, a4 - 0.2f, a5 + 0.1f, 0.668f, 0.16f, mid, seed = 23, chimneys = true, taperEnd = true)
                windowsW(layer, a4 - 0.15f, a5, 0.57f, 0.655f, seed = 8)
            }
        }
        SceneLayer.NEAR -> {
            groundStrip(a4 - 0.1f, a5 + 0.05f, near)
            if (pairedTravellers) {
                parisArch(a4 + 0.15f)
                steamEngine(a4 + 0.55f, 0.2f)
            } else {
                d.bigArch(sx(a4 + 0.15f, layer), gy(a4 + 0.15f), 0.35f * h, 0.22f * h, near)
                d.train(sx(a4 + 0.55f, layer), gy(a4 + 0.55f), 0.2f, near, p, 1f)
            }
            val lamp = if (pairedTravellers) a4 - 0.075f else a4 + 0.02f
            d.lamppost(sx(lamp, layer), gy(lamp), 0.2f * h, near, p, 1f)
            d.lamppost(sx(a4 + 1.0f, layer), gy(a4 + 1.0f), 0.19f * h, near, p, 1f)
            d.tree(sx(a5 - 0.12f, layer), gy(a5 - 0.12f), 0.13f * h, near, seed = a5 - 0.12f)
        }
    }
}

// Both snow edges follow the same straight slopes as the rock below.
// Draw successive overlapping faces from the distant pass to the nearer spurs.
private fun Ctx.alpineRange(start: Float, end: Float, snow: Color) {
    val left = sx(start, SceneLayer.FAR)
    val span = sx(end, SceneLayer.FAR) - left
    val base = 0.69f * h

    fun summit(position: Float, height: Float, west: Float, east: Float, rock: Color) {
        val x = left + span * position
        val rise = h * height
        val y = base - rise
        val l = west * span
        val r = east * span
        val face = Path().apply {
            moveTo(x - l, base)
            lineTo(x, y)
            lineTo(x + r, base)
            close()
        }
        d.drawPath(face, rock)
        val cap = Path().apply {
            moveTo(x - l * 0.35f, y + rise * 0.35f)
            lineTo(x, y)
            lineTo(x + r * 0.28f, y + rise * 0.28f)
            lineTo(x + r * 0.14f, y + rise * 0.22f)
            lineTo(x + r * 0.10f, y + rise * 0.38f)
            lineTo(x - l * 0.04f, y + rise * 0.18f)
            lineTo(x - l * 0.16f, y + rise * 0.29f)
            lineTo(x - l * 0.18f, y + rise * 0.23f)
            close()
        }
        d.drawPath(cap, snow)
        val shadow = Path().apply {
            moveTo(x, y)
            lineTo(x + r, base)
            lineTo(x + r * 0.23f, base)
            lineTo(x + r * 0.04f, y + rise * 0.48f)
            lineTo(x + r * 0.12f, y + rise * 0.54f)
            close()
        }
        d.drawPath(shadow, p.mid, alpha = 0.45f)
    }

    val distant = lerp(p.far, p.skyBottom, 0.3f)
    summit(0.25f, 0.29f, 0.25f, 0.27f, distant)
    summit(0.61f, 0.34f, 0.34f, 0.29f, distant)
    summit(0.87f, 0.23f, 0.21f, 0.13f, distant)
    summit(0.43f, 0.37f, 0.31f, 0.25f, p.far)
    summit(0.72f, 0.27f, 0.22f, 0.25f, p.far)
}

// Keep the ballast behind the snow line, with the rails level at the portal sill.
private fun Ctx.alpineRailway(portal: Float, end: Float) {
    val cx = sx(portal, SceneLayer.NEAR)
    val right = sx(end, SceneLayer.NEAR)
    val rail = gy(portal) - 0.05f * h
    val bottom = 0.72f * h
    val stone = lerp(p.near, p.mid, 0.52f)
    val rim = lerp(stone, p.far, 0.55f)
    val r = h * 0.061f
    val spring = rail - 0.054f * h
    d.drawRect(stone, Offset(cx - 0.1f * h, spring - 0.092f * h),
        Size(0.2f * h, bottom - spring + 0.092f * h))
    d.drawRect(rim, Offset(cx - 0.108f * h, spring - 0.098f * h), Size(0.216f * h, 0.011f * h))
    val tunnel = lerp(p.near, Color.Black, 0.62f)
    fun opening(x: Float, radius: Float, sill: Float, color: Color) {
        d.drawPath(Path().apply {
            moveTo(x - radius, sill)
            arcTo(Rect(x - radius, spring - radius, x + radius, spring + radius), 180f, 180f, false)
            lineTo(x + radius, sill)
            close()
        }, color)
    }
    opening(cx, r, rail, lerp(tunnel, stone, 0.38f))
    opening(cx - r * 0.12f, r * 0.8f, rail, lerp(tunnel, stone, 0.17f))
    opening(cx - r * 0.22f, r * 0.6f, rail, tunnel)
    d.drawArc(rim, 180f, 180f, false, Offset(cx - r, spring - r),
        Size(2 * r, 2 * r), style = Stroke(0.013f * h))
    for (side in listOf(-1f, 1f)) {
        val x = cx + side * r
        d.drawLine(rim, Offset(x, spring), Offset(x, rail), 0.013f * h)
        d.drawRect(rim, Offset(x - h * 0.014f, spring), Size(0.028f * h, 0.011f * h))
    }
    d.drawRect(stone, Offset(cx, rail), Size(right - cx, bottom - rail))
    val ballast = Path().apply {
        moveTo(cx - 0.015f * h, rail - 0.037f * h)
        quadraticTo(cx - 0.015f * h, rail - 0.017f * h, cx + r, rail - 0.017f * h)
        lineTo(right, rail - 0.017f * h)
        lineTo(right, rail)
        lineTo(cx - 0.03f * h, rail)
        lineTo(cx - 0.03f * h, rail - 0.037f * h)
        close()
    }
    d.drawPath(ballast, Brush.horizontalGradient(
        0f to tunnel, 1f to stone, startX = cx - r * 0.5f, endX = cx + r,
    ))
    // Two rails converge in the shadow of the inner vault.
    val track = Path().apply {
        for (i in 0..1) {
            val y = rail - (0.004f + i * 0.013f) * h
            val start = cx - (0.03f - i * 0.015f) * h
            moveTo(start, rail - 0.037f * h)
            quadraticTo(start, y, cx + r, y)
            lineTo(right, y)
        }
    }
    d.drawPath(track, p.near, style = Stroke(0.008f * h))
    d.drawPath(track, Brush.horizontalGradient(
        0f to tunnel, 1f to lerp(rim, p.skyBottom, 0.24f), startX = cx - r * 0.5f, endX = cx + r,
    ), style = Stroke(0.0035f * h))
}

private fun Ctx.seg5Alps(layer: SceneLayer) {
    val a5 = anchor(5)
    val a6 = anchor(6)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            val snow = lerp(lerp(far, Color.White, 0.75f), far, p.starAlpha * 0.7f)
            if (pairedTravellers) {
                alpineRange(a5 - 0.6f, a6 + 0.8f, snow)
            } else {
                peaksW(layer, a5 - 0.6f, a6 + 0.8f, 0.66f, 0.34f, 3.7, far, snow)
            }
        }
        SceneLayer.MID -> {
            humpsW(layer, a5 - 0.3f, a6 + 0.4f, 0.68f, 0.2f, 7.3, mid)
            d.fir(sx(a5 + 0.2f, layer), 0.676f * h, 0.13f * h, mid, seed = a5 + 0.2f)
            d.fir(sx(a5 + 0.45f, layer), 0.676f * h, 0.1f * h, mid, seed = a5 + 0.45f)
            d.fir(sx(a5 + 0.9f, layer), 0.676f * h, 0.14f * h, mid, seed = a5 + 0.9f)
            d.fir(sx(a5 + 1.15f, layer), 0.676f * h, 0.1f * h, mid, seed = a5 + 1.15f)
        }
        SceneLayer.NEAR -> {
            if (pairedTravellers) alpineRailway(a5 + 0.82f, a6 + 0.05f)
            groundStrip(a5 - 0.1f, a6 + 0.1f, near)
            // Snow edge along the path.
            edgeLine(a5 - 0.1f, a6 + 0.1f, lerp(near, Color.White, 0.5f), 0.6f)
            d.fir(sx(a5 + 0.05f, layer), gy(a5 + 0.05f), 0.2f * h, near, seed = a5 + 0.05f)
            d.fir(sx(a5 + 0.35f, layer), gy(a5 + 0.35f), 0.15f * h, near, seed = a5 + 0.35f)
            d.fir(sx(a6 - 0.35f, layer), gy(a6 - 0.35f), 0.22f * h, near, seed = a6 - 0.35f)
            d.fir(sx(a6 - 0.1f, layer), gy(a6 - 0.1f), 0.16f * h, near, seed = a6 - 0.1f)
            if (!pairedTravellers) {
                d.tunnel(sx(a5 + 0.82f, layer), gy(a5 + 0.82f), 0.2f * h, 0.11f * h, lerp(near, Color.Black, 0.55f))
                d.embankment(sx(a5 + 0.8f, layer), sx(a6 + 0.35f, layer), gy(a5 + 1.05f), 0.05f * h,
                    lerp(near, mid, 0.2f), near)
            }
        }
    }
}

// Draw behind the walking surface so the uneven street masks the feet
// of the columns and the level railway bed, even at a dip in the road.
private fun Ctx.turinPortico(turin: Float, port: Float) {
    val left = sx(turin + 0.05f, SceneLayer.NEAR)
    val right = sx(turin + 0.5f, SceneLayer.NEAR)
    val bay = (right - left) / 4f
    val top = 0.445f * h
    val spring = top + 0.115f * h
    val bottom = 0.72f * h
    val stone = lerp(p.near, p.mid, 0.45f)
    val trim = lerp(stone, p.light, 0.20f + 0.19f * p.lightAlpha)
    val radius = 0.38f * bay
    fun Path.vault(x: Float) {
        cubicTo(x - radius, spring - 1.4f * radius, x + radius, spring - 1.4f * radius,
            x + radius, spring)
    }
    val arches = Path().apply {
        moveTo(left, top)
        lineTo(left, bottom)
        repeat(4) { i ->
            val x = left + (i + 0.5f) * bay
            lineTo(x - radius, bottom)
            lineTo(x - radius, spring)
            vault(x)
            lineTo(x + radius, bottom)
        }
        lineTo(right, bottom)
        lineTo(right, top)
        close()
    }
    d.drawPath(arches, stone)
    d.drawLine(trim, Offset(left - 0.01f * h, top), Offset(right + 0.01f * h, top), 0.012f * h)
    d.drawLine(p.near, Offset(left, top + h * 0.04f), Offset(right, top + h * 0.04f), 0.009f * h)
    val detail = lerp(stone, trim, 0.72f)
    val glass = lerp(lerp(stone, p.skyBottom, 0.63f), p.light, p.lightAlpha)
    val rims = Path().apply {
        repeat(4) { i ->
            val x = left + (i + 0.5f) * bay
            moveTo(x - radius, spring)
            vault(x)
        }
    }
    d.drawPath(rims, p.near, style = Stroke(h * 0.012f))
    d.drawPath(rims, detail, style = Stroke(h * 0.004f))
    repeat(5) { i ->
        val x = left + i * bay
        d.drawRect(detail, Offset(x - 0.016f * h, spring), Size(0.032f * h, 0.008f * h))
        d.drawLine(p.near, Offset(x, spring + 0.008f * h), Offset(x, bottom), 0.005f * h)
    }
    repeat(4) { i ->
        val x = left + (i + 0.5f) * bay
        d.drawCircle(trim, 0.009f * h, Offset(x, top + 0.021f * h))
        fun point(dx: Float, dy: Float) = Offset(x + dx * h, spring + dy * h)
        d.drawLine(p.near, point(0f, -0.045f), point(0f, -0.016f), 0.004f * h)
        d.drawPath(Path().apply {
            moveTo(x, spring - 0.025f * h)
            lineTo(x + 0.018f * h, spring - 0.012f * h)
            lineTo(x + 0.011f * h, spring + 0.016f * h)
            lineTo(x - 0.011f * h, spring + 0.016f * h)
            lineTo(x - 0.018f * h, spring - 0.012f * h)
            close()
        }, p.near)
        d.drawRect(glass, point(-0.008f, -0.009f), Size(0.016f * h, 0.02f * h))
        d.drawCircle(p.near, 0.005f * h, point(0f, 0.018f))
        d.glow(x, spring, 0.01f * h, p, 1f)
    }

    val start = sx(turin + 0.6f, SceneLayer.NEAR)
    val end = sx(port + 0.2f, SceneLayer.NEAR)
    val base = gy(turin + 0.9f)
    val earth = lerp(p.near, p.mid, 0.32f)
    d.drawRect(earth, Offset(start, base - 1f), Size(end - start, bottom - base + 1f))
    d.embankment(start, end, base, 0.07f * h, earth, p.near)
}

private fun Ctx.seg6Turin(layer: SceneLayer) {
    val a6 = anchor(6)
    val a7 = anchor(7)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            humpsW(layer, a6 - 0.4f, a7 + 0.5f, 0.66f, 0.12f, 4.1, far)
            d.dome(sx(a6 + 0.3f, layer), 0.66f * h, 0.11f * h, far)
            d.spire(sx(a6 + 0.62f, layer), 0.66f * h, 0.3f * h, far)
        }
        SceneLayer.MID -> {
            roofsW(layer, a6 - 0.15f, a7 + 0.2f, 0.668f, 0.08f, mid, seed = 31, chimneys = false)
            windowsW(layer, a6 - 0.1f, a7 + 0.1f, 0.6f, 0.655f, seed = 12)
            d.cypress(sx(a6 + 0.15f, layer), 0.668f * h, 0.16f * h, mid, seed = a6 + 0.15f)
            d.cypress(sx(a6 + 0.35f, layer), 0.668f * h, 0.12f * h, mid, seed = a6 + 0.35f)
            d.cypress(sx(a6 + 0.7f, layer), 0.668f * h, 0.15f * h, mid, seed = a6 + 0.7f)
            d.cypress(sx(a6 + 0.95f, layer), 0.668f * h, 0.11f * h, mid, seed = a6 + 0.95f)
            d.cypress(sx(a6 + 1.2f, layer), 0.668f * h, 0.14f * h, mid, seed = a6 + 1.2f)
        }
        SceneLayer.NEAR -> {
            if (pairedTravellers) turinPortico(a6, a7)
            groundStrip(a6 - 0.1f, a7 + 0.1f, near)
            if (!pairedTravellers) {
                d.arcade(sx(a6 + 0.05f, layer), sx(a6 + 0.5f, layer), gy(a6 + 0.28f), 0.13f * h, near)
                d.embankment(sx(a6 + 0.6f, layer), sx(a7 + 0.2f, layer), gy(a6 + 0.9f), 0.07f * h,
                    lerp(near, mid, 0.25f), near)
            }
            d.cypress(sx(a6 + 0.85f, layer), gy(a6 + 0.85f), 0.18f * h, near, seed = a6 + 0.85f)
        }
    }
}

// Keep the quay and the crane feet on the same parallax plane.
private fun Ctx.brindisiQuay(port: Float, quayY: Float) {
    val left = sx(port, SceneLayer.FAR)
    val beacon = sx(port + 1.18f, SceneLayer.FAR)
    val waterY = 0.672f * h
    val quay = Path().apply {
        moveTo(left - 0.07f * h, waterY)
        lineTo(left, quayY)
        lineTo(beacon + 0.016f * h, quayY)
        lineTo(beacon + 0.056f * h, waterY)
        close()
    }
    d.drawPath(quay, p.far)
    repeat(3) { index ->
        val x = left + index * 0.041f * h
        val eave = quayY - (if (index == 1) 0.046f else 0.032f) * h
        val shed = Path().apply {
            moveTo(x, quayY)
            lineTo(x, eave)
            lineTo(x + 0.02f * h, eave - 0.014f * h)
            lineTo(x + 0.04f * h, eave)
            lineTo(x + 0.04f * h, quayY)
            close()
        }
        d.drawPath(shed, p.far)
        d.glow(x + 0.02f * h, quayY - 0.018f * h, 0.004f * h, p, 0.8f)
    }
    d.lighthouse(beacon, quayY, 0.085f * h, p.far, p, 1f)
}

private fun Ctx.seg7Brindisi(layer: SceneLayer) {
    val a7 = anchor(7)
    val a8 = anchor(8)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            // Port roadstead; butt-joints at a8 with the open-sea band of segment 8
            // (same top edge and colour, so the joint is invisible).
            seaW(layer, a7 + 0.2f, a8, 0.52f, 0.78f, lerp(p.skyBottom, far, 0.5f),
                taperStart = 0.3f, taperEnd = 0f)
            val quayY = (if (pairedTravellers) 0.61f else 0.52f) * h
            if (pairedTravellers) brindisiQuay(a7, quayY)
            d.crane(sx(a7 + 0.55f, layer), quayY, 0.08f * h, far)
            d.crane(sx(a7 + 0.8f, layer), quayY, 0.06f * h, far)
        }
        SceneLayer.MID -> {
            d.drawRect(mid, topLeft = Offset(sx(a7 + 0.05f, layer), 0.61f * h),
                size = Size(0.37f * h * layer.parallax, 0.05f * h))
            if (pairedTravellers) {
                repeat(4) { index ->
                    val x = sx(a7 + 0.07f + 0.11f * index, layer)
                    d.drawLine(mid, Offset(x, 0.65f * h), Offset(x, 0.78f * h), strokeWidth = h * 0.012f)
                }
            }
            pierLightsW(layer, a7 + 0.07f, a7 + 0.4f, 0.6f)
            d.mast(sx(a7 + 0.55f, layer), 0.66f * h, 0.16f * h, mid)
            d.mast(sx(a7 + 0.7f, layer), 0.66f * h, 0.19f * h, mid)
            d.mast(sx(a7 + 0.85f, layer), 0.66f * h, 0.14f * h, mid)
            // A second steamer outfitting at the roadstead quay, behind the pier.
            d.steamer(sx(a7 + 0.45f, layer), sx(a8, layer), 0.78f * h, mid, p, 1f, seed = a7 + 0.45f)
        }
        SceneLayer.NEAR -> {
            val rampStart = TerrainProfile.rampStartX(layout)
            // Boarding basin: open water in front of the quay, visible under
            // the gangway piles — the ramp is a pier structure, not filled earth.
            waterFrontW(
                rampStart - 0.15f, a8 + if (pairedTravellers) 0.22f else 0.02f,
                0.70f, lerp(p.skyBottom, near, 0.45f), fadeAtBow = pairedTravellers,
            )
            // Stone quay, flat to the gangway foot.
            val quayEnd = if (pairedTravellers) rampStart else rampStart - 0.08f
            val quayStone = if (pairedTravellers) near else lerp(near, mid, 0.12f)
            groundStrip(a7 - 0.1f, quayEnd, quayStone)
            edgeLine(a7 - 0.1f, quayEnd, lerp(near, p.light, 0.3f),
                0.3f * p.lightAlpha.coerceAtLeast(0.2f))
            // The gangway itself: planks on piles, meeting the deck at a8.
            gangwayW(rampStart, a8, near)
            if (!pairedTravellers) quayCargo(a7 + 0.15f)
            d.lamppost(sx(a7 + 0.25f, layer), gy(a7 + 0.25f), 0.13f * h, near, p, 1f)
            d.lamppost(sx(a7 + 0.6f, layer), gy(a7 + 0.6f), 0.12f * h, near, p, 1f)
            if (pairedTravellers) quayCargo(a7 + 0.15f)
        }
    }
}

private fun Ctx.seg8Mediterranean(layer: SceneLayer) {
    val a8 = anchor(8)
    val a9 = anchor(9)
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            if (!pairedTravellers) cloudsW(layer, a8 - 0.6f, a9 + 0.8f, lerp(p.skyBottom, Color.White, 0.4f))
            // Open sea: butt-jointed with the Brindisi roadstead at a8.
            val bottom = if (pairedTravellers) 0.78f else 1f
            seaW(layer, a8, a9 + 0.3f, 0.52f, bottom, lerp(p.skyBottom, far, 0.5f),
                taperStart = 0f, taperEnd = 0.3f)
            glintsW(layer, a8 + 0.05f, a9 + 0.2f, 0.60f, p.celestial, 0.25f + p.lightAlpha * 0.5f)
        }
        SceneLayer.MID -> {
            if (!pairedTravellers) {
                wavesW(layer, a8, a9 + 0.3f, 0.66f, mid)
                wavesW(layer, a8 + 0.07f, a9 + 0.3f, 0.72f, mid)
            }
        }
        SceneLayer.NEAR -> {
            // The sea leg (P08): the hero stands on the steamer's deck. Below
            // the deck lip is the ship's own side — portholes, waterline — and
            // open water underneath; the bow meets the Brindisi gangway at a8,
            // the stern rounds off flush with the Suez bank (0.78) at a9.
            waterFrontW(a8 - 0.02f, a9 + 0.3f, 0.93f, lerp(p.skyBottom, near, 0.5f))
            shipHullW(a8, a9, near)
            edgeLine(a8, a9, lerp(near, p.light, 0.3f), 0.3f * p.lightAlpha.coerceAtLeast(0.2f))
            railingW(a8 + 0.03f, a9 - 0.03f, 0.055f, near)
            // Funnel with its smoke, standing on the deck.
            val funnelX = sx(a8 + 0.45f, layer)
            val deckY = gy(a8 + 0.45f)
            d.drawRect(near, topLeft = Offset(funnelX, deckY - 0.24f * h), size = Size(0.045f * h, 0.24f * h))
            d.drawRect(lerp(near, Color.White, 0.45f),
                topLeft = Offset(funnelX, deckY - 0.2f * h), size = Size(0.045f * h, 0.02f * h))
            d.smoke(funnelX + 0.022f * h, deckY - 0.26f * h, lerp(p.skyBottom, Color.White, 0.3f), 1f)
            d.mast(sx(a8 + 0.95f, layer), gy(a8 + 0.95f), 0.3f * h, near)
        }
    }
}

// One shared waterline hides the lower edges of the distant banks.
// Paint after the palms, before the hull and the canal steamer.
private fun Ctx.suezWater() {
    val left = sx(anchor(8), SceneLayer.MID)
    if (left >= d.size.width) return
    val water = lerp(p.skyBottom, p.mid, 0.42f)
    d.drawRect(
        Brush.horizontalGradient(
            listOf(water.copy(alpha = 0f), water),
            startX = left, endX = left + 0.09f * h,
        ),
        topLeft = Offset(left, 0.672f * h),
        size = Size(d.size.width - left, 0.328f * h),
    )
    // Short, broken reflections widen towards the viewer. Keep their seeds
    // relative to the port so dragging the panorama never reshuffles them.
    val first = floor(-left / (0.12f * h)).toInt().coerceAtLeast(0)
    val last = floor((d.size.width - left) / (0.12f * h)).toInt()
    for (column in first..last) {
        for (row in 0..5) {
            val x = left + (column * 0.12f + hash(column, row, 4.3) * 0.065f) * h
            val y = (0.68f + row * 0.019f + hash(column, row, 7.1) * 0.01f) * h
            val width = (0.012f + 0.004f * row + hash(column, row, 2.7) * 0.02f) * h
            val bright = hash(column, row, 9.7) > 0.6f
            d.drawLine(
                if (bright) p.celestial else p.mid,
                Offset(x, y), Offset(x + width, y),
                strokeWidth = (0.002f + row * 0.00045f) * h,
                cap = StrokeCap.Round,
                alpha = if (bright) 0.44f else 0.32f,
            )
        }
    }
}

private fun Ctx.seg9Suez(layer: SceneLayer) {
    val a9 = anchor(9)
    val end = layout.end
    val far = p.far
    val mid = p.mid
    val near = p.near
    when (layer) {
        SceneLayer.FAR -> {
            humpsW(layer, a9 - 0.35f, end + 3.2f, 0.66f, 0.10f, 6.9, far, conifers = !pairedTravellers)
            d.dome(sx(a9 + 0.35f, layer), 0.64f * h, 0.1f * h, far)
            d.minaret(sx(a9 + 0.5f, layer), 0.64f * h, 0.2f * h, far)
            d.minaret(sx(a9 + 0.75f, layer), 0.64f * h, 0.24f * h, far)
        }
        SceneLayer.MID -> {
            humpsW(layer, a9 - 0.2f, end + 1.5f, 0.672f, 0.06f, 9.4, mid, conifers = !pairedTravellers)
            d.palm(sx(a9 + 0.15f, layer), 0.672f * h, 0.22f * h, mid, seed = a9 + 0.15f)
            d.palm(sx(a9 + 0.4f, layer), 0.672f * h, 0.17f * h, mid, seed = a9 + 0.4f)
            d.palm(sx(a9 + 0.85f, layer), 0.672f * h, 0.19f * h, mid, seed = a9 + 0.85f)
        }
        SceneLayer.NEAR -> {
            if (!pairedTravellers) {
                // Suez canal: flat water behind the near bank the hero walks on.
                val water = lerp(p.skyBottom, far, 0.4f)
                val path = Path()
                val steps = 16
                for (s in 0..steps) {
                    val wx = a9 + 0.04f + (end - a9 - 0.04f) * s / steps
                    val x = sx(wx, SceneLayer.NEAR)
                    if (s == 0) path.moveTo(x, 0.7f * h) else path.lineTo(x, 0.7f * h)
                }
                for (s in steps downTo 0) {
                    val wx = a9 + 0.04f + (end - a9 - 0.04f) * s / steps
                    path.lineTo(sx(wx, SceneLayer.NEAR), gy(wx))
                }
                path.close()
                d.drawPath(path, Brush.verticalGradient(
                    0f to water.copy(alpha = 0f), 0.45f to water,
                    startY = 0.7f * h, endY = 0.78f * h,
                ))
            }
            d.steamer(sx(a9 + 0.3f, layer), sx(a9 + 0.62f, layer), 0.745f * h, near, p, 1f, seed = a9 + 0.3f)
            d.mast(sx(a9 + 0.8f, layer), 0.75f * h, 0.2f * h, near)
            groundStrip(a9, end, near)
        }
    }
}

private fun drawSegment(ctx: Ctx, segment: Int, layer: SceneLayer) {
    when (segment) {
        0 -> ctx.seg0London(layer)
        1 -> ctx.seg1Departure(layer)
        2 -> ctx.seg2Dover(layer)
        3 -> ctx.seg3Calais(layer)
        4 -> ctx.seg4Paris(layer)
        5 -> ctx.seg5Alps(layer)
        6 -> ctx.seg6Turin(layer)
        7 -> ctx.seg7Brindisi(layer)
        8 -> ctx.seg8Mediterranean(layer)
        9 -> ctx.seg9Suez(layer)
    }
}

/** World range visible on screen, including the parallax margin of the far layer. */
internal fun visibleWorldRange(cameraX: Float, viewWidth: Float): ClosedFloatingPointRange<Float> {
    val pad = 0.9f
    val left = cameraX - JourneyCamera.HERO_FRACTION * viewWidth / SceneLayer.FAR.parallax - pad
    val right = cameraX + (1f - JourneyCamera.HERO_FRACTION) * viewWidth / SceneLayer.FAR.parallax + pad
    return left..right
}

/**
 * Draws the continuous world for one frame. Only segments intersecting the
 * visible window (plus the far-parallax margin) are painted. All coordinates
 * are world-anchored, so frames differ only by camera position.
 */
internal fun DrawScope.drawWorldSegments(
    layout: WorldLayout,
    cameraX: Float,
    viewWidth: Float,
    palette: ScenePalette,
    pairedTravellers: Boolean = false,
) {
    val ctx = Ctx(this, layout, cameraX, viewWidth, palette, pairedTravellers)
    val range = visibleWorldRange(cameraX, viewWidth)
    val first = floor((range.start - WORLD_MARGIN_START) / SEGMENT_LENGTH).toInt()
        .coerceIn(0, layout.stopCount - 1)
    val last = floor((range.endInclusive - WORLD_MARGIN_START) / SEGMENT_LENGTH).toInt()
        .coerceIn(0, layout.stopCount - 1)
    if (pairedTravellers) ctx.panoramaClouds()
    for (layer in SceneLayer.entries) {
        for (segment in first..last) {
            drawSegment(ctx, segment, layer)
        }
        if (layer == SceneLayer.FAR) horizonHaze(palette)
        if (pairedTravellers && layer == SceneLayer.MID && last >= 8) ctx.suezWater()
    }
}
