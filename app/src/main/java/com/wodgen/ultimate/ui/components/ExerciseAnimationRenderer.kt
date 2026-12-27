package com.wodgen.ultimate.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.engine.animation.PhaseWindow
import com.wodgen.ultimate.engine.animation.StageCanvas
import com.wodgen.ultimate.ui.theme.WodColors

/**
 * Zero-allocation Android Compose [StageCanvas] adapter wrapping [DrawScope].
 * Reuses a single [Path] and dashed [PathEffect] across 60–120 Hz animation frames.
 */
internal class ComposeStageCanvas(
    private val strokeScale: Float = 1f
) : StageCanvas {
    private var scope: DrawScope? = null
    private val scratchPath = Path()
    private val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)

    override val width: Float get() = requireScope().size.width
    override val height: Float get() = requireScope().size.height

    inline fun withDrawScope(drawScope: DrawScope, block: (StageCanvas) -> Unit) {
        scope = drawScope
        try {
            block(this)
        } finally {
            scope = null
        }
    }

    private fun requireScope(): DrawScope =
        requireNotNull(scope) { "ComposeStageCanvas accessed outside withDrawScope" }

    override fun dpToPx(dp: Float): Float = dp * requireScope().density * strokeScale

    override fun drawLine(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        argb: Int,
        strokePx: Float,
        roundCap: Boolean,
        dashed: Boolean
    ) {
        requireScope().drawLine(
            color = Color(argb),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = strokePx,
            cap = if (roundCap) StrokeCap.Round else StrokeCap.Butt,
            pathEffect = if (dashed) dashEffect else null
        )
    }

    override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {
        requireScope().drawCircle(
            color = Color(argb),
            radius = radius,
            center = Offset(cx, cy)
        )
    }

    override fun strokeCircle(cx: Float, cy: Float, radius: Float, argb: Int, strokePx: Float) {
        requireScope().drawCircle(
            color = Color(argb),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = strokePx)
        )
    }

    override fun fillPolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int) {
        if (count < 3) return
        buildPath(xs, ys, count)
        requireScope().drawPath(path = scratchPath, color = Color(argb))
    }

    override fun strokePolygon(
        xs: FloatArray,
        ys: FloatArray,
        count: Int,
        argb: Int,
        strokePx: Float,
        roundJoin: Boolean
    ) {
        if (count < 3) return
        buildPath(xs, ys, count)
        requireScope().drawPath(
            path = scratchPath,
            color = Color(argb),
            style = Stroke(
                width = strokePx,
                join = if (roundJoin) StrokeJoin.Round else StrokeJoin.Miter,
                cap = if (roundJoin) StrokeCap.Round else StrokeCap.Butt
            )
        )
    }

    private fun buildPath(xs: FloatArray, ys: FloatArray, count: Int) {
        scratchPath.reset()
        scratchPath.moveTo(xs[0], ys[0])
        for (i in 1 until count) {
            scratchPath.lineTo(xs[i], ys[i])
        }
        scratchPath.close()
    }
}

internal fun DrawScope.drawScrubTrack(
    t: Float,
    phases: List<PhaseWindow>,
    isScrubbing: Boolean,
    isPlaying: Boolean,
    accentColor: Color = WodColors.Volt
) {
    val barY = size.height - 4.dp.toPx()
    val barStroke = if (isScrubbing) 4.dp.toPx() else 2.5.dp.toPx()
    val clampedT = t.coerceIn(0f, 1f)
    val fillX = size.width * clampedT

    drawLine(
        color = WodColors.LineStrong.copy(alpha = if (isScrubbing) 0.65f else 0.4f),
        start = Offset(0f, barY),
        end = Offset(size.width, barY),
        strokeWidth = barStroke
    )
    drawLine(
        color = accentColor,
        start = Offset(0f, barY),
        end = Offset(fillX, barY),
        strokeWidth = barStroke,
        cap = StrokeCap.Round
    )

    val tickHalfH = 3.5.dp.toPx()
    val tickStroke = 1.2.dp.toPx()
    for (i in phases.indices) {
        val startT = phases[i].startT
        if (startT > 0.01f && startT < 0.99f) {
            val tx = size.width * startT
            val passed = startT <= clampedT
            drawLine(
                color = if (passed) WodColors.Ink.copy(alpha = 0.55f) else WodColors.LineStrong.copy(alpha = 0.9f),
                start = Offset(tx, barY - tickHalfH),
                end = Offset(tx, barY + tickHalfH),
                strokeWidth = tickStroke,
                cap = StrokeCap.Round
            )
        }
    }

    if (isScrubbing || !isPlaying) {
        drawCircle(
            color = accentColor,
            radius = if (isScrubbing) 5.5.dp.toPx() else 3.5.dp.toPx(),
            center = Offset(fillX.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx()), barY)
        )
    }
}
