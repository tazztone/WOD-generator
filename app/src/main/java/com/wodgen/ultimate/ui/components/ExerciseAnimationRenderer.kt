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
import com.wodgen.ultimate.engine.animation.DumbbellOrientation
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val MAX_PRIMITIVES = 96
private const val BARBELL_SLEEVE_HALF_Z = 0.56f
private const val BARBELL_PLATE_Z = 0.46f
private const val DISC_SEGMENTS = 18
private const val TORSO_RING_SEGMENTS = 14
private const val SHADOW_SEGMENTS = 18

internal enum class PrimKind {
    QUAD_3D,
    RIG_STRUT,
    RIG_MOUNT,
    CAPSULE,
    FOOT,
    TORSO_SEGMENT,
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
    var dx: Float = 0f
    var dy: Float = 0f
    var dz: Float = 0f
    var rA: Float = 0f
    var rB: Float = 0f
    var rC: Float = 0f
    var rD: Float = 0f
    var light: Float = 1f
    var intTag: Int = 0
    var flag: Boolean = false
}

/**
 * Preallocated 3D rendering workspace reused across 60–120 Hz Canvas frames.
 */
internal class RenderPool3D {
    val camera = StageCamera3D()
    val pose3D = MutablePose3D()
    val scratchPath = Path()
    val scratchPathB = Path()
    val scratchJoint2D = MutableVec2()
    val scratchKbDir = MutableVec2()
    val scratchDir3D = MutableVec3()
    val pA = ProjectedPoint3D()
    val pB = ProjectedPoint3D()
    val pC = ProjectedPoint3D()
    val pD = ProjectedPoint3D()
    val pE = ProjectedPoint3D()
    val pF = ProjectedPoint3D()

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

    fun addQuad3D(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        light: Float,
        isTopAccent: Boolean,
        depthBias: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.QUAD_3D
        slot.ax = ax; slot.ay = ay; slot.az = az
        slot.bx = bx; slot.by = by; slot.bz = bz
        slot.cx = cx; slot.cy = cy; slot.cz = cz
        slot.dx = dx; slot.dy = dy; slot.dz = dz
        slot.light = light
        slot.flag = isTopAccent
        cam.projectInto(
            (ax + bx + cx + dx) * 0.25f,
            (ay + by + cy + dy) * 0.25f,
            (az + bz + cz + dz) * 0.25f,
            pA
        )
        slot.sortDepth = pA.depth + depthBias
    }

    fun addRigStrut(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        strokeDp: Float,
        alpha: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.RIG_STRUT
        slot.ax = ax; slot.ay = ay; slot.az = az
        slot.bx = bx; slot.by = by; slot.bz = bz
        slot.rA = strokeDp
        slot.rB = alpha
        cam.projectInto((ax + bx) * 0.5f, (ay + by) * 0.5f, (az + bz) * 0.5f, pA)
        slot.sortDepth = pA.depth
    }

    fun addRigMount(x: Float, y: Float, z: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.RIG_MOUNT
        slot.ax = x; slot.ay = y; slot.az = z
        cam.projectInto(x, y, z, pA)
        slot.sortDepth = pA.depth + 0.005f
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

    fun addTorsoSegment(
        start: MutableVec3,
        end: MutableVec3,
        depthA: Float,
        widthA: Float,
        depthB: Float,
        widthB: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.TORSO_SEGMENT
        slot.ax = start.x; slot.ay = start.y; slot.az = start.z
        slot.bx = end.x; slot.by = end.y; slot.bz = end.z
        slot.rA = depthA; slot.rB = widthA
        slot.rC = depthB; slot.rD = widthB
        cam.projectInto((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f, (start.z + end.z) * 0.5f, pA)
        slot.sortDepth = pA.depth
    }

    fun addHead(neckTop: MutableVec3, head: MutableVec3, radius: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.HEAD
        slot.ax = neckTop.x; slot.ay = neckTop.y; slot.az = neckTop.z
        slot.bx = head.x; slot.by = head.y; slot.bz = head.z
        slot.rA = radius
        cam.projectInto(head.x, head.y, head.z, pA)
        slot.sortDepth = pA.depth + 0.01f
    }

    fun addBarShaftSegment(bar: MutableVec3, z0: Float, z1: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.BAR_SHAFT
        slot.ax = bar.x; slot.ay = bar.y; slot.az = z0
        slot.bx = bar.x; slot.by = bar.y; slot.bz = z1
        cam.projectInto(bar.x, bar.y, (z0 + z1) * 0.5f, pA)
        slot.sortDepth = pA.depth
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
        slot.sortDepth = pA.depth - 0.008f
    }

    fun addRingLoop(center: MutableVec3, radius: Float, isVolt: Boolean, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.RING_LOOP
        slot.ax = center.x; slot.ay = center.y; slot.az = center.z
        slot.rA = radius
        slot.flag = isVolt
        cam.projectInto(center.x, center.y, center.z, pA)
        slot.sortDepth = pA.depth - 0.004f
    }

    fun addDumbbell(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        headR: Float,
        handleHalfLen: Float,
        orientation: DumbbellOrientation,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.DUMBBELL
        slot.ax = centerX; slot.ay = centerY; slot.az = centerZ
        slot.rA = headR; slot.rB = handleHalfLen
        slot.intTag = orientation.ordinal
        cam.projectInto(centerX, centerY, centerZ, pA)
        slot.sortDepth = pA.depth + 0.015f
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
        val bodyCenterX = handX + hangDirX * (handleH + bodyR * 0.72f)
        val bodyCenterY = handY + hangDirY * (handleH + bodyR * 0.72f)
        cam.projectInto((handX + bodyCenterX) * 0.5f, (handY + bodyCenterY) * 0.5f, handZ, pA)
        slot.sortDepth = pA.depth + 0.012f
    }

    fun addJointDot(v: MutableVec3, radiusScale: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.JOINT_DOT
        slot.ax = v.x; slot.ay = v.y; slot.az = v.z
        slot.rA = radiusScale
        cam.projectInto(v.x, v.y, v.z, pA)
        slot.sortDepth = pA.depth + 0.025f
    }

    fun addContactDot(x: Float, y: Float, z: Float, alpha: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.CONTACT_DOT
        slot.ax = x; slot.ay = y; slot.az = z
        slot.rA = alpha
        cam.projectInto(x, y, z, pA)
        slot.sortDepth = pA.depth + 0.035f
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
    viewport: WorldRect,
    lateral: LateralProfile,
    pose: MutableEvaluatedPose,
    pool: RenderPool3D
) {
    val cam = pool.camera
    val pA = pool.pA
    val pB = pool.pB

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

    drawFloorShadow3D(pose, lateral, pool)
}

private fun DrawScope.drawFloorShadow3D(
    pose: MutableEvaluatedPose,
    lateral: LateralProfile,
    pool: RenderPool3D
) {
    val cam = pool.camera
    val minX = minOf(pose.heel.x, pose.toe.x, pose.hip.x, pose.shoulder.x)
    val maxX = maxOf(pose.heel.x, pose.toe.x, pose.hip.x, pose.shoulder.x)
    val centerX = (minX + maxX) * 0.5f
    val minY = minOf(pose.heel.y, pose.toe.y, pose.hip.y, pose.nearHand.y).coerceAtLeast(0f)

    // Soften and shrink shadow as athlete lifts off the floor (jumps, pull-ups, hangs).
    val heightFactor = (1f / (1f + minY * 1.25f)).coerceIn(0.32f, 1f)
    val radiusX = ((maxX - minX) * 0.52f + 0.14f).coerceIn(0.22f, 0.72f) * (0.68f + 0.32f * heightFactor)
    val radiusZ = maxOf(lateral.stanceHalfWidth + 0.14f, 0.24f) * (0.72f + 0.28f * heightFactor)

    val path = pool.scratchPath
    val pA = pool.pA

    // Outer ambient shadow halo.
    buildXZEllipsePath(centerX, 0.002f, 0f, radiusX * 1.22f, radiusZ * 1.22f, cam, pA, path)
    drawPath(path = path, color = Color.Black.copy(alpha = 0.22f * heightFactor))

    // Inner core contact shadow.
    buildXZEllipsePath(centerX, 0.003f, 0f, radiusX * 0.78f, radiusZ * 0.78f, cam, pA, path)
    drawPath(path = path, color = Color.Black.copy(alpha = 0.34f * heightFactor))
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
    val yawRad = cam.yawDeg * (PI / 180.0).toFloat()

    when (guide) {
        FormGuide.NONE -> Unit

        FormGuide.SQUAT_DEPTH_LINE -> {
            if (pose.phaseKey != PhaseKey.BOTTOM) return
            val zMag = lateral.stanceHalfWidth + lateral.kneeOutZ
            val absSin = abs(sin(yawRad))
            if (absSin > 0.65f) {
                // Near front/back view: draw continuous horizontal knee-parallel bar across both knees.
                cam.projectInto(pose.knee.x, pose.knee.y, -zMag - 0.10f, pA)
                cam.projectInto(pose.knee.x, pose.knee.y, zMag + 0.10f, pB)
                drawLine(guideColor, Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = guideStroke, pathEffect = dashEffect)
            } else {
                // Side / 3/4 view: draw on whichever leg is facing the camera.
                val sideSign = if (cos(yawRad) >= 0f) 1f else -1f
                val zRef = sideSign * zMag
                cam.projectInto(pose.hip.x - 0.20f, pose.knee.y, zRef, pA)
                cam.projectInto(pose.knee.x + 0.16f, pose.knee.y, zRef, pB)
                drawLine(guideColor, Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = guideStroke, pathEffect = dashEffect)
                if (pose.hip.y < pose.knee.y) {
                    val hipZ = sideSign * lateral.hipHalfWidth
                    cam.projectInto(pose.hip.x, pose.knee.y, hipZ, pA)
                    cam.projectInto(pose.hip.x, pose.hip.y, hipZ, pB)
                    drawLine(WodColors.Volt.copy(alpha = 0.85f), Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = 1.5.dp.toPx())
                }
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
            // Attenuate slightly in dead-on front view so vertical line doesn't visually bisect face.
            val frontFade = (1f - ((abs(sin(yawRad)) - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.6f)
            val midfootX = pose.ankle.x + 0.065f
            cam.projectInto(midfootX, 0.02f, 0f, pA)
            cam.projectInto(midfootX, 1.90f, 0f, pB)
            drawLine(
                color = guideColor.copy(alpha = 0.52f * frontFade),
                start = Offset(pA.x, pA.y),
                end = Offset(pB.x, pB.y),
                strokeWidth = guideStroke,
                pathEffect = dashEffect
            )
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

    // Environment props submitted into the unified painter's-algorithm pool for accurate 3D occlusion.
    submitEnvironmentProps(prop, lateral, cam, pool)

    // Legs & feet (both sides).
    pool.addCapsule(p3.leftHip, p3.leftKnee, 0.064f, 0.043f, cam)
    pool.addCapsule(p3.leftKnee, p3.leftAnkle, 0.044f, 0.028f, cam)
    pool.addFoot(p3.leftHeel, p3.leftToe, 0.028f, 0.020f, cam)

    pool.addCapsule(p3.rightHip, p3.rightKnee, 0.064f, 0.043f, cam)
    pool.addCapsule(p3.rightKnee, p3.rightAnkle, 0.044f, 0.028f, cam)
    pool.addFoot(p3.rightHeel, p3.rightToe, 0.028f, 0.020f, cam)

    // True 3D volumetric torso (2 depth-sorted elliptical frustums: pelvis->waist & waist->chest).
    val hipW = lateral.hipHalfWidth
    val waistW = lateral.hipHalfWidth * 0.92f
    val chestW = lateral.shoulderHalfWidth * 0.96f
    pool.addTorsoSegment(p3.hipCenter, p3.midSpine, 0.086f, hipW, 0.070f, waistW, cam)
    pool.addTorsoSegment(p3.midSpine, p3.shoulderCenter, 0.070f, waistW, 0.098f, chestW, cam)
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

    // Handheld / interactive props in true 3D.
    when {
        prop is EquipmentProp.Rings && p3.hasRing -> {
            pool.addRingStrap(p3.leftRingAnchor, p3.leftRingStrapEnd, isVolt = false, cam)
            pool.addRingLoop(p3.leftRingCenter, prop.ringRadius, isVolt = false, cam)
            pool.addRingStrap(p3.rightRingAnchor, p3.rightRingStrapEnd, isVolt = true, cam)
            pool.addRingLoop(p3.rightRingCenter, prop.ringRadius, isVolt = true, cam)
        }

        prop is EquipmentProp.Barbell && p3.hasBarbell -> {
            val gripZ = lateral.gripHalfWidth
            val sleeveHalf = maxOf(BARBELL_SLEEVE_HALF_Z, gripZ + 0.16f)
            val plateZ = maxOf(BARBELL_PLATE_Z, gripZ + 0.08f)
            // Split shaft into 3 Z-segments so sleeves & center bar interleave accurately with torso/neck/arms.
            pool.addBarShaftSegment(p3.barbellCenter, -sleeveHalf, -gripZ, cam)
            pool.addBarShaftSegment(p3.barbellCenter, -gripZ, gripZ, cam)
            pool.addBarShaftSegment(p3.barbellCenter, gripZ, sleeveHalf, cam)
            pool.addBarPlate(p3.barbellCenter, -plateZ, prop.plateRadius, cam)
            pool.addBarPlate(p3.barbellCenter, plateZ, prop.plateRadius, cam)
        }

        prop is EquipmentProp.Dumbbell -> {
            if (lateral.gripHalfWidth <= 0.10f) {
                pool.addDumbbell(
                    (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                    (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                    0f,
                    prop.headRadius,
                    prop.handleHalfLen,
                    prop.orientation,
                    cam
                )
            } else {
                pool.addDumbbell(
                    p3.leftHand.x, p3.leftHand.y, p3.leftHand.z,
                    prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                )
                pool.addDumbbell(
                    p3.rightHand.x, p3.rightHand.y, p3.rightHand.z,
                    prop.headRadius, prop.handleHalfLen, prop.orientation, cam
                )
            }
        }

        prop is EquipmentProp.Kettlebell -> {
            val hx = (p3.rightHand.x + p3.leftHand.x) * 0.5f
            val hy = (p3.rightHand.y + p3.leftHand.y) * 0.5f
            KinematicsEvaluator.computeKettlebellDirInto(
                p3.shoulderCenter.x, p3.shoulderCenter.y,
                hx, hy,
                pool.scratchKbDir
            )
            pool.addKettlebell(
                hx, hy, 0f,
                pool.scratchKbDir.x, pool.scratchKbDir.y,
                prop.bodyRadius, prop.handleHeight, cam
            )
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
    val path = pool.scratchPath

    pool.forEachSorted { prim ->
        val shade = cam.depthShade(prim.sortDepth)
        val limbColor = lerp(WodColors.FigureFar, WodColors.Ink, shade)

        when (prim.kind) {
            PrimKind.QUAD_3D -> {
                drawQuad3D(prim, cam, pool)
            }

            PrimKind.RIG_STRUT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val strutColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade).copy(alpha = prim.rB)
                drawLine(
                    color = strutColor,
                    start = Offset(pA.x, pA.y),
                    end = Offset(pB.x, pB.y),
                    strokeWidth = prim.rA.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            PrimKind.RIG_MOUNT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                drawCircle(WodColors.InkMuted, radius = 3.dp.toPx(), center = Offset(pA.x, pA.y))
            }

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

            PrimKind.TORSO_SEGMENT -> {
                val torsoColor = lerp(WodColors.FigureFar, WodColors.Ink, (shade * 0.62f + 0.38f).coerceIn(0f, 1f))
                drawTorsoSegment3D(prim, torsoColor, cam, pool)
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
                val barColor = lerp(WodColors.FigureFar, WodColors.StageRig, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))
                drawLine(
                    color = WodColors.Canvas.copy(alpha = 0.72f),
                    start = Offset(pA.x, pA.y),
                    end = Offset(pB.x, pB.y),
                    strokeWidth = 5.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = barColor,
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
                val orient = DumbbellOrientation.entries.getOrElse(prim.intTag) { DumbbellOrientation.INLINE_X }
                drawDumbbell3D(prim.ax, prim.ay, prim.az, prim.rA, prim.rB, orient, shade, cam, pA, pB)
            }

            PrimKind.KETTLEBELL -> {
                drawKettlebell3D(prim.ax, prim.ay, prim.az, prim.bx, prim.by, prim.rA, prim.rB, shade, cam, pool)
            }

            PrimKind.JOINT_DOT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                val r = (0.016f * prim.rA * pA.scale).coerceIn(1.3.dp.toPx(), 2.8.dp.toPx())
                drawCircle(WodColors.FigureJoint.copy(alpha = 0.72f), radius = r, center = Offset(pA.x, pA.y))
            }

            PrimKind.CONTACT_DOT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                drawCircle(WodColors.Canvas.copy(alpha = 0.65f * prim.rA), radius = 4.2.dp.toPx(), center = Offset(pA.x, pA.y))
                drawCircle(WodColors.Volt.copy(alpha = prim.rA), radius = 3.dp.toPx(), center = Offset(pA.x, pA.y))
            }
        }
    }
}

private fun submitEnvironmentProps(
    prop: EquipmentProp,
    lateral: LateralProfile,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    when (prop) {
        is EquipmentProp.PlyoBox -> {
            val x0 = prop.x - prop.width * 0.5f
            val x1 = prop.x + prop.width * 0.5f
            val h = prop.height
            val z0 = -prop.depth * 0.5f
            val z1 = prop.depth * 0.5f
            val cx = prop.x
            val cy = h * 0.5f

            // Back-face cull all 5 faces so orbiting 360° never draws far faces over near faces.
            if (cam.isFaceVisible(cx, cy, z0, 0f, 0f, -1f)) {
                pool.addQuad3D(
                    x0, 0f, z0, x1, 0f, z0, x1, h, z0, x0, h, z0,
                    light = cam.faceLight(0f, 0f, -1f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            if (cam.isFaceVisible(cx, cy, z1, 0f, 0f, 1f)) {
                pool.addQuad3D(
                    x0, 0f, z1, x1, 0f, z1, x1, h, z1, x0, h, z1,
                    light = cam.faceLight(0f, 0f, 1f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            if (cam.isFaceVisible(x0, cy, 0f, -1f, 0f, 0f)) {
                pool.addQuad3D(
                    x0, 0f, z0, x0, 0f, z1, x0, h, z1, x0, h, z0,
                    light = cam.faceLight(-1f, 0f, 0f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            if (cam.isFaceVisible(x1, cy, 0f, 1f, 0f, 0f)) {
                pool.addQuad3D(
                    x1, 0f, z0, x1, 0f, z1, x1, h, z1, x1, h, z0,
                    light = cam.faceLight(1f, 0f, 0f), isTopAccent = false, depthBias = 0f, cam = cam
                )
            }
            if (cam.isFaceVisible(cx, h, 0f, 0f, 1f, 0f)) {
                // Slight negative bias keeps feet standing on top deck cleanly above the deck surface.
                pool.addQuad3D(
                    x0, h, z0, x1, h, z0, x1, h, z1, x0, h, z1,
                    light = cam.faceLight(0f, 1f, 0f), isTopAccent = true, depthBias = -0.025f, cam = cam
                )
            }
        }

        is EquipmentProp.PullupBar -> {
            val barHalfZ = 0.56f
            val gripZ = lateral.gripHalfWidth.coerceAtMost(barHalfZ - 0.06f)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -barHalfZ, prop.anchor.x, prop.rigBeamY, barHalfZ, 3f, 0.65f, cam)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -barHalfZ, prop.anchor.x, prop.anchor.y, -barHalfZ, 2.5f, 0.8f, cam)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, barHalfZ, prop.anchor.x, prop.anchor.y, barHalfZ, 2.5f, 0.8f, cam)
            // Segment horizontal pull-up bar across grip width so head/arms occlude naturally in 3D.
            pool.addRigStrut(prop.anchor.x, prop.anchor.y, -barHalfZ, prop.anchor.x, prop.anchor.y, -gripZ, 4f, 1f, cam)
            pool.addRigStrut(prop.anchor.x, prop.anchor.y, -gripZ, prop.anchor.x, prop.anchor.y, gripZ, 4f, 1f, cam)
            pool.addRigStrut(prop.anchor.x, prop.anchor.y, gripZ, prop.anchor.x, prop.anchor.y, barHalfZ, 4f, 1f, cam)
        }

        is EquipmentProp.Rings -> {
            val halfSpan = maxOf(lateral.gripHalfWidth + 0.22f, 0.46f)
            pool.addRigStrut(prop.anchor.x, prop.rigBeamY, -halfSpan, prop.anchor.x, prop.rigBeamY, halfSpan, 4f, 0.9f, cam)
            pool.addRigMount(prop.anchor.x, prop.anchor.y, -lateral.gripHalfWidth, cam)
            pool.addRigMount(prop.anchor.x, prop.anchor.y, lateral.gripHalfWidth, cam)
        }

        is EquipmentProp.AbMat -> {
            val halfW = prop.width * 0.5f
            val halfZ = 0.16f
            val x0 = prop.x - halfW
            val xMid = prop.x + halfW * 0.12f
            val x1 = prop.x + halfW
            val h = prop.height
            // 3D wedge/cushion deck (back slope, front slope, and back-face-culled side caps).
            val backLen = hypot(xMid - x0, h).coerceAtLeast(1e-3f)
            val bnx = -h / backLen
            val bny = (xMid - x0) / backLen
            if (cam.isFaceVisible((x0 + xMid) * 0.5f, h * 0.5f, 0f, bnx, bny, 0f)) {
                pool.addQuad3D(
                    x0, 0f, -halfZ, xMid, h, -halfZ, xMid, h, halfZ, x0, 0f, halfZ,
                    light = cam.faceLight(bnx, bny, 0f), isTopAccent = false, depthBias = -0.02f, cam = cam
                )
            }
            val fwdLen = hypot(x1 - xMid, h).coerceAtLeast(1e-3f)
            val fnx = h / fwdLen
            val fny = (x1 - xMid) / fwdLen
            if (cam.isFaceVisible((xMid + x1) * 0.5f, h * 0.5f, 0f, fnx, fny, 0f)) {
                pool.addQuad3D(
                    xMid, h, -halfZ, x1, 0f, -halfZ, x1, 0f, halfZ, xMid, h, halfZ,
                    light = cam.faceLight(fnx, fny, 0f), isTopAccent = false, depthBias = -0.02f, cam = cam
                )
            }
            if (cam.isFaceVisible(prop.x, h * 0.4f, halfZ, 0f, 0f, 1f)) {
                pool.addQuad3D(
                    x0, 0f, halfZ, x1, 0f, halfZ, xMid, h, halfZ, xMid, h, halfZ,
                    light = cam.faceLight(0f, 0f, 1f), isTopAccent = false, depthBias = -0.015f, cam = cam
                )
            }
            if (cam.isFaceVisible(prop.x, h * 0.4f, -halfZ, 0f, 0f, -1f)) {
                pool.addQuad3D(
                    x0, 0f, -halfZ, x1, 0f, -halfZ, xMid, h, -halfZ, xMid, h, -halfZ,
                    light = cam.faceLight(0f, 0f, -1f), isTopAccent = false, depthBias = -0.015f, cam = cam
                )
            }
        }

        else -> Unit
    }
}

private fun DrawScope.drawQuad3D(
    prim: Primitive3D,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val pA = pool.pA
    val pB = pool.pB
    val pC = pool.pC
    val pD = pool.pD
    val path = pool.scratchPath

    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
    cam.projectInto(prim.cx, prim.cy, prim.cz, pC)
    cam.projectInto(prim.dx, prim.dy, prim.dz, pD)

    path.reset()
    path.moveTo(pA.x, pA.y)
    path.lineTo(pB.x, pB.y)
    path.lineTo(pC.x, pC.y)
    path.lineTo(pD.x, pD.y)
    path.close()

    val fill = lerp(WodColors.CanvasElevated, WodColors.PanelHover, prim.light).copy(alpha = 0.94f)
    val strokeColor = if (prim.flag) {
        WodColors.Volt.copy(alpha = 0.62f)
    } else {
        WodColors.StageRig.copy(alpha = 0.45f + 0.40f * prim.light)
    }
    drawPath(path = path, color = fill)
    drawPath(path = path, color = strokeColor, style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
}

private fun DrawScope.drawTorsoSegment3D(
    prim: Primitive3D,
    color: Color,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val ax = prim.ax; val ay = prim.ay; val az = prim.az
    val bx = prim.bx; val by = prim.by; val bz = prim.bz
    val depthA = prim.rA; val widthA = prim.rB
    val depthB = prim.rC; val widthB = prim.rD

    // Local anterior-posterior unit vector in XY perpendicular to spine segment (a -> b).
    val sdx = bx - ax
    val sdy = by - ay
    val sLen = hypot(sdx, sdy).coerceAtLeast(1e-3f)
    val fwdX = sdy / sLen
    val fwdY = -sdx / sLen

    val pA = pool.pA
    val pB = pool.pB
    val pU1 = pool.pC
    val pV1 = pool.pD
    val pU2 = pool.pE
    val pV2 = pool.pF

    cam.projectInto(ax, ay, az, pA)
    cam.projectInto(bx, by, bz, pB)
    cam.projectInto(ax + fwdX * depthA, ay + fwdY * depthA, az, pU1)
    cam.projectInto(ax, ay, az + widthA, pV1)
    cam.projectInto(bx + fwdX * depthB, by + fwdY * depthB, bz, pU2)
    cam.projectInto(bx, by, bz + widthB, pV2)

    val su1x = pU1.x - pA.x; val su1y = pU1.y - pA.y
    val sv1x = pV1.x - pA.x; val sv1y = pV1.y - pA.y
    val su2x = pU2.x - pB.x; val su2y = pU2.y - pB.y
    val sv2x = pV2.x - pB.x; val sv2y = pV2.y - pB.y

    val screenDx = pB.x - pA.x
    val screenDy = pB.y - pA.y
    val screenLen = hypot(screenDx, screenDy)
    val hasHull = screenLen > 1.5f

    val pathCapA = pool.scratchPath
    val pathCapB = pool.scratchPathB
    build3DEllipsePath(ax, ay, az, fwdX * depthA, fwdY * depthA, widthA, cam, pU1, pathCapA)
    build3DEllipsePath(bx, by, bz, fwdX * depthB, fwdY * depthB, widthB, cam, pU2, pathCapB)

    val contourColor = WodColors.Canvas.copy(alpha = 0.72f)
    val contourStroke = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)

    if (hasHull) {
        val nx = -screenDy / screenLen
        val ny = screenDx / screenLen
        val extA = hypot(su1x * nx + su1y * ny, sv1x * nx + sv1y * ny)
        val extB = hypot(su2x * nx + su2y * ny, sv2x * nx + sv2y * ny)

        // Contour pass first so outer silhouette stays crisp with zero internal cap seams.
        drawPath(path = pathCapA, color = contourColor, style = contourStroke)
        drawPath(path = pathCapB, color = contourColor, style = contourStroke)

        // Reuse pU1/pU2 already consumed; draw hull contour + fill.
        val hull = pathCapA
        // Fill end caps after hull contour, so draw hull directly via fresh Path steps after caps are saved?
        // Avoid allocating a 3rd Path: draw cap contours, then build hull contour + fill, then rebuild/fill caps.
        hull.reset()
        hull.moveTo(pA.x + nx * extA, pA.y + ny * extA)
        hull.lineTo(pB.x + nx * extB, pB.y + ny * extB)
        hull.lineTo(pB.x - nx * extB, pB.y - ny * extB)
        hull.lineTo(pA.x - nx * extA, pA.y - ny * extA)
        hull.close()
        drawPath(path = hull, color = contourColor, style = contourStroke)
        drawPath(path = hull, color = color)

        build3DEllipsePath(ax, ay, az, fwdX * depthA, fwdY * depthA, widthA, cam, pU1, pathCapA)
        drawPath(path = pathCapA, color = color)
        drawPath(path = pathCapB, color = color)
    } else {
        // Foreshortened head-on view (e.g. Front view pushup/situp): draw full 3D rings with zero collapse.
        drawPath(path = pathCapA, color = contourColor, style = contourStroke)
        drawPath(path = pathCapB, color = contourColor, style = contourStroke)
        drawPath(path = pathCapA, color = color)
        drawPath(path = pathCapB, color = color)
    }
}

private fun build3DEllipsePath(
    cx: Float,
    cy: Float,
    cz: Float,
    ux: Float,
    uy: Float,
    vz: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    path.reset()
    val step = (2.0 * PI / TORSO_RING_SEGMENTS).toFloat()
    for (i in 0 until TORSO_RING_SEGMENTS) {
        val ang = i * step
        val c = cos(ang)
        val s = sin(ang)
        cam.projectInto(cx + ux * c, cy + uy * c, cz + vz * s, scratch)
        if (i == 0) path.moveTo(scratch.x, scratch.y) else path.lineTo(scratch.x, scratch.y)
    }
    path.close()
}

private fun buildXZEllipsePath(
    cx: Float,
    cy: Float,
    cz: Float,
    rx: Float,
    rz: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    path.reset()
    val step = (2.0 * PI / SHADOW_SEGMENTS).toFloat()
    for (i in 0 until SHADOW_SEGMENTS) {
        val ang = i * step
        cam.projectInto(cx + cos(ang) * rx, cy, cz + sin(ang) * rz, scratch)
        if (i == 0) path.moveTo(scratch.x, scratch.y) else path.lineTo(scratch.x, scratch.y)
    }
    path.close()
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
    drawCircle(color = WodColors.Canvas.copy(alpha = 0.78f), radius = radius + 1.5.dp.toPx(), center = headCenter)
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
    drawPath(path = path, color = WodColors.Canvas.copy(alpha = 0.62f))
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
    orientation: DumbbellOrientation,
    shade: Float,
    cam: StageCamera3D,
    pA: ProjectedPoint3D,
    pB: ProjectedPoint3D
) {
    val strokeColor = lerp(WodColors.FigureFar, WodColors.StageRig, shade)
    val fillColor = lerp(WodColors.CanvasElevated, WodColors.PanelHover, shade)

    when (orientation) {
        DumbbellOrientation.INLINE_X -> {
            cam.projectInto(wx - handleHalfLen, wy, wz, pA)
            cam.projectInto(wx + handleHalfLen, wy, wz, pB)
        }
        DumbbellOrientation.LATERAL_Z -> {
            cam.projectInto(wx, wy, wz - handleHalfLen, pA)
            cam.projectInto(wx, wy, wz + handleHalfLen, pB)
        }
        DumbbellOrientation.VERTICAL_GOBLET -> {
            cam.projectInto(wx, wy - handleHalfLen * 1.15f, wz, pA)
            cam.projectInto(wx, wy + handleHalfLen * 1.15f, wz, pB)
        }
    }

    val rA = (headRadius * pA.scale).coerceIn(3.2.dp.toPx(), 10.dp.toPx())
    val rB = (headRadius * pB.scale).coerceIn(3.2.dp.toPx(), 10.dp.toPx())

    // Draw farther head -> handle -> nearer head for clean 3D occlusion.
    val aNearer = pA.depth > pB.depth
    val backPt = if (aNearer) pB else pA
    val backR = if (aNearer) rB else rA
    val frontPt = if (aNearer) pA else pB
    val frontR = if (aNearer) rA else rB

    drawCircle(WodColors.Canvas.copy(alpha = 0.72f), radius = backR + 1.2.dp.toPx(), center = Offset(backPt.x, backPt.y))
    drawCircle(fillColor, radius = backR, center = Offset(backPt.x, backPt.y))
    drawCircle(strokeColor, radius = backR, center = Offset(backPt.x, backPt.y), style = Stroke(width = 1.8.dp.toPx()))
    drawLine(strokeColor, Offset(backPt.x, backPt.y), Offset(frontPt.x, frontPt.y), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(WodColors.Canvas.copy(alpha = 0.72f), radius = frontR + 1.2.dp.toPx(), center = Offset(frontPt.x, frontPt.y))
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
    shade: Float,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val pGripL = pool.pA
    val pGripR = pool.pB
    val pBellL = pool.pC
    val pBellR = pool.pD
    val pBody = pool.pE

    val bodyX = handX + dirX * (handleHeight + bodyRadius * 0.72f)
    val bodyY = handY + dirY * (handleHeight + bodyRadius * 0.72f)
    val hornX = handX + dirX * (handleHeight + bodyRadius * 0.15f)
    val hornY = handY + dirY * (handleHeight + bodyRadius * 0.15f)

    // True 3D kettlebell handle spanning along world Z between both hands.
    val gripHalfZ = 0.062f
    val hornHalfZ = 0.044f
    cam.projectInto(handX, handY, handZ - gripHalfZ, pGripL)
    cam.projectInto(handX, handY, handZ + gripHalfZ, pGripR)
    cam.projectInto(hornX, hornY, handZ - hornHalfZ, pBellL)
    cam.projectInto(hornX, hornY, handZ + hornHalfZ, pBellR)
    cam.projectInto(bodyX, bodyY, handZ, pBody)

    val bellR = (bodyRadius * pBody.scale).coerceIn(5.dp.toPx(), 13.dp.toPx())
    val rigColor = lerp(WodColors.FigureFar, WodColors.StageRig, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))

    // Handle horns + top grip bar in 3D perspective.
    drawLine(rigColor, Offset(pGripL.x, pGripL.y), Offset(pBellL.x, pBellL.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(rigColor, Offset(pGripR.x, pGripR.y), Offset(pBellR.x, pBellR.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(
        color = WodColors.Volt.copy(alpha = 0.85f),
        start = Offset(pGripL.x, pGripL.y),
        end = Offset(pGripR.x, pGripR.y),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Bell body with subtle contour separation.
    drawCircle(color = WodColors.Canvas.copy(alpha = 0.78f), radius = bellR + 1.4.dp.toPx(), center = Offset(pBody.x, pBody.y))
    drawCircle(color = WodColors.PanelHover, radius = bellR, center = Offset(pBody.x, pBody.y))
    drawCircle(
        color = rigColor,
        radius = bellR,
        center = Offset(pBody.x, pBody.y),
        style = Stroke(width = 2.2.dp.toPx())
    )
    drawCircle(color = WodColors.Volt.copy(alpha = 0.75f), radius = 2.2.dp.toPx(), center = Offset(pBody.x, pBody.y))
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
    val contourColor = WodColors.Canvas.copy(alpha = 0.78f)
    val contourPad = 1.4.dp.toPx()
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy)
    if (len < 1e-3f) {
        drawCircle(color = contourColor, radius = startRadius + contourPad, center = start)
        drawCircle(color = color, radius = startRadius, center = start)
        return
    }
    val nx = -dy / len
    val ny = dx / len

    // Dark silhouette contour pass first so overlapping foreground/background limbs separate cleanly.
    path.reset()
    path.moveTo(start.x + nx * (startRadius + contourPad), start.y + ny * (startRadius + contourPad))
    path.lineTo(end.x + nx * (endRadius + contourPad), end.y + ny * (endRadius + contourPad))
    path.lineTo(end.x - nx * (endRadius + contourPad), end.y - ny * (endRadius + contourPad))
    path.lineTo(start.x - nx * (startRadius + contourPad), start.y - ny * (startRadius + contourPad))
    path.close()
    drawPath(path = path, color = contourColor)
    drawCircle(color = contourColor, radius = startRadius + contourPad, center = start)
    drawCircle(color = contourColor, radius = endRadius + contourPad, center = end)

    // Shaded limb fill pass.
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
