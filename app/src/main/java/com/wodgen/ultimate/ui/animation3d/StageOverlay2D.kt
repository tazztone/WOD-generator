package com.wodgen.ultimate.ui.animation3d

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.IntState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.gltf.CanonicalRigNames
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import com.wodgen.ultimate.engine.animation.gltf.ManifestPhaseWindow
import com.wodgen.ultimate.ui.components.drawScrubTrack
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Zero-allocation projection buffer holding world & screen coordinates of live Filament skeleton joints
 * + pre-sampled glTF motion path points and fixed bar-path reference anchor.
 */
internal class ProjectedSkeleton2D {
    private val vp = DoubleArray(16)
    private val scratchProj = FloatArray(2)
    var viewportW: Float = 1f
        private set
    var viewportH: Float = 1f
        private set
    var yawDeg: Float = 0f
        private set

    private val worldPos = HashMap<String, FloatArray>(32)
    private val screenPos = HashMap<String, FloatArray>(32)

    private val motion3D = FloatArray(32 * 3)
    val motionScreenX = FloatArray(32)
    val motionScreenY = FloatArray(32)
    var motionCount: Int = 0
        private set
    var motionPeakIdx: Int = -1
        private set

    private val secondaryMotion3D = FloatArray(32 * 3)
    val secondaryMotionScreenX = FloatArray(32)
    val secondaryMotionScreenY = FloatArray(32)
    var secondaryMotionCount: Int = 0
        private set

    var hasBarPathAnchor: Boolean = false
        private set
    var barPathAnchorX: Float = 0f
        private set
    var barPathAnchorZ: Float = 0f
        private set

    fun beginFrame(
        viewMat: DoubleArray,
        projMat: DoubleArray,
        viewportW: Float,
        viewportH: Float,
        yawDeg: Float
    ) {
        this.viewportW = viewportW.coerceAtLeast(1f)
        this.viewportH = viewportH.coerceAtLeast(1f)
        this.yawDeg = yawDeg
        // Column-major vp = projMat * viewMat
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0.0
                for (k in 0 until 4) {
                    sum += projMat[k * 4 + row] * viewMat[col * 4 + k]
                }
                vp[col * 4 + row] = sum
            }
        }
    }

    fun setBarPathAnchor(wx: Float, wz: Float) {
        barPathAnchorX = wx
        barPathAnchorZ = wz
        hasBarPathAnchor = true
    }

    fun recordJointWorld(name: String, wx: Float, wy: Float, wz: Float) {
        val w = worldPos.getOrPut(name) { FloatArray(3) }
        w[0] = wx; w[1] = wy; w[2] = wz
        val s = screenPos.getOrPut(name) { FloatArray(2) }
        projectWorld(wx, wy, wz, s)
    }

    fun projectWorld(wx: Float, wy: Float, wz: Float, outXY: FloatArray): Boolean {
        val x = wx.toDouble(); val y = wy.toDouble(); val z = wz.toDouble()
        val cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12]
        val cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13]
        val cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]
        if (cw <= 1e-5) {
            outXY[0] = Float.NaN; outXY[1] = Float.NaN
            return false
        }
        val ndcX = cx / cw
        val ndcY = cy / cw
        outXY[0] = ((ndcX + 1.0) * 0.5 * viewportW).toFloat()
        outXY[1] = ((1.0 - ndcY) * 0.5 * viewportH).toFloat()
        return true
    }

    fun getWorld(name: String): FloatArray? = worldPos[name]
    fun getScreen(name: String): FloatArray? = screenPos[name]

    fun clearMotionPath() {
        motionCount = 0
        motionPeakIdx = -1
        secondaryMotionCount = 0
        hasBarPathAnchor = false
    }

    fun setMotionPathPoint3D(index: Int, x: Float, y: Float, z: Float) {
        if (index !in 0 until 32) return
        motion3D[index * 3] = x
        motion3D[index * 3 + 1] = y
        motion3D[index * 3 + 2] = z
    }

    fun setSecondaryMotionPathPoint3D(index: Int, x: Float, y: Float, z: Float) {
        if (index !in 0 until 32) return
        secondaryMotion3D[index * 3] = x
        secondaryMotion3D[index * 3 + 1] = y
        secondaryMotion3D[index * 3 + 2] = z
    }

    fun finalizeMotionPath3D(count: Int, hasSecondary: Boolean = false) {
        motionCount = count.coerceIn(0, 32)
        secondaryMotionCount = if (hasSecondary) motionCount else 0
        if (motionCount < 2) {
            motionPeakIdx = -1
            return
        }
        val sx = motion3D[0]; val sy = motion3D[1]; val sz = motion3D[2]
        var bestIdx = 0
        var bestDistSq = -1f
        for (i in 1 until motionCount) {
            val dx = motion3D[i * 3] - sx
            val dy = motion3D[i * 3 + 1] - sy
            val dz = motion3D[i * 3 + 2] - sz
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq > bestDistSq) {
                bestDistSq = dSq
                bestIdx = i
            }
        }
        motionPeakIdx = bestIdx
    }

    fun projectMotionPath() {
        for (i in 0 until motionCount) {
            projectWorld(motion3D[i * 3], motion3D[i * 3 + 1], motion3D[i * 3 + 2], scratchProj)
            motionScreenX[i] = scratchProj[0]
            motionScreenY[i] = scratchProj[1]
        }
        for (i in 0 until secondaryMotionCount) {
            projectWorld(secondaryMotion3D[i * 3], secondaryMotion3D[i * 3 + 1], secondaryMotion3D[i * 3 + 2], scratchProj)
            secondaryMotionScreenX[i] = scratchProj[0]
            secondaryMotionScreenY[i] = scratchProj[1]
        }
    }
}

private val OVERLAY_DASH = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)

/**
 * Transparent Compose Canvas synced with Filament's exact camera ViewProjection matrix.
 * Reads [overlayVersionState] and [progressState] strictly inside DrawScope so 60–120 Hz playback
 * triggers draw-phase invalidation only (zero Compose recompositions, zero per-frame allocations).
 */
@Composable
internal fun StageOverlay2D(
    projectedSkeleton: ProjectedSkeleton2D,
    overlayVersionState: IntState,
    progressState: FloatState,
    clipEntry: GltfClipEntry,
    phases: List<ManifestPhaseWindow>,
    activePhaseIndex: Int,
    isScrubbing: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val pA = remember { FloatArray(2) }
    val pB = remember { FloatArray(2) }
    val ringStroke = remember(density) { Stroke(width = with(density) { 1.4.dp.toPx() }) }

    Canvas(modifier = modifier) {
        // Read animated states strictly inside DrawScope for zero-recomposition frame updates
        @Suppress("UNUSED_VARIABLE")
        val rev = overlayVersionState.intValue
        val t = progressState.floatValue

        val phaseKey = phases.getOrNull(activePhaseIndex)?.phaseKey ?: PhaseKey.SET
        // Neutral cool white-slate keeps 2D trails and guides legible without clashing with active muscle heatmaps
        val overlayInk = WodColors.Ink

        // 1. Motion path arc(s) + sleek non-occluding live driver ring
        val n = projectedSkeleton.motionCount
        if (n >= 2 && clipEntry.motionPathTarget != MotionPathTarget.NONE) {
            fun drawTrail(xs: FloatArray, ys: FloatArray, count: Int, alphaScale: Float) {
                for (i in 0 until count) {
                    val x = xs[i]
                    val y = ys[i]
                    if (!x.isFinite() || !y.isFinite()) continue
                    val sampleT = i.toFloat() / count
                    var behind = (t - sampleT) % 1f
                    if (behind < 0f) behind += 1f
                    val wake = if (behind <= 0.24f) 1f - (behind / 0.24f) else 0f
                    val alpha = (0.08f + 0.34f * wake * wake) * alphaScale
                    drawCircle(
                        color = overlayInk.copy(alpha = alpha),
                        radius = (1.15f + 0.70f * wake).dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
            drawTrail(projectedSkeleton.motionScreenX, projectedSkeleton.motionScreenY, n, 1f)
            if (projectedSkeleton.secondaryMotionCount >= 2) {
                drawTrail(
                    projectedSkeleton.secondaryMotionScreenX,
                    projectedSkeleton.secondaryMotionScreenY,
                    projectedSkeleton.secondaryMotionCount,
                    0.82f
                )
            }

            // Sleek hollow ring halo so dumbbell/hand grip stays clearly visible
            val driverName = when (clipEntry.motionPathTarget) {
                MotionPathTarget.HIP -> CanonicalRigNames.HIPS
                MotionPathTarget.CHEST -> CanonicalRigNames.CHEST
                MotionPathTarget.HAND -> {
                    if (clipEntry.props.any { it.attachNode == CanonicalRigNames.PROP_BARBELL }) {
                        CanonicalRigNames.PROP_BARBELL
                    } else {
                        CanonicalRigNames.HAND_R
                    }
                }
                MotionPathTarget.FOOT -> CanonicalRigNames.TOES_R
                MotionPathTarget.NONE -> null
            }
            val isPeak = phaseKey == PhaseKey.BOTTOM || phaseKey == PhaseKey.SQUEEZE || phaseKey == PhaseKey.LOCKOUT
            fun drawDriverRing(name: String) {
                val drv = projectedSkeleton.getScreen(name) ?: return
                if (!drv[0].isFinite() || !drv[1].isFinite()) return
                drawCircle(
                    color = overlayInk.copy(alpha = if (isPeak) 0.56f else 0.40f),
                    radius = (if (isPeak) 4.8f else 3.9f).dp.toPx(),
                    center = Offset(drv[0], drv[1]),
                    style = ringStroke
                )
                drawCircle(
                    color = overlayInk.copy(alpha = 0.68f),
                    radius = 1.4.dp.toPx(),
                    center = Offset(drv[0], drv[1])
                )
            }
            if (driverName != null) {
                drawDriverRing(driverName)
                if (projectedSkeleton.secondaryMotionCount >= 2 && driverName == CanonicalRigNames.HAND_R) {
                    drawDriverRing(CanonicalRigNames.HAND_L)
                }
            }
        }

        // 2. Phase-triggered FormGuide anchored strictly to live Filament joint positions
        val guideStroke = 1.5.dp.toPx()
        val guideColor = overlayInk.copy(alpha = 0.50f)
        val yawRad = projectedSkeleton.yawDeg * (PI / 180.0).toFloat()
        val frontFade = 1f - ((abs(sin(yawRad)) - 0.72f) / 0.24f).coerceIn(0f, 1f)

        when (clipEntry.formGuide) {
            FormGuide.NONE -> Unit

            FormGuide.SQUAT_DEPTH_LINE -> if (phaseKey == PhaseKey.BOTTOM) {
                // Choose camera-facing knee based on orbit yaw (cos >= 0 -> right side, cos < 0 -> left side)
                val kneeName = if (cos(yawRad) >= 0f) CanonicalRigNames.LOWER_LEG_R else CanonicalRigNames.LOWER_LEG_L
                val knee = projectedSkeleton.getWorld(kneeName)
                val hip = projectedSkeleton.getWorld(CanonicalRigNames.HIPS)
                if (knee != null && hip != null) {
                    val okA = projectedSkeleton.projectWorld(knee[0], knee[1], hip[2] - 0.20f, pA)
                    val okB = projectedSkeleton.projectWorld(knee[0], knee[1], knee[2] + 0.16f, pB)
                    if (okA && okB) {
                        drawLine(guideColor, Offset(pA[0], pA[1]), Offset(pB[0], pB[1]), guideStroke, pathEffect = OVERLAY_DASH)
                    }
                }
            }

            FormGuide.BAR_PATH_LINE -> {
                // Anchor to fixed midfoot / starting bar reference so users can see true vertical bar-path discipline
                val refZ = if (projectedSkeleton.hasBarPathAnchor) {
                    projectedSkeleton.barPathAnchorZ
                } else {
                    projectedSkeleton.getWorld(CanonicalRigNames.FOOT_R)?.get(2)
                        ?: projectedSkeleton.getWorld(CanonicalRigNames.PROP_BARBELL)?.get(2)
                }
                if (refZ != null) {
                    val barY = projectedSkeleton.getWorld(CanonicalRigNames.PROP_BARBELL)?.get(1) ?: 1.85f
                    val topY = max(1.90f, barY + 0.15f)
                    val okA = projectedSkeleton.projectWorld(0f, 0.02f, refZ, pA)
                    val okB = projectedSkeleton.projectWorld(0f, topY, refZ, pB)
                    if (okA && okB) {
                        drawLine(
                            overlayInk.copy(alpha = 0.38f * (0.4f + 0.6f * frontFade)),
                            Offset(pA[0], pA[1]), Offset(pB[0], pB[1]),
                            guideStroke, pathEffect = OVERLAY_DASH
                        )
                    }
                }
            }

            FormGuide.PLANK_ALIGNMENT -> if (frontFade > 0.02f) {
                val footName = if (cos(yawRad) >= 0f) CanonicalRigNames.FOOT_R else CanonicalRigNames.FOOT_L
                val ankle = projectedSkeleton.getScreen(footName)
                val chest = projectedSkeleton.getScreen(CanonicalRigNames.CHEST)
                if (ankle != null && chest != null && ankle[0].isFinite() && chest[0].isFinite()) {
                    val dx = chest[0] - ankle[0]; val dy = chest[1] - ankle[1]
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val lift = 14.dp.toPx()
                    var nx = (-dy / len) * lift; var ny = (dx / len) * lift
                    if (ny > 0f) { nx = -nx; ny = -ny }
                    drawLine(
                        overlayInk.copy(alpha = 0.48f * frontFade),
                        Offset(ankle[0] + nx, ankle[1] + ny),
                        Offset(chest[0] + nx, chest[1] + ny),
                        guideStroke, StrokeCap.Round, pathEffect = OVERLAY_DASH
                    )
                }
            }

            FormGuide.NEUTRAL_SPINE -> if (frontFade > 0.02f) {
                val hip = projectedSkeleton.getScreen(CanonicalRigNames.HIPS)
                val chest = projectedSkeleton.getScreen(CanonicalRigNames.CHEST)
                if (hip != null && chest != null && hip[0].isFinite() && chest[0].isFinite()) {
                    val dx = chest[0] - hip[0]; val dy = chest[1] - hip[1]
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val lift = 12.dp.toPx()
                    var nx = (-dy / len) * lift; var ny = (dx / len) * lift
                    if (ny > 0f) { nx = -nx; ny = -ny }
                    drawLine(
                        overlayInk.copy(alpha = 0.46f * frontFade),
                        Offset(hip[0] + nx, hip[1] + ny),
                        Offset(chest[0] + nx, chest[1] + ny),
                        guideStroke, StrokeCap.Round, pathEffect = OVERLAY_DASH
                    )
                }
            }

            FormGuide.CHIN_OVER_BAR -> if (phaseKey == PhaseKey.SQUEEZE) {
                val handR = projectedSkeleton.getWorld(CanonicalRigNames.HAND_R)
                val handL = projectedSkeleton.getWorld(CanonicalRigNames.HAND_L)
                if (handR != null) {
                    val spanX = if (handL != null) max(0.36f, abs(handL[0] - handR[0]) * 0.6f) else 0.42f
                    val barY = if (handL != null) (handR[1] + handL[1]) * 0.5f else handR[1]
                    val barZ = if (handL != null) (handR[2] + handL[2]) * 0.5f else handR[2]
                    val okA = projectedSkeleton.projectWorld(-spanX, barY, barZ, pA)
                    val okB = projectedSkeleton.projectWorld(spanX, barY, barZ, pB)
                    if (okA && okB) {
                        drawLine(guideColor, Offset(pA[0], pA[1]), Offset(pB[0], pB[1]), guideStroke, pathEffect = OVERLAY_DASH)
                    }
                }
            }

            FormGuide.LOCKOUT_STACK -> if (phaseKey == PhaseKey.LOCKOUT) {
                val chest = projectedSkeleton.getWorld(CanonicalRigNames.CHEST)
                if (chest != null) {
                    val handY = projectedSkeleton.getWorld(CanonicalRigNames.HAND_R)?.get(1) ?: 2.0f
                    val topY = max(2.15f, handY + 0.14f)
                    val okA = projectedSkeleton.projectWorld(0f, 0.04f, chest[2], pA)
                    val okB = projectedSkeleton.projectWorld(0f, topY, chest[2], pB)
                    if (okA && okB) {
                        drawLine(
                            overlayInk.copy(alpha = 0.40f * (0.45f + 0.55f * frontFade)),
                            Offset(pA[0], pA[1]), Offset(pB[0], pB[1]),
                            guideStroke, pathEffect = OVERLAY_DASH
                        )
                    }
                }
            }
        }

        // 3. Scrub track at bottom of stage
        drawScrubTrack(t, phases, isScrubbing, isPlaying, accentColor = accentColor)
    }
}
