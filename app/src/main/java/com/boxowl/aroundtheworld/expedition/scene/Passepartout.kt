package com.boxowl.aroundtheworld.expedition.scene

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.boxowl.aroundtheworld.expedition.ScenePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Near-layer world units, independent of credited distance.
internal const val COMPANION_GAP = 0.081f

internal fun DrawScope.passepartout(
    x: Float,
    ground: Float,
    palette: ScenePalette,
    phase: Float,
    gait: Float,
) {
    val h = size.height * 0.095f
    val ink = lerp(palette.near, Color.Black, 0.35f)
    val angle = (2 * PI * (phase + 0.36f)).toFloat()
    val swing = sin(angle) * gait
    val lift = cos(angle) * gait
    val bob = 0.025f * abs(swing)
    fun point(dx: Float, y: Float) = Offset(x + dx * h, ground - (y + bob) * h)
    fun stroke(from: Offset, to: Offset, width: Float) =
        drawLine(ink, from, to, width * h, StrokeCap.Round)

    for (side in -1..1 step 2) {
        val ankle = Offset(
            x + side * (0.075f + 0.21f * swing) * h,
            ground - (0.035f + 0.085f * maxOf(0f, side * lift)) * h,
        )
        val knee = point(side * (0.045f + 0.09f * swing) + 0.04f, 0.23f)
        stroke(point(0f, 0.46f), knee, 0.11f)
        stroke(knee, ankle, 0.085f)
        stroke(ankle, ankle + Offset(0.073f * h, 0f), 0.07f)
    }

    // Short jacket, forward lean and a peaked cap.
    stroke(point(-0.02f, 0.48f), point(0.035f, 0.71f), 0.28f)
    drawCircle(ink, 0.102f * h, point(0.072f, 0.88f))
    drawOval(ink, point(-0.08f, 1.02f), Size(0.27f * h, 0.13f * h))
    stroke(point(0.12f, 0.94f), point(0.23f, 0.92f), 0.04f)
    stroke(point(0.05f, 0.71f), point(0.21f - 0.08f * swing, 0.51f), 0.08f)

    val rim = lerp(ink, palette.light, 0.5f)
    drawArc(rim, 205f, 141f, false, point(-0.08f, 1.02f), Size(0.27f * h, 0.13f * h),
        style = Stroke(h * 0.026f))
    drawLine(rim, point(0.02f, 0.79f), point(0.14f, 0.75f), h * 0.035f, StrokeCap.Round)

    // Brass clasp on the travelling bag.
    val grip = -0.21f + 0.05f * swing
    stroke(point(-0.04f, 0.72f), point(grip, 0.47f), 0.085f)
    drawRoundRect(ink, point(grip - 0.15f, 0.47f), Size(0.3f * h, 0.22f * h), CornerRadius(h * 0.05f))
    drawLine(rim, point(grip - 0.1f, 0.47f), point(grip + 0.1f, 0.47f), h * 0.023f)
    drawCircle(Color(0xFFEAB46B), h * 0.026f, point(grip, 0.4f))
}
