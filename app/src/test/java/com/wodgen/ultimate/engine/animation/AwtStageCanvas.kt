package com.wodgen.ultimate.engine.animation

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Point2D

/**
 * Pure-JDK [StageCanvas] implementation backed by [Graphics2D] for 1:1 headless rendering
 * of [StageSceneRenderer3D] without Android/Compose or an emulator.
 */
class AwtStageCanvas(
    private val g: Graphics2D,
    override val width: Float,
    override val height: Float,
    private val density: Float = 2.2f
) : StageCanvas {

    private val path = Path2D.Float()
    private val line = Line2D.Float()
    private val ellipse = Ellipse2D.Float()

    init {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    }

    override fun dpToPx(dp: Float): Float = dp * density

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
        g.color = Color(argb, true)
        val cap = if (roundCap) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT
        g.stroke = if (dashed) {
            BasicStroke(
                strokePx,
                cap,
                BasicStroke.JOIN_MITER,
                10f,
                floatArrayOf(12f * (density / 2.75f), 9f * (density / 2.75f)),
                0f
            )
        } else {
            BasicStroke(strokePx, cap, BasicStroke.JOIN_MITER)
        }
        line.setLine(x1.toDouble(), y1.toDouble(), x2.toDouble(), y2.toDouble())
        g.draw(line)
    }

    override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {
        g.color = Color(argb, true)
        val d = radius * 2f
        ellipse.setFrame((cx - radius).toDouble(), (cy - radius).toDouble(), d.toDouble(), d.toDouble())
        g.fill(ellipse)
    }

    override fun strokeCircle(cx: Float, cy: Float, radius: Float, argb: Int, strokePx: Float) {
        g.color = Color(argb, true)
        g.stroke = BasicStroke(strokePx, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val d = radius * 2f
        ellipse.setFrame((cx - radius).toDouble(), (cy - radius).toDouble(), d.toDouble(), d.toDouble())
        g.draw(ellipse)
    }

    override fun fillPolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int) {
        if (count < 3) return
        buildPath(xs, ys, count)
        g.color = Color(argb, true)
        g.fill(path)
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
        g.color = Color(argb, true)
        val join = if (roundJoin) BasicStroke.JOIN_ROUND else BasicStroke.JOIN_MITER
        val cap = if (roundJoin) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT
        g.stroke = BasicStroke(strokePx, cap, join)
        g.draw(path)
    }

    private fun buildPath(xs: FloatArray, ys: FloatArray, count: Int) {
        path.reset()
        path.moveTo(xs[0], ys[0])
        for (i in 1 until count) {
            path.lineTo(xs[i], ys[i])
        }
        path.closePath()
    }

    companion object {
        /** Replicates ExerciseAnimationStage's exact radial stage gradient backdrop. */
        fun paintStageBackdrop(g: Graphics2D, x: Int, y: Int, w: Int, h: Int) {
            val prevPaint = g.paint
            val cx = x + w * 0.5f
            val cy = y + h * 0.5f
            val radius = maxOf(w, h) * 0.72f
            val centerColor = Color(StagePalette.withAlpha(StagePalette.PANEL_HOVER, 0.78f), true)
            val edgeColor = Color(StagePalette.CANVAS, true)
            g.color = edgeColor
            g.fillRect(x, y, w, h)
            g.paint = RadialGradientPaint(
                Point2D.Float(cx, cy),
                radius.coerceAtLeast(1f),
                floatArrayOf(0f, 1f),
                arrayOf(centerColor, edgeColor)
            )
            g.fillRect(x, y, w, h)
            g.paint = prevPaint
        }

        /** Renders the bottom scrub bar + phase tick marks matching ExerciseAnimationStage. */
        fun paintScrubBar(
            g: Graphics2D,
            x: Int,
            y: Int,
            w: Int,
            h: Int,
            t: Float,
            phases: List<PhaseWindow>
        ) {
            val barY = (y + h - 6).toFloat()
            val clampedT = t.coerceIn(0f, 1f)
            val fillX = x + w * clampedT

            g.color = Color(StagePalette.withAlpha(StagePalette.LINE_STRONG, 0.5f), true)
            g.stroke = BasicStroke(2.5f)
            g.draw(Line2D.Float(x.toFloat(), barY, (x + w).toFloat(), barY))

            g.color = Color(StagePalette.VOLT, true)
            g.stroke = BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(Line2D.Float(x.toFloat(), barY, fillX, barY))

            g.stroke = BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            for (phase in phases) {
                val st = phase.startT
                if (st > 0.01f && st < 0.99f) {
                    val tx = x + w * st
                    g.color = if (st <= clampedT) {
                        Color(StagePalette.withAlpha(StagePalette.INK, 0.55f), true)
                    } else {
                        Color(StagePalette.withAlpha(StagePalette.LINE_STRONG, 0.9f), true)
                    }
                    g.draw(Line2D.Float(tx, barY - 3.5f, tx, barY + 3.5f))
                }
            }

            g.color = Color(StagePalette.VOLT, true)
            val dotX = fillX.coerceIn((x + 4).toFloat(), (x + w - 4).toFloat())
            g.fill(Ellipse2D.Float(dotX - 3.5f, barY - 3.5f, 7f, 7f))
        }
    }
}
