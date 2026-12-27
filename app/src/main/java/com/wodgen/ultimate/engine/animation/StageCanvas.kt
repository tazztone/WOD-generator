package com.wodgen.ultimate.engine.animation

/**
 * Pure-Kotlin 2D drawing surface abstraction shared by Android Compose Canvas
 * and headless JVM AWT rendering so offline inspection matches device rendering 1:1.
 */
interface StageCanvas {
    val width: Float
    val height: Float

    fun dpToPx(dp: Float): Float

    fun drawLine(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        argb: Int,
        strokePx: Float,
        roundCap: Boolean = false,
        dashed: Boolean = false
    )

    fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int)

    fun strokeCircle(cx: Float, cy: Float, radius: Float, argb: Int, strokePx: Float)

    fun fillPolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int)

    fun strokePolygon(
        xs: FloatArray,
        ys: FloatArray,
        count: Int,
        argb: Int,
        strokePx: Float,
        roundJoin: Boolean = true
    )
}

/**
 * Pure-Kotlin ARGB palette matching [com.wodgen.ultimate.ui.theme.WodColors].
 */
object StagePalette {
    const val CANVAS: Int = 0xFF090B0E.toInt()
    const val CANVAS_ELEVATED: Int = 0xFF0D1015.toInt()
    const val PANEL: Int = 0xFF12161C.toInt()
    const val PANEL_HOVER: Int = 0xFF181E26.toInt()
    const val LINE: Int = 0x14FFFFFF
    const val LINE_STRONG: Int = 0x29FFFFFF
    const val INK: Int = 0xFFF5F7FA.toInt()
    const val INK_MUTED: Int = 0xFF94A3B8.toInt()
    const val INK_DIM: Int = 0xFF8294AC.toInt()
    const val VOLT: Int = 0xFFD2FF3A.toInt()
    const val FIGURE_FAR: Int = 0xFF5E6F86.toInt()
    const val FIGURE_PELVIS: Int = 0xFF9FB0C4.toInt()
    const val FIGURE_PELVIS_FAR: Int = 0xFF475569.toInt()
    const val FIGURE_JOINT: Int = 0xFF1A222D.toInt()
    const val STAGE_FLOOR: Int = 0x38FFFFFF
    const val STAGE_RIG: Int = 0xFF7B8CA3.toInt()
    const val BLACK: Int = 0xFF000000.toInt()
    const val WHITE: Int = 0xFFFFFFFF.toInt()

    /** Replaces the alpha byte (matching Compose Color.copy(alpha = ...)). */
    fun withAlpha(argb: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return (a shl 24) or (argb and 0x00FFFFFF)
    }

    /** Linearly interpolates ARGB channels for [fraction] in [0f, 1f]. */
    fun lerpArgb(start: Int, stop: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        val a0 = (start ushr 24) and 0xFF
        val r0 = (start ushr 16) and 0xFF
        val g0 = (start ushr 8) and 0xFF
        val b0 = start and 0xFF

        val a1 = (stop ushr 24) and 0xFF
        val r1 = (stop ushr 16) and 0xFF
        val g1 = (stop ushr 8) and 0xFF
        val b1 = stop and 0xFF

        val a = (a0 + (a1 - a0) * t + 0.5f).toInt().coerceIn(0, 255)
        val r = (r0 + (r1 - r0) * t + 0.5f).toInt().coerceIn(0, 255)
        val g = (g0 + (g1 - g0) * t + 0.5f).toInt().coerceIn(0, 255)
        val b = (b0 + (b1 - b0) * t + 0.5f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
