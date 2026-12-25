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
import com.wodgen.ultimate.engine.animation.Skeleton
import com.wodgen.ultimate.engine.animation.StageCamera3D
import com.wodgen.ultimate.engine.animation.WorldRect
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val MAX_PRIMITIVES = 256
private const val TORSO_RING_SEGMENTS = 16
private const val SHADOW_SEGMENTS = 18

internal enum class PrimKind {
    QUAD_3D,
    WALL_QUAD,
    VOLT_LINE,
    RIG_STRUT,
    RIG_MOUNT,
    ROPE_SEGMENT,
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
    MED_BALL,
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
    val scratchLight2D = MutableVec2()
    val scratchDir3D = MutableVec3()
    val scratchJoint3D = MutableVec3()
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

    fun addWallQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.WALL_QUAD
        slot.ax = ax; slot.ay = ay; slot.az = az
        slot.bx = bx; slot.by = by; slot.bz = bz
        slot.cx = cx; slot.cy = cy; slot.cz = cz
        slot.dx = dx; slot.dy = dy; slot.dz = dz
        cam.projectInto(
            (ax + bx + cx + dx) * 0.25f,
            (ay + by + cy + dy) * 0.25f,
            (az + bz + cz + dz) * 0.25f,
            pA
        )
        slot.sortDepth = pA.depth - 0.04f
    }

    fun addVoltLine(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        strokeDp: Float,
        alpha: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.VOLT_LINE
        slot.ax = ax; slot.ay = ay; slot.az = az
        slot.bx = bx; slot.by = by; slot.bz = bz
        slot.rA = strokeDp
        slot.rB = alpha
        cam.projectInto((ax + bx) * 0.5f, (ay + by) * 0.5f, (az + bz) * 0.5f, pA)
        slot.sortDepth = pA.depth - 0.03f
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

    fun addRopeSegment(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        strokeDp: Float,
        isAccent: Boolean,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.ROPE_SEGMENT
        slot.ax = ax; slot.ay = ay; slot.az = az
        slot.bx = bx; slot.by = by; slot.bz = bz
        slot.rA = strokeDp
        slot.flag = isAccent
        cam.projectInto((ax + bx) * 0.5f, (ay + by) * 0.5f, (az + bz) * 0.5f, pA)
        slot.sortDepth = pA.depth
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
        segmentIndex: Int,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.TORSO_SEGMENT
        slot.ax = start.x; slot.ay = start.y; slot.az = start.z
        slot.bx = end.x; slot.by = end.y; slot.bz = end.z
        slot.rA = depthA; slot.rB = widthA
        slot.rC = depthB; slot.rD = widthB
        slot.intTag = segmentIndex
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
        slot.sortDepth = pA.depth + 0.004f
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

    fun addMedBall(cx: Float, cy: Float, cz: Float, radius: Float, cam: StageCamera3D) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.MED_BALL
        slot.ax = cx; slot.ay = cy; slot.az = cz
        slot.rA = radius
        cam.projectInto(cx, cy, cz, pA)
        slot.sortDepth = pA.depth + 0.010f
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
    val p3 = pool.pose3D
    val minX = minOf(p3.rightHeel.x, p3.rightToe.x, p3.leftHeel.x, p3.leftToe.x, p3.hipCenter.x, p3.shoulderCenter.x)
    val maxX = maxOf(p3.rightHeel.x, p3.rightToe.x, p3.leftHeel.x, p3.leftToe.x, p3.hipCenter.x, p3.shoulderCenter.x)
    val minZ = minOf(p3.rightHeel.z, p3.leftHeel.z, p3.rightHand.z, p3.leftHand.z, p3.hipCenter.z)
    val maxZ = maxOf(p3.rightHeel.z, p3.leftHeel.z, p3.rightHand.z, p3.leftHand.z, p3.hipCenter.z)
    val centerX = (minX + maxX) * 0.5f
    val centerZ = (minZ + maxZ) * 0.5f
    val minY = p3.minJointY3D(0.05f).coerceAtLeast(0f)

    val heightFactor = (1f / (1f + minY * 1.35f)).coerceIn(0.28f, 1f)
    val radiusX = ((maxX - minX) * 0.52f + 0.14f).coerceIn(0.22f, 0.78f) * (0.68f + 0.32f * heightFactor)
    val radiusZ = maxOf((maxZ - minZ) * 0.55f + 0.12f, lateral.stanceHalfWidth + 0.14f, 0.24f) * (0.72f + 0.28f * heightFactor)

    val path = pool.scratchPath
    val pA = pool.pA

    buildXZEllipsePath(centerX, 0.002f, centerZ, radiusX * 1.24f, radiusZ * 1.24f, cam, pA, path)
    drawPath(path = path, color = Color.Black.copy(alpha = 0.22f * heightFactor))

    buildXZEllipsePath(centerX, 0.003f, centerZ, radiusX * 0.76f, radiusZ * 0.76f, cam, pA, path)
    drawPath(path = path, color = Color.Black.copy(alpha = 0.34f * heightFactor))

    // Tighter contact occlusion puddles directly under grounded feet/hands for unmistakable 3D grounding.
    val contacts = pose.activeContacts
    if (Contact.FEET_FLAT in contacts || Contact.HEELS_PINNED in contacts || Contact.TOES_PINNED in contacts) {
        if (p3.rightAnkle.y < 0.22f) {
            val rx = (p3.rightHeel.x + p3.rightToe.x) * 0.5f
            buildXZEllipsePath(rx, 0.004f, p3.rightAnkle.z, 0.15f, 0.075f, cam, pA, path)
            drawPath(path = path, color = Color.Black.copy(alpha = 0.30f))
        }
        if (p3.leftAnkle.y < 0.22f) {
            val lx = (p3.leftHeel.x + p3.leftToe.x) * 0.5f
            buildXZEllipsePath(lx, 0.004f, p3.leftAnkle.z, 0.15f, 0.075f, cam, pA, path)
            drawPath(path = path, color = Color.Black.copy(alpha = 0.26f))
        }
    }
    if (Contact.HANDS_PINNED in contacts) {
        if (p3.rightHand.y < 0.14f) {
            buildXZEllipsePath(p3.rightHand.x, 0.004f, p3.rightHand.z, 0.09f, 0.07f, cam, pA, path)
            drawPath(path = path, color = Color.Black.copy(alpha = 0.28f))
        }
        if (p3.leftHand.y < 0.14f) {
            buildXZEllipsePath(p3.leftHand.x, 0.004f, p3.leftHand.z, 0.09f, 0.07f, cam, pA, path)
            drawPath(path = path, color = Color.Black.copy(alpha = 0.24f))
        }
    }
}

internal fun DrawScope.drawMotionPathArc3D(
    motionPath: MotionPathData,
    target: MotionPathTarget,
    prop: EquipmentProp,
    pool: RenderPool3D
) {
    val pts3D = motionPath.points3D
    val pts2D = motionPath.points
    val count = if (pts3D.isNotEmpty()) pts3D.size else pts2D.size
    if (count == 0) return

    val cam = pool.camera
    val pA = pool.pA
    val pB = pool.pB
    val dotRadius = 1.6.dp.toPx()
    val dotColor = WodColors.Volt.copy(alpha = 0.24f)

    for (i in 0 until count) {
        if (pts3D.isNotEmpty()) {
            val pt = pts3D[i]
            cam.projectInto(pt.x, pt.y, pt.z, pA)
        } else {
            val pt = pts2D[i]
            cam.projectInto(pt.x, pt.y, 0f, pA)
        }
        drawCircle(color = dotColor, radius = dotRadius, center = Offset(pA.x, pA.y))
    }

    val peakIdx = motionPath.peakIndex
    val dir = motionPath.approachDir
    if (peakIdx in 0 until count && hypot(dir.x, dir.y) > 0.5f) {
        val peakX: Float
        val peakY: Float
        val peakZ: Float
        if (pts3D.isNotEmpty()) {
            val pt = pts3D[peakIdx]
            peakX = pt.x; peakY = pt.y; peakZ = pt.z
        } else {
            val pt = pts2D[peakIdx]
            peakX = pt.x; peakY = pt.y; peakZ = 0f
        }
        cam.projectInto(peakX, peakY, peakZ, pA)
        cam.projectInto(peakX - dir.x * 0.08f, peakY - dir.y * 0.08f, peakZ, pB)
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
            val chevronColor = WodColors.Volt.copy(alpha = 0.68f)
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

    if (KinematicsEvaluator.readDriverJoint3DInto(target, pool.pose3D, prop, pool.scratchJoint3D)) {
        val j = pool.scratchJoint3D
        cam.projectInto(j.x, j.y, j.z, pA)
        val activePt = Offset(pA.x, pA.y)
        drawCircle(color = WodColors.Volt.copy(alpha = 0.28f), radius = 5.8.dp.toPx(), center = activePt)
        drawCircle(color = WodColors.Volt, radius = 2.7.dp.toPx(), center = activePt)
    }
}

internal fun DrawScope.drawFormGuide3D(
    guide: FormGuide,
    prop: EquipmentProp,
    pose: MutableEvaluatedPose,
    viewport: WorldRect,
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
                cam.projectInto(pose.knee.x, pose.knee.y, -zMag - 0.10f, pA)
                cam.projectInto(pose.knee.x, pose.knee.y, zMag + 0.10f, pB)
                drawLine(guideColor, Offset(pA.x, pA.y), Offset(pB.x, pB.y), strokeWidth = guideStroke, pathEffect = dashEffect)
            } else {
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
            val frontFade = (1f - ((abs(sin(yawRad)) - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.6f)
            val midfootX = (pose.heel.x + pose.toe.x) * 0.5f
            val topY = maxOf(1.90f, viewport.maxY - 0.16f)
            cam.projectInto(midfootX, 0.02f, 0f, pA)
            cam.projectInto(midfootX, topY, 0f, pB)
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
    skeleton: Skeleton,
    lateral: LateralProfile,
    pool: RenderPool3D
) {
    val cam = pool.camera
    val p3 = pool.pose3D
    cam.keyLightScreenInto(pool.scratchLight2D)

    pool.clear()

    submitEnvironmentProps(prop, p3, lateral, cam, pool)

    // Legs & feet using shared Skeleton dimensions for 1:1 parity with AnimationAudit.
    pool.addCapsule(p3.leftHip, p3.leftKnee, skeleton.thighTopRadius, skeleton.kneeRadius, cam)
    pool.addCapsule(p3.leftKnee, p3.leftAnkle, skeleton.kneeRadius, skeleton.ankleRadius, cam)
    pool.addFoot(p3.leftHeel, p3.leftToe, skeleton.ankleRadius, 0.020f, cam)

    pool.addCapsule(p3.rightHip, p3.rightKnee, skeleton.thighTopRadius, skeleton.kneeRadius, cam)
    pool.addCapsule(p3.rightKnee, p3.rightAnkle, skeleton.kneeRadius, skeleton.ankleRadius, cam)
    pool.addFoot(p3.rightHeel, p3.rightToe, skeleton.ankleRadius, 0.020f, cam)

    val hipW = lateral.hipHalfWidth
    val waistW = lateral.hipHalfWidth * 0.92f
    val chestW = lateral.shoulderHalfWidth * 0.96f
    pool.addTorsoSegment(p3.hipCenter, p3.midSpine, skeleton.hipDepth, hipW, skeleton.waistDepth, waistW, 0, cam)
    pool.addTorsoSegment(p3.midSpine, p3.shoulderCenter, skeleton.waistDepth, waistW, skeleton.chestDepth, chestW, 1, cam)
    pool.addCapsule(p3.shoulderCenter, p3.neckTop, skeleton.neckRadius, skeleton.neckRadius * 0.88f, cam)
    pool.addHead(p3.neckTop, p3.head, skeleton.headRadius, cam)

    // Arms (both sides).
    pool.addCapsule(p3.leftShoulder, p3.leftElbow, 0.041f, 0.029f, cam)
    pool.addCapsule(p3.leftElbow, p3.leftHand, 0.029f, 0.021f, cam)
    pool.addCapsule(p3.rightShoulder, p3.rightElbow, 0.041f, 0.029f, cam)
    pool.addCapsule(p3.rightElbow, p3.rightHand, 0.029f, 0.021f, cam)

    pool.addJointDot(p3.rightHip, 1.0f, cam)
    pool.addJointDot(p3.leftHip, 0.9f, cam)
    pool.addJointDot(p3.rightKnee, 1.0f, cam)
    pool.addJointDot(p3.leftKnee, 0.9f, cam)
    pool.addJointDot(p3.rightShoulder, 1.0f, cam)
    pool.addJointDot(p3.leftShoulder, 0.9f, cam)
    pool.addJointDot(p3.rightElbow, 0.85f, cam)
    pool.addJointDot(p3.leftElbow, 0.85f, cam)

    submitHandheldProps(prop, p3, lateral, cam, pool)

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
            PrimKind.QUAD_3D -> drawQuad3D(prim, cam, pool)
            PrimKind.WALL_QUAD -> drawWallQuad3D(prim, cam, pool)
            PrimKind.VOLT_LINE -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                drawLine(
                    color = WodColors.Volt.copy(alpha = prim.rB),
                    start = Offset(pA.x, pA.y),
                    end = Offset(pB.x, pB.y),
                    strokeWidth = prim.rA.dp.toPx(),
                    cap = StrokeCap.Round
                )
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
            PrimKind.ROPE_SEGMENT -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val ropeColor = if (prim.flag) {
                    lerp(WodColors.FigureFar, WodColors.Volt, (shade * 0.7f + 0.3f).coerceIn(0f, 1f))
                } else {
                    lerp(WodColors.FigureFar, WodColors.StageRig, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))
                }
                drawLine(
                    color = ropeColor,
                    start = Offset(pA.x, pA.y),
                    end = Offset(pB.x, pB.y),
                    strokeWidth = prim.rA.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            PrimKind.CAPSULE -> {
                cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val rStart = (prim.rA * pA.scale).coerceIn(1.6.dp.toPx(), 10.dp.toPx())
                val rEnd = (prim.rB * pB.scale).coerceIn(1.4.dp.toPx(), 9.dp.toPx())
                drawTaperedLimb(Offset(pA.x, pA.y), Offset(pB.x, pB.y), rStart, rEnd, limbColor, shade, pool.scratchLight2D, path)
            }
            PrimKind.FOOT -> {
                cam.projectInto(prim.ax, prim.ay + prim.rA, prim.az, pA)
                cam.projectInto(prim.bx, prim.by + prim.rB, prim.bz, pB)
                val rStart = (prim.rA * pA.scale).coerceIn(1.5.dp.toPx(), 5.dp.toPx())
                val rEnd = (prim.rB * pB.scale).coerceIn(1.3.dp.toPx(), 4.dp.toPx())
                drawTaperedLimb(Offset(pA.x, pA.y), Offset(pB.x, pB.y), rStart, rEnd, limbColor, shade, pool.scratchLight2D, path)
            }
            PrimKind.TORSO_SEGMENT -> {
                val torsoColor = lerp(WodColors.FigureFar, WodColors.Ink, (shade * 0.62f + 0.38f).coerceIn(0f, 1f))
                drawTorsoSegment3D(prim, torsoColor, shade, cam, pool)
            }
            PrimKind.HEAD -> {
                cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                val headR = (prim.rA * pB.scale).coerceIn(5.dp.toPx(), 16.dp.toPx())
                drawHead3D(
                    headCenter = Offset(pB.x, pB.y),
                    radius = headR,
                    fillColor = lerp(WodColors.FigureFar, WodColors.Ink, (shade * 0.55f + 0.45f).coerceIn(0f, 1f)),
                    shade = shade,
                    cam = cam,
                    pool = pool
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
            PrimKind.BAR_PLATE -> drawBarbellPlate3D(prim.ax, prim.ay, prim.az, prim.rA, shade, cam, pA, path)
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
            PrimKind.MED_BALL -> drawMedBall3D(prim.ax, prim.ay, prim.az, prim.rA, shade, cam, pA)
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

private fun DrawScope.drawTorsoSegment3D(
    prim: Primitive3D,
    color: Color,
    shade: Float,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    val ax = prim.ax; val ay = prim.ay; val az = prim.az
    val bx = prim.bx; val by = prim.by; val bz = prim.bz
    val depthA = prim.rA; val widthA = prim.rB
    val depthB = prim.rC; val widthB = prim.rD

    // Use exact 3D rotated orientation frames so torso stays locked to shoulders/hips under roll, twist, and side bend.
    val p3 = pool.pose3D
    val fwdA = if (prim.intTag == 0) p3.hipForward else p3.midSpineForward
    val rightA = if (prim.intTag == 0) p3.hipRight else p3.midSpineRight
    val fwdB = if (prim.intTag == 0) p3.midSpineForward else p3.shoulderForward
    val rightB = if (prim.intTag == 0) p3.midSpineRight else p3.shoulderRight

    val pA = pool.pA; val pB = pool.pB
    val pU1 = pool.pC; val pV1 = pool.pD
    val pU2 = pool.pE; val pV2 = pool.pF

    cam.projectInto(ax, ay, az, pA)
    cam.projectInto(bx, by, bz, pB)
    cam.projectInto(ax + fwdA.x * depthA, ay + fwdA.y * depthA, az + fwdA.z * depthA, pU1)
    cam.projectInto(ax + rightA.x * widthA, ay + rightA.y * widthA, az + rightA.z * widthA, pV1)
    cam.projectInto(bx + fwdB.x * depthB, by + fwdB.y * depthB, bz + fwdB.z * depthB, pU2)
    cam.projectInto(bx + rightB.x * widthB, by + rightB.y * widthB, bz + rightB.z * widthB, pV2)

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
    buildOriented3DEllipsePath(ax, ay, az, fwdA, depthA, rightA, widthA, cam, pU1, pathCapA)
    buildOriented3DEllipsePath(bx, by, bz, fwdB, depthB, rightB, widthB, cam, pU2, pathCapB)

    // Directional studio key lighting modulated by the rotated anterior chest/pelvis normal.
    val lightMod = cam.faceLight(
        (fwdA.x + fwdB.x) * 0.5f,
        (fwdA.y + fwdB.y) * 0.5f,
        (fwdA.z + fwdB.z) * 0.5f
    )
    val shadedFill = lerp(WodColors.FigureFar, color, (0.64f + 0.36f * lightMod).coerceIn(0f, 1f))
    val contourColor = WodColors.Canvas.copy(alpha = 0.76f)
    val contourStroke = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)

    if (hasHull) {
        val nx = -screenDy / screenLen
        val ny = screenDx / screenLen
        val extA = hypot(su1x * nx + su1y * ny, sv1x * nx + sv1y * ny)
        val extB = hypot(su2x * nx + su2y * ny, sv2x * nx + sv2y * ny)

        drawPath(path = pathCapA, color = contourColor, style = contourStroke)
        drawPath(path = pathCapB, color = contourColor, style = contourStroke)

        val hull = pathCapA
        hull.reset()
        hull.moveTo(pA.x + nx * extA, pA.y + ny * extA)
        hull.lineTo(pB.x + nx * extB, pB.y + ny * extB)
        hull.lineTo(pB.x - nx * extB, pB.y - ny * extB)
        hull.lineTo(pA.x - nx * extA, pA.y - ny * extA)
        hull.close()
        drawPath(path = hull, color = contourColor, style = contourStroke)
        drawPath(path = hull, color = shadedFill)

        buildOriented3DEllipsePath(ax, ay, az, fwdA, depthA, rightA, widthA, cam, pU1, pathCapA)
        drawPath(path = pathCapA, color = shadedFill)
        drawPath(path = pathCapB, color = shadedFill)

        // Subtle sculpted key-light rim highlight along the studio-lit edge of the torso frustum.
        val lightDot = nx * pool.scratchLight2D.x + ny * pool.scratchLight2D.y
        val sideSign = if (lightDot >= 0f) 1f else -1f
        val rimAlpha = (0.14f + 0.16f * abs(lightDot)) * (0.45f + 0.55f * shade)
        drawLine(
            color = Color.White.copy(alpha = rimAlpha.coerceIn(0f, 0.30f)),
            start = Offset(pA.x + nx * sideSign * extA * 0.72f, pA.y + ny * sideSign * extA * 0.72f),
            end = Offset(pB.x + nx * sideSign * extB * 0.72f, pB.y + ny * sideSign * extB * 0.72f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    } else {
        drawPath(path = pathCapA, color = contourColor, style = contourStroke)
        drawPath(path = pathCapB, color = contourColor, style = contourStroke)
        drawPath(path = pathCapA, color = shadedFill)
        drawPath(path = pathCapB, color = shadedFill)
    }
}

private fun buildOriented3DEllipsePath(
    cx: Float,
    cy: Float,
    cz: Float,
    fwd: MutableVec3,
    depth: Float,
    right: MutableVec3,
    width: Float,
    cam: StageCamera3D,
    scratch: ProjectedPoint3D,
    path: Path
) {
    path.reset()
    val step = (2.0 * PI / TORSO_RING_SEGMENTS).toFloat()
    val ux = fwd.x * depth; val uy = fwd.y * depth; val uz = fwd.z * depth
    val vx = right.x * width; val vy = right.y * width; val vz = right.z * width
    for (i in 0 until TORSO_RING_SEGMENTS) {
        val ang = i * step
        val c = cos(ang)
        val s = sin(ang)
        cam.projectInto(cx + ux * c + vx * s, cy + uy * c + vy * s, cz + uz * c + vz * s, scratch)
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
    headCenter: Offset,
    radius: Float,
    fillColor: Color,
    shade: Float,
    cam: StageCamera3D,
    pool: RenderPool3D
) {
    drawCircle(color = WodColors.Canvas.copy(alpha = 0.80f), radius = radius + 1.6.dp.toPx(), center = headCenter)
    drawCircle(color = fillColor, radius = radius, center = headCenter)

    // Subtle studio crown highlight toward the key light for spherical 3D volume.
    val lx = pool.scratchLight2D.x
    val ly = pool.scratchLight2D.y
    drawCircle(
        color = Color.White.copy(alpha = (0.14f + 0.10f * shade).coerceIn(0f, 0.24f)),
        radius = radius * 0.42f,
        center = Offset(headCenter.x + lx * radius * 0.30f, headCenter.y + ly * radius * 0.30f)
    )

    val p3 = pool.pose3D
    val scratchDir = pool.scratchDir3D
    cam.rotateDirectionInto(p3.headForward.x, p3.headForward.y, p3.headForward.z, scratchDir)
    val camFwdX = scratchDir.x
    val camFwdY = -scratchDir.y
    val camFwdZ = scratchDir.z

    if (camFwdZ < -0.22f) return

    cam.rotateDirectionInto(p3.headUp.x, p3.headUp.y, p3.headUp.z, scratchDir)
    val camUpX = scratchDir.x
    val camUpY = -scratchDir.y

    cam.rotateDirectionInto(p3.headRight.x, p3.headRight.y, p3.headRight.z, scratchDir)
    val camRightX = scratchDir.x
    val camRightY = -scratchDir.y

    val visorCenterX = headCenter.x + camFwdX * radius * 0.66f + camUpX * radius * 0.12f
    val visorCenterY = headCenter.y + camFwdY * radius * 0.66f + camUpY * radius * 0.12f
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
    shade: Float,
    light2D: MutableVec2,
    path: Path
) {
    val contourColor = WodColors.Canvas.copy(alpha = 0.80f)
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

    path.reset()
    path.moveTo(start.x + nx * (startRadius + contourPad), start.y + ny * (startRadius + contourPad))
    path.lineTo(end.x + nx * (endRadius + contourPad), end.y + ny * (endRadius + contourPad))
    path.lineTo(end.x - nx * (endRadius + contourPad), end.y - ny * (endRadius + contourPad))
    path.lineTo(start.x - nx * (startRadius + contourPad), start.y - ny * (startRadius + contourPad))
    path.close()
    drawPath(path = path, color = contourColor)
    drawCircle(color = contourColor, radius = startRadius + contourPad, center = start)
    drawCircle(color = contourColor, radius = endRadius + contourPad, center = end)

    path.reset()
    path.moveTo(start.x + nx * startRadius, start.y + ny * startRadius)
    path.lineTo(end.x + nx * endRadius, end.y + ny * endRadius)
    path.lineTo(end.x - nx * endRadius, end.y - ny * endRadius)
    path.lineTo(start.x - nx * startRadius, start.y - ny * startRadius)
    path.close()
    drawPath(path = path, color = color)
    drawCircle(color = color, radius = startRadius, center = start)
    drawCircle(color = color, radius = endRadius, center = end)

    // Cylindrical specular highlight along the studio-lit side of the limb for crisp 3D volume.
    if (len > 6.dp.toPx()) {
        val dot = nx * light2D.x + ny * light2D.y
        val sign = if (dot >= 0f) 1f else -1f
        val rimAlpha = (0.10f + 0.16f * abs(dot)) * (0.40f + 0.60f * shade)
        drawLine(
            color = Color.White.copy(alpha = rimAlpha.coerceIn(0f, 0.26f)),
            start = Offset(start.x + nx * sign * startRadius * 0.48f, start.y + ny * sign * startRadius * 0.48f),
            end = Offset(end.x + nx * sign * endRadius * 0.48f, end.y + ny * sign * endRadius * 0.48f),
            strokeWidth = (minOf(startRadius, endRadius) * 0.36f).coerceIn(1.dp.toPx(), 2.2.dp.toPx()),
            cap = StrokeCap.Round
        )
    }
}
