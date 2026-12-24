package com.wodgen.ultimate.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.engine.animation.Contact
import com.wodgen.ultimate.engine.animation.EquipmentProp
import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.LateralProfile
import com.wodgen.ultimate.engine.animation.MotionPathData
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.MutablePose3D
import com.wodgen.ultimate.engine.animation.MutableVec2
import com.wodgen.ultimate.engine.animation.MutableVec3
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.PhaseWindow
import com.wodgen.ultimate.engine.animation.ProjectedPoint3D
import com.wodgen.ultimate.engine.animation.StageCamera3D
import com.wodgen.ultimate.engine.animation.WorldRect
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val MAX_PRIMITIVES = 48
private const val BARBELL_SLEEVE_HALF_Z = 0.56f
private const val BARBELL_PLATE_Z = 0.46f
private const val DISC_SEGMENTS = 18

internal enum class PrimKind {
    CAPSULE,
    FOOT,
    TORSO,
    HEAD,
    BAR_SHAFT,
    BAR_PLATE,
    RING_STRAP,
    RING_LOOP,
    DUMBBELL,
    KETTLEBELL,
    JOINT_DOT,
    CONTACT_DOT
}

/**
 * Reusable 3D draw command pooled in [RenderPool3D] for zero-allocation painter's-algorithm sorting.
 */
internal class Primitive3D {
    var kind: PrimKind = PrimKind.CAPSULE
    var sortDepth: Float = 0f
    var ax: Float = 0f
    var ay: Float = 0f
    var az: Float = 0f
    var bx: Float = 0f
    var by: Float = 0f
    var bz: Float = 0f
    var cx: Float = 0f
    var cy: Float = 0f
    var cz: Float = 0f
    var rA: Float = 0f
    var rB: Float = 0f
    var rC: Float = 0f
    var flag: Boolean = false
}

/**
 * Preallocated 3D rendering workspace reused across 60–120 Hz Canvas frames.
 */
internal class RenderPool3D {
    val camera = StageCamera3D()
    val pose3D = MutablePose3D()
    val scratchPath = Path()
    val scratchJoint2D = MutableVec2()
    val scratchDir3D = MutableVec3()
    val pA = ProjectedPoint3D()
    val pB = ProjectedPoint3D()
    val pC = ProjectedPoint3D()
    val pD = ProjectedPoint3D()

    private val items = Array(MAX_PRIMITIVES) { Primitive3D() }
    var count: Int = 0
        private set

    fun clear() {
        count = 0
    }

    private fun nextSlot(): Primitive3D? {
        if (count >= MAX_PRIMITIVES) return null
        return items[count++]
    }

    fun addCapsule(a: MutableVec3, b: MutableVec3, rA: Float, rB: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.CAPSULE
        slot.ax = a.x; slot.ay = a.y; slot.az = a.z
        slot.bx = b.x; slot.by = b.y; slot.bz = b.z
        slot.rA = rA; slot.rB = rB
        cam.projectInto((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f, (a.z + b.z) * 0.5f, pA)
        slot.sortDepth = pA.depth
    }

    fun addFoot(heel: MutableVec3, toe: MutableVec3, heelR: Float, toeR: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.FOOT
        slot.ax = heel.x; slot.ay = heel.y; slot.az = heel.z
        slot.bx = toe.x; slot.by = toe.y; slot.bz = toe.z
        slot.rA = heelR; slot.rB = toeR
        cam.projectInto((heel.x + toe.x) * 0.5f, (heel.y + toe.y) * 0.5f, (heel.z + toe.z) * 0.5f, pA)
        slot.sortDepth = pA.depth
    }

    fun addTorso(
        hip: MutableVec3,
        mid: MutableVec3,
        shoulder: MutableVec3,
        hipLat: Float,
        shoulderLat: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.TORSO
        slot.ax = hip.x; slot.ay = hip.y; slot.az = hip.z
        slot.bx = mid.x; slot.by = mid.y; slot.bz = mid.z
        slot.cx = shoulder.x; slot.cy = shoulder.y; slot.cz = shoulder.z
        slot.rA = hipLat; slot.rB = shoulderLat
        cam.projectInto(mid.x, mid.y, mid.z, pA)
        slot.sortDepth = pA.depth
    }

    fun addHead(neckTop: MutableVec3, head: MutableVec3, radius: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.HEAD
        slot.ax = neckTop.x; slot.ay = neckTop.y; slot.az = neckTop.z
        slot.bx = head.x; slot.by = head.y; slot.bz = head.z
        slot.rA = radius
        cam.projectInto(head.x, head.y, head.z, pA)
        slot.sortDepth = pA.depth + 0.02f
    }

    fun addBarShaft(bar: MutableVec3, halfZ: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.BAR_SHAFT
        slot.ax = bar.x; slot.ay = bar.y; slot.az = -halfZ
        slot.bx = bar.x; slot.by = bar.y; slot.bz = halfZ
        cam.projectInto(bar.x, bar.y, 0f, pA)
        slot.sortDepth = pA.depth + 0.015f
    }

    fun addBarPlate(bar: MutableVec3, zPos: Float, radius: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.BAR_PLATE
        slot.ax = bar.x; slot.ay = bar.y; slot.az = zPos
        slot.rA = radius
        cam.projectInto(bar.x, bar.y, zPos, pA)
        slot.sortDepth = pA.depth
    }

    fun addRingStrap(anchor: MutableVec3, end: MutableVec3, isVolt: Boolean, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.RING_STRAP
        slot.ax = anchor.x; slot.ay = anchor.y; slot.az = anchor.z
        slot.bx = end.x; slot.by = end.y; slot.bz = end.z
        slot.flag = isVolt
        cam.projectInto((anchor.x + end.x) * 0.5f, (anchor.y + end.y) * 0.5f, (anchor.z + end.z) * 0.5f, pA)
        slot.sortDepth = pA.depth - 0.01f
    }

    fun addRingLoop(center: MutableVec3, radius: Float, isVolt: Boolean, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.RING_LOOP
        slot.ax = center.x; slot.ay = center.y; slot.az = center.z
        slot.rA = radius
        slot.flag = isVolt
        cam.projectInto(center.x, center.y, center.z, pA)
        slot.sortDepth = pA.depth - 0.005f
    }

    fun addDumbbell(centerX: Float, centerY: Float, centerZ: Float, headR: Float, handleHalfLen: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.DUMBBELL
        slot.ax = centerX; slot.ay = centerY; slot.az = centerZ
        slot.rA = headR; slot.rB = handleHalfLen
        cam.projectInto(centerX, centerY, centerZ, pA)
        slot.sortDepth = pA.depth + 0.025f
    }

    fun addKettlebell(
        handX: Float,
        handY: Float,
        handZ: Float,
        hangDirX: Float,
        hangDirY: Float,
        bodyR: Float,
        handleH: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.KETTLEBELL
        slot.ax = handX; slot.ay = handY; slot.az = handZ
        slot.bx = hangDirX; slot.by = hangDirY; slot.bz = 0f
        slot.rA = bodyR; slot.rB = handleH
        cam.projectInto(handX, handY, handZ, pA)
        slot.sortDepth = pA.depth + 0.02f
    }

    fun addJointDot(v: MutableVec3, radiusScale: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.JOINT_DOT
        slot.ax = v.x; slot.ay = v.y; slot.az = v.z
        slot.rA = radiusScale
        cam.projectInto(v.x, v.y, v.z, pA)
        slot.sortDepth = pA.depth + 0.03f
    }

    fun addContactDot(x: Float, y: Float, z: Float, alpha: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.CONTACT_DOT
        slot.ax = x; slot.ay = y; slot.az = z
        slot.rA = alpha
        cam.projectInto(x, y, z, pA)
        slot.sortDepth = pA.depth + 0.04f
    }

    fun sortBackToFront() {
        for (i in 1 until count) {
            val key = items[i]
            val keyDepth = key.sortDepth
            var j = i - 1
            while (j >= 0 && items[j].sortDepth > keyDepth) {
                items[j + 1] = items[j]
                j--
            }
            items[j + 1] = key
        }
    }

    fun forEachSorted(block: (Primitive3D) -> Unit) {
        for (i in 0 until count) {
            block(items[i])
        }
    }
}

internal fun DrawScope.drawStageEnvironment3D(
    prop: EquipmentProp,
    viewport: WorldRect,
    lateral: LateralProfile,
    pool: RenderPool3D
) {
    val cam = pool.camera
    val pA = pool.pA
    val pB = pool.pB
    val pC = pool.pC
    val pD = pool.pD

    // Perspective 3D studio floor grid on y = 0.
    val gridMinX = viewport.minX - 0.15f
    val gridMaxX = viewport.maxX + 0.15f
    val gridHalfZ = 0.68f
    val gridColor = WodColors.LineStrong.copy(alpha = 0.22f)
    val gridStroke = 1.dp.toPx()

    val stepZ = 0.34f
    var gz = -gridHalfZ
    while (gz <= gridHalfZ + 0.01f) {
        cam.projectInto(gridMinX, 0f, gz, pA)
        cam.projectInto(gridMaxX, 0f, gz, pB)
        val isCenter = abs(gz) < 0.05f
        drawLine(
            color = if (isCenter) WodColors.StageFloor else gridColor,
            start = Offset(pA.x, pA.y),
            end = Offset(pB.x, pB.y),
            strokeWidth = if (isCenter) 1.5.dp.toPx() else gridStroke
        )
        gz += stepZ
    }

    val stepX = 0.5f
    var gx = kotlin.math.ceil(gridMinX / stepX) * stepX
    while (gx <= gridMaxX) {
        cam.projectInto(gx, 0f, -gridHalfZ, pA)
        cam.projectInto(gx, 0f, gridHalfZ, pB)
        drawLine(
            color = gridColor,
            start = Offset(pA.x, pA.y),
            end = Offset(pB.x, pB.y),
            strokeWidth = gridStroke
        )
        gx += stepX
    }

    when (prop) {
        is EquipmentProp.Rings -> {
            val halfSpan = maxOf(lateral.gripHalfWidth + 0.22f, 0.46f)
            cam.projectInto(prop.anchor.x, prop.rigBeamY, -halfSpan, pA)
            cam.projectInto(prop.anchor.x, prop.rigBeamY, halfSpan, pB)
            drawLine(
                color = WodColors.StageRig,
                start = Offset(pA.x, pA.y),
                end = Offset(pB.x, pB.y),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Anchor mounts at +/- gripHalfWidth.
            for (sign in intArrayOf(-1, 1)) {
                cam.projectInto(prop.anchor.x, prop.anchor.y, sign * lateral.gripHalfWidth, pA)
                drawCircle(WodColors.InkMuted, radius = 3.dp.toPx(), center = Offset(pA.x, pA.y))
            }
        }

        is EquipmentProp.PullupBar -> {
            val barHalfZ = 0.56f
            // Horizontal pull-up bar span + overhead crossbeam + twin side uprights.
            cam.projectInto(prop.anchor.x, prop.rigBeamY, -barHalfZ, pA)
            cam.projectInto(prop.anchor.x, prop.rigBeamY, barHalfZ, pB)
            drawLine(
                color = WodColors.StageRig.copy(alpha = 0.65f),
                start = Offset(pA.x, pA.y),
                end = Offset(pB.x, pB.y),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            for (sign in intArrayOf(-1, 1)) {
                val uz = sign * barHalfZ
                cam.projectInto(prop.anchor.x, prop.rigBeamY, uz, pA)
                cam.projectInto(prop.anchor.x, prop.anchor.y, uz, pB)
                drawLine(
                    color = WodColors.StageRig.copy(alpha = 0.8f),
                    start = Offset(pA.x, pA.y),
                    end = Offset(pB.x, pB.y),
                    strokeWidth = 2.5.dp.toPx()
                )
            }
            cam.projectInto(prop.anchor.x, prop.anchor.y, -barHalfZ, pA)
            cam.projectInto(prop.anchor.x, prop.anchor.y, barHalfZ, pB)
            drawLine(
                color = WodColors.StageRig,
                start = Offset(pA.x, pA.y),
                end = Offset(pB.x, pB.y),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        is EquipmentProp.AbMat -> {
            val halfW = prop.width * 0.5f
            val halfZ = 0.16f
            val path = pool.scratchPath
            // Draw back profile, top bridge, and front profile for 3D cushion volume.
            for (sign in intArrayOf(-1, 1)) {
                val z = sign * halfZ
                cam.projectInto(prop.x - halfW, 0f, z, pA)
                cam.projectInto(prop.x + halfW * 0.15f, prop.height * 1.35f, z, pB)
                cam.projectInto(prop.x + halfW, 0f, z, pC)
                path.reset()
                path.moveTo(pA.x, pA.y)
                path.quadraticTo(pB.x, pB.y, pC.x, pC.y)
                path.close()
                drawPath(path = path, color = WodColors.PanelHover.copy(alpha = if (sign > 0) 0.92f else 0.65f))
                drawPath(
                    path = path,
                    color = WodColors.StageRig.copy(alpha = if (sign > 0) 0.9f else 0.55f),
                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                )
            }
            cam.projectInto(prop.x, prop.height, -halfZ, pA)
            cam.projectInto(prop.x, prop.height, halfZ, pB)
            drawLine(WodColors.StageRig.copy(alpha = 0.7f), Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = 1.4.dp.toPx())
        }

        is EquipmentProp.PlyoBox -> {
            drawPlyoBox3D(prop, pool, pA, pB, pC, pD)
        }

        else -> Unit
    }
}

private fun DrawScope.drawPlyoBox3D(
    box: EquipmentProp.PlyoBox,
    pool: RenderPool3D,
    pA: ProjectedPoint3D,
    pB: ProjectedPoint3D,
    pC: ProjectedPoint3D,
    pD: ProjectedPoint3D
) {
    val cam = pool.camera
    val path = pool.scratchPath
    val x0 = box.x - box.width * 0.5f
    val x1 = box.x + box.width * 0.5f
    val h = box.height
    val z0 = -box.depth * 0.5f
    val z1 = box.depth * 0.5f

    fun drawQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        fill: Color,
        stroke: Color
    ) {
        cam.projectInto(ax, ay, az, pA)
        cam.projectInto(bx, by, bz, pB)
        cam.projectInto(cx, cy, cz, pC)
        cam.projectInto(dx, dy, dz, pD)
        path.reset()
        path.moveTo(pA.x, pA.y)
        path.lineTo(pB.x, pB.y)
        path.lineTo(pC.x, pC.y)
        path.lineTo(pD.x, pD.y)
        path.close()
        drawPath(path = path, color = fill)
        drawPath(path = path, color = stroke, style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
    }

    val sideFill = WodColors.Panel.copy(alpha = 0.88f)
    val frontFill = WodColors.PanelHover.copy(alpha = 0.90f)
    val topFill = WodColors.PanelHover
    val edge = WodColors.StageRig.copy(alpha = 0.85f)

    // Back faces first, then front/side faces, then top deck with Volt accent edge.
    drawQuad(x0, 0f, z0, x1, 0f, z0, x1, h, z0, x0, h, z0, sideFill.copy(alpha = 0.5f), edge.copy(alpha = 0.45f))
    drawQuad(x0, 0f, z0, x0, 0f, z1, x0, h, z1, x0, h, z0, frontFill, edge)
    drawQuad(x1, 0f, z0, x1, 0f, z1, x1, h, z1, x1, h, z0, sideFill, edge)
    drawQuad(x0, 0f, z1, x1, 0f, z1, x1, h, z1, x0, h, z1, frontFill, edge)
    drawQuad(x0, h, z0, x1, h, z0, x1, h, z1, x0, h, z1, topFill, WodColors.Volt.copy(alpha = 0.55f))
}

internal fun DrawScope.drawMotionPathArc3D(
    motionPath: MotionPathData,
    target: MotionPathTarget,
    pose: MutableEvaluatedPose,
    pool: RenderPool3D
) {
    val points = motionPath.points
    if (points.isEmpty()) return

    val cam = pool.camera
    val pA = pool.pA
    val pB = pool.pB
    val dotRadius = 1.6.dp.toPx()
    val dotColor = WodColors.Volt.copy(alpha = 0.24f)

    for (i in points.indices) {
        val pt = points[i]
        cam.projectInto(pt.x, pt.y, 0f, pA)
        drawCircle(color = dotColor, radius = dotRadius, center = Offset(pA.x, pA.y))
    }

    // Directional chevron projected cleanly in screen space at peak turnaround.
    val peakIdx = motionPath.peakIndex
    val dir = motionPath.approachDir
    if (peakIdx in points.indices && hypot(dir.x, dir.y) > 0.5f) {
        val peakWorld = points[peakIdx]
        cam.projectInto(peakWorld.x, peakWorld.y, 0f, pA)
        cam.projectInto(peakWorld.x - dir.x * 0.08f, peakWorld.y - dir.y * 0.08f, 0f, pB)
        val sdx = pA.x - pB.x
        val sdy = pA.y - pB.y
        val sLen = hypot(sdx, sdy)
        if (sLen > 1f) {
            val sx = sdx / sLen
            val sy = sdy / sLen
            val wingLen = 5.dp.toPx()
            val backX = -sx * wingLen * 0.82f
            val backY = -sy * wingLen * 0.82f
            val perpX = -sy * wingLen * 0.58f
            val perpY = sx * wingLen * 0.58f
            val chevronColor = WodColors.Volt.copy(alpha = 0.65f)
            val chevronStroke = 1.5.dp.toPx()
            drawLine(
                color = chevronColor,
                start = Offset(pA.x + backX + perpX, pA.y + backY + perpY),
                end = Offset(pA.x, pA.y),
                strokeWidth = chevronStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = chevronColor,
                start = Offset(pA.x + backX - perpX, pA.y + backY - perpY),
                end = Offset(pA.x, pA.y),
                strokeWidth = chevronStroke,
                cap = StrokeCap.Round
            )
        }
    }

    if (KinematicsEvaluator.readDriverJointInto(target, pose, pool.scratchJoint2D)) {
        cam.projectInto(pool.scratchJoint2D.x, pool.scratchJoint2D.y, 0f, pA)
        val activePt = Offset(pA.x, pA.y)
        drawCircle(color = WodColors.Volt.copy(alpha = 0.26f), radius = 5.5.dp.toPx(), center = activePt)
        drawCircle(color = WodColors.Volt, radius = 2.7.dp.toPx(), center = activePt)
    }
}

internal fun DrawScope.drawFormGuide3D(
    guide: FormGuide,
    prop: EquipmentProp,
    pose: MutableEvaluatedPose,
    lateral: LateralProfile,
    pool: RenderPool3D,
    dashEffect: PathEffect
) {
    val cam = pool.camera
    val pA = pool.pA
    val pB = pool.pB
    val guideColor = WodColors.Volt.copy(alpha = 0.68f)
    val guideStroke = 1.5.dp.toPx()

    when (guide) {
        FormGuide.NONE -> Unit

        FormGuide.SQUAT_DEPTH_LINE -> {
            if (pose.phaseKey != PhaseKey.BOTTOM) return
            val zRef = lateral.stanceHalfWidth + lateral.kneeOutZ
            cam.projectInto(pose.hip.x - 0.20f, pose.knee.y, zRef, pA)
            cam.projectInto(pose.knee.x + 0.16f, pose.knee.y, zRef, pB)
            drawLine(guideColor, Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = guideStroke, pathEffect = dashEffect)
            if (pose.hip.y < pose.knee.y) {
                cam.projectInto(pose.hip.x, pose.knee.y, lateral.hipHalfWidth, pA)
                cam.projectInto(pose.hip.x, pose.hip.y, lateral.hipHalfWidth, pB)
                drawLine(WodColors.Volt.copy(alpha = 0.85f), Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = 1.5.dp.toPx())
            }
        }

        FormGuide.PLANK_ALIGNMENT -> {
            val active = pose.phaseKey == PhaseKey.PULL ||
                pose.phaseKey == PhaseKey.SQUEEZE ||
                pose.phaseKey == PhaseKey.LOWER ||
                pose.phaseKey == PhaseKey.DESCEND ||
                pose.phaseKey == PhaseKey.BOTTOM ||
                pose.phaseKey == PhaseKey.PUSH
            if (!active) return
            cam.projectInto(pose.ankle.x, pose.ankle.y, 0f, pA)
            cam.projectInto(pose.shoulder.x, pose.shoulder.y, 0f, pB)
            val dx = pB.x - pA.x
            val dy = pB.y - pA.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val lift = (0.145f * pA.scale).coerceIn(8.dp.toPx(), 24.dp.toPx())
            var nx = (-dy / len) * lift
            var ny = (dx / len) * lift
            if (ny > 0f) {
                nx = -nx
                ny = -ny
            }
            drawLine(
                color = guideColor,
                start = Offset(pA.x + nx, pA.y + ny),
                end = Offset(pB.x + nx, pB.y + ny),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
        }

        FormGuide.BAR_PATH_LINE -> {
            val midfootX = pose.ankle.x + 0.065f
            cam.projectInto(midfootX, 0.02f, 0f, pA)
            cam.projectInto(midfootX, 1.90f, 0f, pB)
            drawLine(guideColor.copy(alpha = 0.52f), Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = guideStroke, pathEffect = dashEffect)
        }

        FormGuide.CHIN_OVER_BAR -> {
            if (pose.phaseKey != PhaseKey.SQUEEZE || prop !is EquipmentProp.PullupBar) return
            cam.projectInto(prop.anchor.x, prop.anchor.y, -0.42f, pA)
            cam.projectInto(prop.anchor.x, prop.anchor.y, 0.42f, pB)
            drawLine(guideColor, Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = guideStroke, pathEffect = dashEffect)
        }
    }
}

internal fun DrawScope.drawPoseAndProps3D(
    prop: EquipmentProp,
    pose: MutableEvaluatedPose,
    lateral: LateralProfile,
    pool: RenderPool3D
) {
    val cam = pool.camera
    val p3 = pool.pose3D
    p3.liftFrom(pose, lateral)

    pool.clear()

    // Legs & feet (both sides).
    pool.addCapsule(p3.leftHip, p3.leftKnee, 0.064f, 0.043f, cam)
    pool.addCapsule(p3.leftKnee, p3.leftAnkle, 0.044f, 0.028f, cam)
    pool.addFoot(p3.leftHeel, p3.leftToe, 0.028f, 0.020f, cam)

    pool.addCapsule(p3.rightHip, p3.rightKnee, 0.064f, 0.043f, cam)
    pool.addCapsule(p3.rightKnee, p3.rightAnkle, 0.044f, 0.028f, cam)
    pool.addFoot(p3.rightHeel, p3.rightToe, 0.028f, 0.020f, cam)

    // Sculpted 3D torso + clavicle/pelvis bridges + neck + head.
    pool.addCapsule(p3.leftHip, p3.rightHip, 0.056f, 0.056f, cam)
    pool.addCapsule(p3.leftShoulder, p3.rightShoulder, 0.052f, 0.052f, cam)
    pool.addTorso(p3.hipCenter, p3.midSpine, p3.shoulderCenter, lateral.hipHalfWidth, lateral.shoulderHalfWidth, cam)
    pool.addCapsule(p3.shoulderCenter, p3.neckTop, 0.036f, 0.031f, cam)
    pool.addHead(p3.neckTop, p3.head, 0.105f, cam)

    // Arms (both sides).
    pool.addCapsule(p3.leftShoulder, p3.leftElbow, 0.041f, 0.029f, cam)
    pool.addCapsule(p3.leftElbow, p3.leftHand, 0.029f, 0.021f, cam)
    pool.addCapsule(p3.rightShoulder, p3.rightElbow, 0.041f, 0.029f, cam)
    pool.addCapsule(p3.rightElbow, p3.rightHand, 0.029f, 0.021f, cam)

    // Articulation markers on primary joints.
    pool.addJointDot(p3.rightHip, 1.0f, cam)
    pool.addJointDot(p3.leftHip, 0.9f, cam)
    pool.addJointDot(p3.rightKnee, 1.0f, cam)
    pool.addJointDot(p3.leftKnee, 0.9f, cam)
    pool.addJointDot(p3.rightShoulder, 1.0f, cam)
    pool.addJointDot(p3.leftShoulder, 0.9f, cam)
    pool.addJointDot(p3.rightElbow, 0.85f, cam)
    pool.addJointDot(p3.leftElbow, 0.85f, cam)

    // Equipment props in true 3D.
    when {
        prop is EquipmentProp.Rings && p3.hasRing -> {
            pool.addRingStrap(p3.leftRingAnchor, p3.leftRingStrapEnd, isVolt = false, cam)
            pool.addRingLoop(p3.leftRingCenter, prop.ringRadius, isVolt = false, cam)
            pool.addRingStrap(p3.rightRingAnchor, p3.rightRingStrapEnd, isVolt = true, cam)
            pool.addRingLoop(p3.rightRingCenter, prop.ringRadius, isVolt = true, cam)
        }

        prop is EquipmentProp.Barbell && p3.hasBarbell -> {
            val sleeveHalf = maxOf(BARBELL_SLEEVE_HALF_Z, lateral.gripHalfWidth + 0.16f)
            val plateZ = maxOf(BARBELL_PLATE_Z, lateral.gripHalfWidth + 0.08f)
            pool.addBarShaft(p3.barbellCenter, sleeveHalf, cam)
            pool.addBarPlate(p3.barbellCenter, -plateZ, prop.plateRadius, cam)
            pool.addBarPlate(p3.barbellCenter, plateZ, prop.plateRadius, cam)
        }

        prop is EquipmentProp.Dumbbell -> {
            if (lateral.gripHalfWidth <= 0.10f) {
                // Single shared goblet / chest dumbbell centered between both hands.
                pool.addDumbbell(
                    (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                    (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                    0f,
                    prop.headRadius,
                    prop.handleHalfLen,
                    cam
                )
            } else {
                pool.addDumbbell(p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, prop.headRadius, prop.handleHalfLen, cam)
                pool.addDumbbell(p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, prop.headRadius, prop.handleHalfLen, cam)
            }
        }

        prop is EquipmentProp.Kettlebell -> {
            val hx = (p3.rightHand.x + p3.leftHand.x) * 0.5f
            val hy = (p3.rightHand.y + p3.leftHand.y) * 0.5f
            // Align bell along forearm-extension direction for natural swing pendulum; bias downward for rows/pulls.
            val ax = hx - p3.shoulderCenter.x
            val ay = hy - p3.shoulderCenter.y
            val aLen = hypot(ax, ay).coerceAtLeast(1e-3f)
            val isSwingOut = ax > 0.25f && ay > -0.35f
            val dirX = if (isSwingOut) ax / aLen else 0f
            val dirY = if (isSwingOut) ay / aLen else -1f
            pool.addKettlebell(hx, hy, 0f, dirX, dirY, prop.bodyRadius, prop.handleHeight, cam)
        }
    }

    // Contact highlights on both sides.
    val contacts = pose.activeContacts
    if (Contact.RINGS_GRIP in contacts || Contact.BAR_GRIP in contacts || Contact.HANDS_PINNED in contacts) {
        pool.addContactDot(p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 0.95f, cam)
        pool.addContactDot(p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 0.78f, cam)
    }
    if (Contact.HEELS_PINNED in contacts) {
        pool.addContactDot(p3.rightHeel.x, p3.rightHeel.y, p3.rightHeel.z, 0.80f, cam)
        pool.addContactDot(p3.leftHeel.x, p3.leftHeel.y, p3.leftHeel.z, 0.65f, cam)
    }
    if (Contact.TOES_PINNED in contacts) {
        pool.addContactDot(p3.rightToe.x, p3.rightToe.y, p3.rightToe.z, 0.84f, cam)
        pool.addContactDot(p3.leftToe.x, p3.leftToe.y, p3.leftToe.z, 0.68f, cam)
    }
    if (Contact.FEET_FLAT in contacts) {
        pool.addContactDot(p3.rightHeel.x, p3.rightHeel.y, p3.rightHeel.z, 0.76f, cam)
        pool.addContactDot(p3.rightToe.x, p3.rightToe.y, p3.rightToe.z, 0.76f, cam)
        pool.addContactDot(p3.leftHeel.x, p3.leftHeel.y, p3.leftHeel.z, 0.60f, cam)
        pool.addContactDot(p3.leftToe.x, p3.leftToe.y, p3.leftToe.z, 0.60f, cam)
    }
    if (Contact.BAR_ON_FLOOR in contacts && prop is EquipmentProp.Barbell && p3.hasBarbell) {
        val plateZ = maxOf(BARBELL_PLATE_Z, lateral.gripHalfWidth + 0.08f)
        pool.addContactDot(p3.barbellCenter.x, 0f, plateZ, 0.85f, cam)
        pool.addContactDot(p3.barbellCenter.x, 0f, -plateZ, 0.70f, cam)
    }

    pool.sortBackToFront()

    val pA = pool.pA
    val pB = pool.pB
    val pC = pool.pC
    val path = pool.scratchPath

    pool.forEachSorted { prim ->
        val shade = cam.depthShade(prim.sortDepth)
        val limbColor = lerp(WodColors.FigureFar, WodColors.Ink, shade)

        when (prim.kind) {
            PrimKind.CAPSULE -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val rStart = (prim.rA * pA.scale).coerceIn(1.6.dp.toPx(), 10.dp.toPx())
                val rEnd = (prim.rB * pB.scale).coerceIn(1.4.dp.toPx(), 9.dp.toPx())
                drawTaperedLimb(Offset(pA.x, pA.y), Offset(pB.x, pB.y), rStart, rEnd, limbColor, path)
            }

            PrimKind.FOOT -> {
                // Lift foot segment by radius along world +Y so sole sits cleanly on floor plane.
                cam.projectInto(prim.ax, prim.ay + prim.rA, prim.az, pA)
                cam.projectInto(prim.bx, prim.by + prim.rB, prim.bz, pB)
                val rStart = (prim.rA * pA.scale).coerceIn(1.5.dp.toPx(), 5.dp.toPx())
                val rEnd = (prim.rB * pB.scale).coerceIn(1.3.dp.toPx(), 4.dp.toPx())
                drawTaperedLimb(Offset(pA.x, pA.y), Offset(pB.x, pB.y), rStart, rEnd, limbColor, path)
            }

            PrimKind.TORSO -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                cam.projectInto(prim.cx, prim.cy, prim.cz, pC)
                val yawRad = cam.yawDeg * (PI / 180.0).toFloat()
                val absCos = abs(cos(yawRad))
                val absSin = abs(sin(yawRad))
                val hipHalf = hypot(0.084f * absCos, prim.rA * absSin) * pA.scale
                val waistHalf = hypot(0.068f * absCos, (prim.rA * 1.12f) * absSin) * pB.scale
                val chestHalf = hypot(0.096f * absCos, prim.rB * absSin) * pC.scale
                val torsoColor = lerp(WodColors.FigureFar, WodColors.Ink, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))
                drawTorso(
                    hip = Offset(pA.x, pA.y),
                    midSpine = Offset(pB.x, pB.y),
                    shoulder = Offset(pC.x, pC.y),
                    hipHalfWidth = hipHalf,
                    waistHalfWidth = waistHalf,
                    chestHalfWidth = chestHalf,
                    color = torsoColor,
                    path = path
                )
            }

            PrimKind.HEAD -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val headR = (prim.rA * pB.scale).coerceIn(5.dp.toPx(), 16.dp.toPx())
                drawHead3D(
                    neckWorldX = prim.ax,
                    neckWorldY = prim.ay,
                    headWorldX = prim.bx,
                    headWorldY = prim.by,
                    headCenter = Offset(pB.x, pB.y),
                    radius = headR,
                    fillColor = lerp(WodColors.FigureFar, WodColors.Ink, (shade * 0.55f + 0.45f).coerceIn(0f, 1f)),
                    cam = cam,
                    scratchDir = pool.scratchDir3D
                )
            }

            PrimKind.BAR_SHAFT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                drawLine(
                    color = WodColors.StageRig,
                    start = Offset(pA.x, pA.y),
                    end = Offset(pB.x, pB.y),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            PrimKind.BAR_PLATE -> {
                drawBarbellPlate3D(prim.ax, prim.ay, prim.az, prim.rA, shade, cam, pA, path)
            }

            PrimKind.RING_STRAP -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val strapColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade)
                drawLine(strapColor, Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = 2.2.dp.toPx())
            }

            PrimKind.RING_LOOP -> {
                val ringColor = lerp(WodColors.FigureFar, WodColors.Volt, (shade * 0.75f + 0.25f).coerceIn(0f, 1f))
                drawRingLoop3D(prim.ax, prim.ay, prim.az, prim.rA, ringColor, cam, pA, path)
            }

            PrimKind.DUMBBELL -> {
                drawDumbbell3D(prim.ax, prim.ay, prim.az, prim.rA, prim.rB, shade, cam, pA, pB)
            }

            PrimKind.KETTLEBELL -> {
                drawKettlebell3D(prim.ax, prim.ay, prim.az, prim.bx, prim.by, prim.rA, prim.rB, cam, pA, pB)
            }

            PrimKind.JOINT_DOT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                val r = (0.016f * prim.rA * pA.scale).coerceIn(1.3.dp.toPx(), 2.8.dp.toPx())
                drawCircle(WodColors.FigureJoint.copy(alpha = 0.75f), radius = r, center = Offset(pA.x, pA.y))
            }

            PrimKind.CONTACT_DOT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                drawCircle(WodColors.Volt.copy(alpha = prim.rA), radius = 3.dp.toPx(), center = Offset(pA.x, pA.y))
            }
        }
    }
}

private fun DrawScope.drawHead3D(
    neckWorldX: Float,
    neckWorldY: Float,
    headWorldX: Float,
    headWorldY: Float,
    headCenter: Offset,
    radius: Float,
    fillColor: Color,
    cam: StageCamera3D,
    scratchDir: MutableVec3
) {
    drawCircle(color = fillColor, radius = radius, center = headCenter)

    // World neck-up vector (ux, uy, 0) -> world forward facing vector is (uy, -ux, 0).
    val dx = headWorldX - neckWorldX
    val dy = headWorldY - neckWorldY
    val len = hypot(dx, dy).coerceAtLeast(1e-3f)
    val ux = dx / len
    val uy = dy / len
    val worldFwdX = uy
    val worldFwdY = -ux

    cam.rotateDirectionInto(worldFwdX, worldFwdY, 0f, scratchDir)
    val camFwdX = scratchDir.x
    val camFwdY = -scratchDir.y // world Y-UP -> screen Y-DOWN
    val camFwdZ = scratchDir.z

    // Hide visor cleanly when viewing from behind the head.
    if (camFwdZ < -0.22f) return

    cam.rotateDirectionInto(ux, uy, 0f, scratchDir)
    val camUpX = scratchDir.x
    val camUpY = -scratchDir.y

    cam.rotateDirectionInto(0f, 0f, 1f, scratchDir)
    val camRightX = scratchDir.x
    val camRightY = -scratchDir.y

    val visorCenterX = headCenter.x + camFwdX * radius * 0.68f + camUpX * radius * 0.12f
    val visorCenterY = headCenter.y + camFwdY * radius * 0.68f + camUpY * radius * 0.12f
    val halfSpan = radius * (0.28f + 0.24f * camFwdZ.coerceAtLeast(0f))
    val visorAlpha = ((camFwdZ + 0.22f) / 0.45f).coerceIn(0f, 1f)

    drawLine(
        color = WodColors.Canvas.copy(alpha = visorAlpha),
        start = Offset(visorCenterX - camRightX * halfSpan, visorCenterY - camRightY * halfSpan),
        end = Offset(visorCenterX + camRightX * halfSpan, visorCenterY + camRightY * halfSpan),
        strokeWidth = (radius * 0.22f).coerceIn(1.6.dp.toPx(), 3.dp.toPx()),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawBarbellPlate3D(
    wx: Float,
    wy: Float,
    wz: Float,
    radius: Float,
    shade: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    // Bumper plate disc lives in the XY plane at constant world Z.
    buildXYDiscPath(wx, wy, wz, radius, cam, scratch, path)
    val rimColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade)
    drawPath(path = path, color = WodColors.Canvas.copy(alpha = 0.56f))
    drawPath(path = path, color = rimColor, style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round))

    // Inner hub ring + Volt collar dot.
    buildXYDiscPath(wx, wy, wz, radius * 0.30f, cam, scratch, path)
    drawPath(path = path, color = WodColors.InkMuted.copy(alpha = 0.65f), style = Stroke(width = 1.4.dp.toPx()))

    cam.projectInto(wx, wy, wz, scratch)
    drawCircle(WodColors.Volt.copy(alpha = 0.65f + 0.35f * shade), radius = 2.3.dp.toPx(), center = Offset(scratch.x, scratch.y))
}

private fun DrawScope.drawRingLoop3D(
    wx: Float,
    wy: Float,
    wz: Float,
    radius: Float,
    color: Color,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    buildXYDiscPath(wx, wy, wz, radius, cam, scratch, path)
    drawPath(path = path, color = color, style = Stroke(width = 2.8.dp.toPx(), join = StrokeJoin.Round))
}

private fun buildXYDiscPath(
    cx: Float,
    cy: Float,
    cz: Float,
    radius: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    path.reset()
    val step = (2.0 * PI / DISC_SEGMENTS).toFloat()
    for (i in 0 until DISC_SEGMENTS) {
        val ang = i * step
        cam.projectInto(cx + cos(ang) * radius, cy + sin(ang) * radius, cz, scratch)
        if (i == 0) path.moveTo(scratch.x, scratch.y) else path.lineTo(scratch.x, scratch.y)
    }
    path.close()
}

private fun DrawScope.drawDumbbell3D(
    wx: Float,
    wy: Float,
    wz: Float,
    headRadius: Float,
    handleHalfLen: Float,
    shade: Float,
    cam: StageCamera3D,
    pA: ProjectedPoint3D,
    pB: ProjectedPoint3D
) {
    val strokeColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade)
    val fillColor = lerp(WodColors.Canvas, WodColors.PanelHover, shade)

    cam.projectInto(wx - handleHalfLen, wy, wz, pA)
    cam.projectInto(wx + handleHalfLen, wy, wz, pB)
    val rA = (headRadius * pA.scale).coerceIn(3.2.dp.toPx(), 10.dp.toPx())
    val rB = (headRadius * pB.scale).coerceIn(3.2.dp.toPx(), 10.dp.toPx())

    // Draw farther head -> handle -> nearer head for clean 3D occlusion.
    val aNearer = pA.depth > pB.depth
    val backPt = if (aNearer) pB else pA
    val backR = if (aNearer) rB else rA
    val frontPt = if (aNearer) pA else pB
    val frontR = if (aNearer) rA else rB

    drawCircle(fillColor, radius = backR, center = Offset(backPt.x, backPt.y))
    drawCircle(strokeColor, radius = backR, center = Offset(backPt.x, backPt.y), style = Stroke(width = 1.8.dp.toPx()))
    drawLine(strokeColor, Offset(backPt.x, backPt.y), Offset(frontPt.x, frontPt.y), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(fillColor, radius = frontR, center = Offset(frontPt.x, frontPt.y))
    drawCircle(strokeColor, radius = frontR, center = Offset(frontPt.x, frontPt.y), style = Stroke(width = 1.8.dp.toPx()))
}

private fun DrawScope.drawKettlebell3D(
    handX: Float,
    handY: Float,
    handZ: Float,
    dirX: Float,
    dirY: Float,
    bodyRadius: Float,
    handleHeight: Float,
    cam: StageCamera3D,
    pA: ProjectedPoint3D,
    pB: ProjectedPoint3D
) {
    val bodyX = handX + dirX * (handleHeight + bodyRadius * 0.72f)
    val bodyY = handY + dirY * (handleHeight + bodyRadius * 0.72f)
    cam.projectInto(handX, handY, handZ, pA)
    cam.projectInto(bodyX, bodyY, handZ, pB)

    val bellR = (bodyRadius * pB.scale).coerceIn(5.dp.toPx(), 13.dp.toPx())
    val handleSpan = (0.06f * pA.scale).coerceIn(3.dp.toPx(), 8.dp.toPx())

    // Arched handle connecting hand grip to kettlebell sphere.
    drawLine(
        color = WodColors.Volt.copy(alpha = 0.85f),
        start = Offset(pA.x - handleSpan * 0.55f, pA.y),
        end = Offset(pA.x + handleSpan * 0.55f, pA.y),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = WodColors.StageRig,
        start = Offset(pA.x - handleSpan * 0.5f, pA.y),
        end = Offset(pB.x, pB.y),
        strokeWidth = 2.dp.toPx()
    )
    drawLine(
        color = WodColors.StageRig,
        start = Offset(pA.x + handleSpan * 0.5f, pA.y),
        end = Offset(pB.x, pB.y),
        strokeWidth = 2.dp.toPx()
    )

    drawCircle(color = WodColors.PanelHover, radius = bellR, center = Offset(pB.x, pB.y))
    drawCircle(
        color = WodColors.StageRig,
        radius = bellR,
        center = Offset(pB.x, pB.y),
        style = Stroke(width = 2.2.dp.toPx())
    )
    drawCircle(color = WodColors.Volt.copy(alpha = 0.75f), radius = 2.2.dp.toPx(), center = Offset(pB.x, pB.y))
}

internal fun DrawScope.drawScrubTrack(
    t: Float,
    phases: List<PhaseWindow>,
    isScrubbing: Boolean,
    isPlaying: Boolean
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
        color = WodColors.Volt,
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
            color = WodColors.Volt,
            radius = if (isScrubbing) 5.5.dp.toPx() else 3.5.dp.toPx(),
            center = Offset(fillX.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx()), barY)
        )
    }
}

private fun DrawScope.drawTaperedLimb(
    start: Offset,
    end: Offset,
    startRadius: Float,
    endRadius: Float,
    color: Color,
    path: Path
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy)
    if (len < 1e-3f) {
        drawCircle(color = color, radius = startRadius, center = start)
        return
    }
    val nx = -dy / len
    val ny = dx / len

    path.reset()
    path.moveTo(start.x + nx * startRadius, start.y + ny * startRadius)
    path.lineTo(end.x + nx * endRadius, end.y + ny * endRadius)
    path.lineTo(end.x - nx * endRadius, end.y - ny * endRadius)
    path.lineTo(start.x - nx * startRadius, start.y - ny * startRadius)
    path.close()

    drawPath(path = path, color = color)
    drawCircle(color = color, radius = startRadius, center = start)
    drawCircle(color = color, radius = endRadius, center = end)
}

private fun DrawScope.drawTorso(
    hip: Offset,
    midSpine: Offset,
    shoulder: Offset,
    hipHalfWidth: Float,
    waistHalfWidth: Float,
    chestHalfWidth: Float,
    color: Color,
    path: Path
) {
    fun normal(a: Offset, b: Offset): Offset {
        val ang = atan2(b.y - a.y, b.x - a.x)
        return Offset(-sin(ang), cos(ang))
    }

    val nLower = normal(hip, midSpine)
    val nUpper = normal(midSpine, shoulder)
    val nMid = Offset((nLower.x + nUpper.x) / 2f, (nLower.y + nUpper.y) / 2f)

    path.reset()
    path.moveTo(hip.x + nLower.x * hipHalfWidth, hip.y + nLower.y * hipHalfWidth)
    path.lineTo(midSpine.x + nMid.x * waistHalfWidth, midSpine.y + nMid.y * waistHalfWidth)
    path.lineTo(shoulder.x + nUpper.x * chestHalfWidth, shoulder.y + nUpper.y * chestHalfWidth)
    path.lineTo(shoulder.x - nUpper.x * chestHalfWidth, shoulder.y - nUpper.y * chestHalfWidth)
    path.lineTo(midSpine.x - nMid.x * waistHalfWidth, midSpine.y - nMid.y * waistHalfWidth)
    path.lineTo(hip.x - nLower.x * hipHalfWidth, hip.y - nLower.y * hipHalfWidth)
    path.close()

    drawPath(path = path, color = color)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 5.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
}
