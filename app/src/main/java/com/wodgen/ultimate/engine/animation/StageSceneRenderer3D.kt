package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

const val MAX_PRIMITIVES = 256
private const val TORSO_RING_SEGMENTS = 16
private const val SHADOW_SEGMENTS = 18
private const val HAND_MODE_OPEN = 0
private const val HAND_MODE_GRIP = 1
private const val HAND_MODE_PLANTED = 2

enum class PrimKind {
    QUAD_3D,
    WALL_QUAD,
    VOLT_LINE,
    RIG_STRUT,
    RIG_MOUNT,
    ROPE_SEGMENT,
    CAPSULE,
    FOOT,
    HAND,
    TORSO_SEGMENT,
    HEAD,
    BAR_SHAFT,
    BAR_PLATE,
    FLYWHEEL,
    RING_STRAP,
    RING_LOOP,
    DUMBBELL,
    KETTLEBELL,
    MED_BALL,
    CONTACT_RING,
    CONTACT_DOT
}

/**
 * Reusable 3D draw command pooled in [RenderPool3D] for zero-allocation painter's-algorithm sorting.
 */
class Primitive3D {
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
 * Preallocated pure-Kotlin 3D rendering workspace reused across 60–120 Hz Canvas frames.
 */
class RenderPool3D {
    val camera = StageCamera3D()
    val pose3D = MutablePose3D()
    val polyX = FloatArray(32)
    val polyY = FloatArray(32)
    val polyBX = FloatArray(32)
    val polyBY = FloatArray(32)
    val hullX = FloatArray(4)
    val hullY = FloatArray(4)
    val footFwd = FloatArray(7)
    val footUp = FloatArray(7)
    val footW = FloatArray(7)
    val footEdgeVis = BooleanArray(7)
    val scratchJoint2D = MutableVec2()
    val scratchKbDir = MutableVec2()
    val scratchLight2D = MutableVec2()
    val scratchDir3D = MutableVec3()
    val scratchAxis3D = MutableVec3()
    val scratchSpan3D = MutableVec3()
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
    var overflowed: Boolean = false
        private set

    fun clear() {
        count = 0
        overflowed = false
    }

    private fun nextSlot(): Primitive3D? {
        if (count >= MAX_PRIMITIVES) {
            overflowed = true
            return null
        }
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

    fun addCapsule(
        a: MutableVec3,
        b: MutableVec3,
        rA: Float,
        rB: Float,
        cam: StageCamera3D,
        dotStart: Float = 0f,
        dotEnd: Float = 0f
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.CAPSULE
        slot.ax = a.x; slot.ay = a.y; slot.az = a.z
        slot.bx = b.x; slot.by = b.y; slot.bz = b.z
        slot.rA = rA; slot.rB = rB
        slot.rC = dotStart; slot.rD = dotEnd
        cam.projectInto((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f, (a.z + b.z) * 0.5f, pA)
        slot.sortDepth = pA.depth
    }

    fun addFoot(
        ankle: MutableVec3,
        heel: MutableVec3,
        toe: MutableVec3,
        ankleR: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.FOOT
        slot.ax = ankle.x; slot.ay = ankle.y; slot.az = ankle.z
        slot.bx = heel.x; slot.by = heel.y; slot.bz = heel.z
        slot.cx = toe.x; slot.cy = toe.y; slot.cz = toe.z
        slot.rA = ankleR
        cam.projectInto(
            (ankle.x + heel.x + toe.x) / 3f,
            (ankle.y + heel.y + toe.y) / 3f,
            (ankle.z + heel.z + toe.z) / 3f,
            pA
        )
        slot.sortDepth = pA.depth
    }

    fun addHand(
        elbow: MutableVec3,
        hand: MutableVec3,
        palmDirX: Float,
        palmDirY: Float,
        palmDirZ: Float,
        wristR: Float,
        mode: Int,
        isRight: Boolean,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.HAND
        slot.ax = elbow.x; slot.ay = elbow.y; slot.az = elbow.z
        slot.bx = hand.x; slot.by = hand.y; slot.bz = hand.z
        slot.cx = palmDirX; slot.cy = palmDirY; slot.cz = palmDirZ
        slot.rA = wristR
        slot.intTag = mode
        slot.flag = isRight
        cam.projectInto(hand.x, hand.y, hand.z, pA)
        slot.sortDepth = pA.depth + if (mode == HAND_MODE_GRIP) 0.004f else 0.002f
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

    fun addBarShaftSegment(
        bar: MutableVec3,
        z0: Float,
        z1: Float,
        cam: StageCamera3D,
        isSleeve: Boolean = false
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.BAR_SHAFT
        slot.ax = bar.x; slot.ay = bar.y; slot.az = z0
        slot.bx = bar.x; slot.by = bar.y; slot.bz = z1
        slot.flag = isSleeve
        cam.projectInto(bar.x, bar.y, (z0 + z1) * 0.5f, pA)
        slot.sortDepth = pA.depth
    }

    fun addBarPlate(
        bar: MutableVec3,
        zPos: Float,
        radius: Float,
        cam: StageCamera3D,
        halfThickness: Float = 0.023f
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.BAR_PLATE
        slot.ax = bar.x; slot.ay = bar.y; slot.az = zPos
        slot.rA = radius
        slot.rB = halfThickness
        cam.projectInto(bar.x, bar.y, zPos, pA)
        slot.sortDepth = pA.depth
    }

    fun addFlywheel(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        halfThickness: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.FLYWHEEL
        slot.ax = cx; slot.ay = cy; slot.az = cz
        slot.rA = radius
        slot.rB = halfThickness
        cam.projectInto(cx, cy, cz, pA)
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
        axisX: Float,
        axisY: Float,
        axisZ: Float,
        headR: Float,
        handleHalfLen: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.DUMBBELL
        slot.ax = centerX; slot.ay = centerY; slot.az = centerZ
        slot.bx = axisX; slot.by = axisY; slot.bz = axisZ
        slot.rA = headR; slot.rB = handleHalfLen
        cam.projectInto(centerX, centerY, centerZ, pA)
        slot.sortDepth = pA.depth + 0.015f
    }

    fun addKettlebell(
        handX: Float,
        handY: Float,
        handZ: Float,
        dirX: Float,
        dirY: Float,
        dirZ: Float,
        spanX: Float,
        spanY: Float,
        spanZ: Float,
        bodyR: Float,
        handleH: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.KETTLEBELL
        slot.ax = handX; slot.ay = handY; slot.az = handZ
        slot.bx = dirX; slot.by = dirY; slot.bz = dirZ
        slot.cx = spanX; slot.cy = spanY; slot.cz = spanZ
        slot.rA = bodyR; slot.rB = handleH
        val bodyCenterX = handX + dirX * (handleH + bodyR * 0.68f)
        val bodyCenterY = handY + dirY * (handleH + bodyR * 0.68f)
        val bodyCenterZ = handZ + dirZ * (handleH + bodyR * 0.68f)
        cam.projectInto(
            (handX + bodyCenterX) * 0.5f,
            (handY + bodyCenterY) * 0.5f,
            (handZ + bodyCenterZ) * 0.5f,
            pA
        )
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

    fun addContactRing(
        x: Float,
        y: Float,
        z: Float,
        dirX: Float,
        dirZ: Float,
        radiusFwd: Float,
        radiusSide: Float,
        alpha: Float,
        cam: StageCamera3D
    ) {
        val slot = nextSlot() ?: return
        slot.kind = PrimKind.CONTACT_RING
        slot.ax = x; slot.ay = y; slot.az = z
        slot.bx = dirX; slot.bz = dirZ
        slot.rA = radiusFwd; slot.rB = radiusSide; slot.rC = alpha
        cam.projectInto(x, y, z, pA)
        // Sorts cleanly above PlyoBox/Bench top (-0.025f/-0.022f) and beneath sculpted feet/hands (0f/+0.002f).
        slot.sortDepth = pA.depth - 0.014f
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

/**
 * Pure-Kotlin 3D scene renderer shared by Android Compose Canvas and JVM inspection tools.
 */
object StageSceneRenderer3D {

    /**
     * Evaluates [spec] at cycle fraction [t] and renders the full 3D stage (floor grid, shadows,
     * motion path, depth-sorted athlete + props, and active form guide) onto [canvas].
     */
    fun renderFrame(
        canvas: StageCanvas,
        spec: ExerciseAnimationSpec,
        t: Float,
        yawDeg: Float,
        pitchDeg: Float,
        poseBuffer: MutableEvaluatedPose,
        pool: RenderPool3D,
        motionPath: MotionPathData,
        accentArgb: Int = StagePalette.VOLT
    ) {
        KinematicsEvaluator.evaluateInto(spec, t, poseBuffer)
        pool.pose3D.liftFrom(poseBuffer, spec.lateral, spec.skeleton)
        pool.camera.configure(
            viewport = spec.viewport,
            canvasWidth = canvas.width,
            canvasHeight = canvas.height,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg
        )

        drawStageEnvironment3D(canvas, spec.viewport, spec.lateral, poseBuffer, pool, spec.prop)
        drawMotionPathArc3D(canvas, motionPath, spec.motionPathTarget, spec.prop, t, poseBuffer, pool, accentArgb)
        drawPoseAndProps3D(canvas, spec.prop, poseBuffer, spec.skeleton, spec.lateral, pool, accentArgb)
        drawFormGuide3D(canvas, spec.formGuide, spec.prop, poseBuffer, spec.viewport, spec.lateral, pool, accentArgb)
    }

    /**
     * Lightweight, zero-allocation 3D thumbnail renderer for compact exercise cards and preview rows.
     * Omits grid lines, motion-path arcs, and form-guide overlays so the 3D figure and equipment read
     * crisply at 48–72dp stage sizes.
     */
    fun renderThumbnailFrame(
        canvas: StageCanvas,
        spec: ExerciseAnimationSpec,
        t: Float,
        yawDeg: Float,
        pitchDeg: Float,
        poseBuffer: MutableEvaluatedPose,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        KinematicsEvaluator.evaluateInto(spec, t, poseBuffer)
        pool.pose3D.liftFrom(poseBuffer, spec.lateral, spec.skeleton)
        pool.camera.configure(
            viewport = spec.viewport,
            canvasWidth = canvas.width,
            canvasHeight = canvas.height,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg
        )

        val cam = pool.camera
        val pA = pool.pA
        val pB = pool.pB
        cam.projectInto(spec.viewport.minX - 0.12f, 0f, 0f, pA)
        cam.projectInto(spec.viewport.maxX + 0.12f, 0f, 0f, pB)
        canvas.drawLine(
            pA.x, pA.y, pB.x, pB.y,
            argb = StagePalette.withAlpha(StagePalette.STAGE_FLOOR, 0.72f),
            strokePx = canvas.dpToPx(1.2f)
        )
        drawFloorShadow3D(canvas, poseBuffer, spec.lateral, pool, spec.prop)
        drawPoseAndProps3D(canvas, spec.prop, poseBuffer, spec.skeleton, spec.lateral, pool, accentArgb)
    }

    fun drawStageEnvironment3D(
        canvas: StageCanvas,
        viewport: WorldRect,
        lateral: LateralProfile,
        pose: MutableEvaluatedPose,
        pool: RenderPool3D,
        prop: EquipmentProp = EquipmentProp.None
    ) {
        val cam = pool.camera
        val pA = pool.pA
        val pB = pool.pB

        val gridMinX = viewport.minX - 0.15f
        val gridMaxX = viewport.maxX + 0.15f
        val gridHalfZ = 0.68f
        val gridColor = StagePalette.withAlpha(StagePalette.LINE_STRONG, 0.22f)
        val gridStroke = canvas.dpToPx(1f)

        val stepZ = 0.34f
        var gz = -gridHalfZ
        while (gz <= gridHalfZ + 0.01f) {
            cam.projectInto(gridMinX, 0f, gz, pA)
            cam.projectInto(gridMaxX, 0f, gz, pB)
            val isCenter = abs(gz) < 0.05f
            canvas.drawLine(
                pA.x, pA.y, pB.x, pB.y,
                argb = if (isCenter) StagePalette.STAGE_FLOOR else gridColor,
                strokePx = if (isCenter) canvas.dpToPx(1.5f) else gridStroke
            )
            gz += stepZ
        }

        val stepX = 0.5f
        var gx = ceil(gridMinX / stepX) * stepX
        while (gx <= gridMaxX) {
            cam.projectInto(gx, 0f, -gridHalfZ, pA)
            cam.projectInto(gx, 0f, gridHalfZ, pB)
            canvas.drawLine(pA.x, pA.y, pB.x, pB.y, argb = gridColor, strokePx = gridStroke)
            gx += stepX
        }

        drawFloorShadow3D(canvas, pose, lateral, pool, prop)
    }

    private fun drawFloorShadow3D(
        canvas: StageCanvas,
        pose: MutableEvaluatedPose,
        lateral: LateralProfile,
        pool: RenderPool3D,
        prop: EquipmentProp = EquipmentProp.None
    ) {
        val cam = pool.camera
        val p3 = pool.pose3D
        val pA = pool.pA
        val xs = pool.polyX
        val ys = pool.polyY

        // Subtle equipment ground shadow anchors static props (PlyoBox, Bench, DipBars, MachineRig) to the stage floor.
        resolveBench(prop)?.let { b ->
            buildXZEllipsePoly(b.x, 0.001f, 0f, b.length * 0.56f, b.width * 0.68f, cam, pA, xs, ys)
            canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.24f))
        }
        when (prop) {
            is EquipmentProp.PlyoBox -> {
                buildXZEllipsePoly(prop.x, 0.001f, 0f, prop.width * 0.62f, prop.depth * 0.62f, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.28f))
            }
            is EquipmentProp.DipBars -> {
                buildXZEllipsePoly(prop.x, 0.001f, 0f, 0.44f, prop.halfWidth + 0.08f, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.22f))
            }
            is EquipmentProp.MachineRig -> {
                val (cx, rx, rz) = when (prop.type) {
                    MachineType.ROWER -> Triple(prop.anchorX + 0.12f, 0.88f, 0.28f)
                    MachineType.BIKE -> Triple(prop.anchorX + 0.04f, 0.58f, 0.28f)
                    MachineType.SKIERG -> Triple(prop.anchorX + 0.36f, 0.38f, 0.32f)
                    MachineType.GHD -> Triple(prop.anchorX + 0.08f, 0.64f, 0.30f)
                    MachineType.SLED, MachineType.SLED_PUSH -> Triple(prop.anchorX, 0.48f, 0.30f)
                }
                buildXZEllipsePoly(cx, 0.001f, 0f, rx, rz, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.24f))
            }
            else -> Unit
        }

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

        buildXZEllipsePoly(centerX, 0.002f, centerZ, radiusX * 1.24f, radiusZ * 1.24f, cam, pA, xs, ys)
        canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.22f * heightFactor))

        buildXZEllipsePoly(centerX, 0.003f, centerZ, radiusX * 0.76f, radiusZ * 0.76f, cam, pA, xs, ys)
        canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.34f * heightFactor))

        val contacts = pose.activeContacts
        if (Contact.FEET_FLAT in contacts || Contact.HEELS_PINNED in contacts || Contact.TOES_PINNED in contacts) {
            if (p3.rightAnkle.y < 0.22f) {
                val rx = (p3.rightHeel.x + p3.rightToe.x) * 0.5f
                buildXZEllipsePoly(rx, 0.004f, p3.rightAnkle.z, 0.15f, 0.075f, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.30f))
            }
            if (p3.leftAnkle.y < 0.22f) {
                val lx = (p3.leftHeel.x + p3.leftToe.x) * 0.5f
                buildXZEllipsePoly(lx, 0.004f, p3.leftAnkle.z, 0.15f, 0.075f, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.26f))
            }
        }
        if (Contact.HANDS_PINNED in contacts) {
            if (p3.rightHand.y < 0.14f) {
                buildXZEllipsePoly(p3.rightHand.x, 0.004f, p3.rightHand.z, 0.09f, 0.07f, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.28f))
            }
            if (p3.leftHand.y < 0.14f) {
                buildXZEllipsePoly(p3.leftHand.x, 0.004f, p3.leftHand.z, 0.09f, 0.07f, cam, pA, xs, ys)
                canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(StagePalette.BLACK, 0.24f))
            }
        }
    }

    fun drawMotionPathArc3D(
        canvas: StageCanvas,
        motionPath: MotionPathData,
        target: MotionPathTarget,
        prop: EquipmentProp,
        t: Float = 0f,
        pose: MutableEvaluatedPose,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val pts3D = motionPath.points3D
        val pts2D = motionPath.points
        val count = if (pts3D.isNotEmpty()) pts3D.size else pts2D.size
        if (count == 0) return

        val cam = pool.camera
        val pA = pool.pA
        val pB = pool.pB
        val phaseKey = pose.phaseKey

        fun drawPathTrack(track3D: List<Vec3>, peakIdx: Int, dir3D: Vec3, fallbackDir2D: Vec2, use2DFallback: Boolean) {
            val n = if (track3D.isNotEmpty()) track3D.size else pts2D.size
            if (n == 0) return
            for (i in 0 until n) {
                if (track3D.isNotEmpty()) {
                    val pt = track3D[i]
                    cam.projectInto(pt.x, pt.y, pt.z, pA)
                } else if (use2DFallback) {
                    val pt = pts2D[i]
                    cam.projectInto(pt.x, pt.y, 0f, pA)
                }
                val sampleT = i / n.toFloat()
                val behind = KinematicsEvaluator.wrapUnit(t - sampleT)
                val wake = if (behind <= 0.24f) 1f - (behind / 0.24f) else 0f
                val dotAlpha = 0.15f + 0.57f * wake * wake
                val dotRadius = canvas.dpToPx(1.3f + 0.85f * wake)
                canvas.fillCircle(pA.x, pA.y, dotRadius, StagePalette.withAlpha(accentArgb, dotAlpha))
            }

            val hasDir3D = hypot(hypot(dir3D.x, dir3D.y), dir3D.z) > 0.5f
            val hasDir2D = hypot(fallbackDir2D.x, fallbackDir2D.y) > 0.5f
            if (peakIdx in 0 until n && (hasDir3D || hasDir2D)) {
                val peakX: Float
                val peakY: Float
                val peakZ: Float
                if (track3D.isNotEmpty()) {
                    val pt = track3D[peakIdx]
                    peakX = pt.x; peakY = pt.y; peakZ = pt.z
                } else {
                    val pt = pts2D[peakIdx]
                    peakX = pt.x; peakY = pt.y; peakZ = 0f
                }
                val dx = if (hasDir3D) dir3D.x else fallbackDir2D.x
                val dy = if (hasDir3D) dir3D.y else fallbackDir2D.y
                val dz = if (hasDir3D) dir3D.z else 0f
                cam.projectInto(peakX, peakY, peakZ, pA)
                cam.projectInto(peakX - dx * 0.08f, peakY - dy * 0.08f, peakZ - dz * 0.08f, pB)
                val sdx = pA.x - pB.x
                val sdy = pA.y - pB.y
                val sLen = hypot(sdx, sdy)
                if (sLen > 1f) {
                    val sx = sdx / sLen
                    val sy = sdy / sLen
                    val wingLen = canvas.dpToPx(5f)
                    val backX = -sx * wingLen * 0.82f
                    val backY = -sy * wingLen * 0.82f
                    val perpX = -sy * wingLen * 0.58f
                    val perpY = sx * wingLen * 0.58f
                    val chevronColor = StagePalette.withAlpha(accentArgb, 0.68f)
                    val chevronStroke = canvas.dpToPx(1.5f)
                    canvas.drawLine(pA.x + backX + perpX, pA.y + backY + perpY, pA.x, pA.y, chevronColor, chevronStroke, roundCap = true)
                    canvas.drawLine(pA.x + backX - perpX, pA.y + backY - perpY, pA.x, pA.y, chevronColor, chevronStroke, roundCap = true)
                }
            }
        }

        drawPathTrack(pts3D, motionPath.peakIndex, motionPath.approachDir3D, motionPath.approachDir, use2DFallback = true)
        if (motionPath.isBilateralLimb && motionPath.secondaryPoints3D.isNotEmpty()) {
            drawPathTrack(
                motionPath.secondaryPoints3D,
                motionPath.secondaryPeakIndex,
                motionPath.secondaryApproachDir3D,
                Vec2(),
                use2DFallback = false
            )
        }

        val isPeakPhase = phaseKey == PhaseKey.BOTTOM || phaseKey == PhaseKey.SQUEEZE || phaseKey == PhaseKey.LOCKOUT
        val haloDp = if (isPeakPhase) 7.0f else 5.6f
        val haloAlpha = if (isPeakPhase) 0.38f else 0.26f
        val coreDp = if (isPeakPhase) 3.0f else 2.6f

        fun drawDriverHalo(pt: MutableVec3) {
            cam.projectInto(pt.x, pt.y, pt.z, pA)
            canvas.fillCircle(pA.x, pA.y, canvas.dpToPx(haloDp), StagePalette.withAlpha(accentArgb, haloAlpha))
            canvas.fillCircle(pA.x, pA.y, canvas.dpToPx(coreDp), accentArgb)
        }

        val p3 = pool.pose3D
        if (motionPath.isBilateralLimb && target == MotionPathTarget.HAND) {
            val rPlanted = Contact.HANDS_PINNED in pose.activeContacts && isHandOnSupportSurface(p3.rightHand, prop)
            val lPlanted = Contact.HANDS_PINNED in pose.activeContacts && isHandOnSupportSurface(p3.leftHand, prop)
            if (!rPlanted) drawDriverHalo(p3.rightHand)
            if (!lPlanted) drawDriverHalo(p3.leftHand)
        } else if (motionPath.isBilateralLimb && target == MotionPathTarget.FOOT) {
            val rGrounded = isFootPointOnSurface(p3.rightToe, prop, tol = 0.08f) || isFootPointOnSurface(p3.rightHeel, prop, tol = 0.08f)
            val lGrounded = isFootPointOnSurface(p3.leftToe, prop, tol = 0.08f) || isFootPointOnSurface(p3.leftHeel, prop, tol = 0.08f)
            if (!rGrounded || (rGrounded && lGrounded)) drawDriverHalo(p3.rightToe)
            if (!lGrounded || (rGrounded && lGrounded)) drawDriverHalo(p3.leftToe)
        } else if (KinematicsEvaluator.readDriverJoint3DInto(target, p3, prop, pool.scratchJoint3D)) {
            drawDriverHalo(pool.scratchJoint3D)
        }
    }

    fun drawFormGuide3D(
        canvas: StageCanvas,
        guide: FormGuide,
        prop: EquipmentProp,
        pose: MutableEvaluatedPose,
        viewport: WorldRect,
        lateral: LateralProfile,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val cam = pool.camera
        val pA = pool.pA
        val pB = pool.pB
        val guideColor = StagePalette.withAlpha(accentArgb, 0.68f)
        val guideStroke = canvas.dpToPx(1.5f)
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
                    canvas.drawLine(pA.x, pA.y, pB.x, pB.y, guideColor, guideStroke, dashed = true)
                } else {
                    val sideSign = if (cos(yawRad) >= 0f) 1f else -1f
                    val zRef = sideSign * zMag
                    cam.projectInto(pose.hip.x - 0.20f, pose.knee.y, zRef, pA)
                    cam.projectInto(pose.knee.x + 0.16f, pose.knee.y, zRef, pB)
                    canvas.drawLine(pA.x, pA.y, pB.x, pB.y, guideColor, guideStroke, dashed = true)
                    if (pose.hip.y < pose.knee.y) {
                        val hipZ = sideSign * lateral.hipHalfWidth
                        cam.projectInto(pose.hip.x, pose.knee.y, hipZ, pA)
                        cam.projectInto(pose.hip.x, pose.hip.y, hipZ, pB)
                        canvas.drawLine(pA.x, pA.y, pB.x, pB.y, StagePalette.withAlpha(accentArgb, 0.85f), guideStroke)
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
                // Fade out smoothly at near-Front camera yaw where the sagittal plank line overlaps a leg.
                val frontFade = 1f - ((abs(sin(yawRad)) - 0.72f) / 0.24f).coerceIn(0f, 1f)
                if (frontFade <= 0.02f) return
                cam.projectInto(pose.ankle.x, pose.ankle.y, 0f, pA)
                cam.projectInto(pose.shoulder.x, pose.shoulder.y, 0f, pB)
                val dx = pB.x - pA.x
                val dy = pB.y - pA.y
                val len = hypot(dx, dy).coerceAtLeast(1f)
                val lift = (0.145f * pA.scale).coerceIn(canvas.dpToPx(8f), canvas.dpToPx(24f))
                var nx = (-dy / len) * lift
                var ny = (dx / len) * lift
                if (ny > 0f) {
                    nx = -nx
                    ny = -ny
                }
                canvas.drawLine(
                    pA.x + nx, pA.y + ny, pB.x + nx, pB.y + ny,
                    StagePalette.withAlpha(accentArgb, 0.68f * frontFade),
                    guideStroke,
                    dashed = true
                )
            }

            FormGuide.BAR_PATH_LINE -> {
                val frontFade = (1f - ((abs(sin(yawRad)) - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.6f)
                val bench = (prop as? EquipmentProp.Barbell)?.bench
                val lineX: Float
                val botY: Float
                val topY: Float
                if (bench != null) {
                    lineX = if (pool.pose3D.hasBarbell) pool.pose3D.barbellCenter.x else pose.shoulder.x
                    botY = bench.height + 0.04f
                    topY = (viewport.maxY - 0.14f).coerceAtLeast(botY + 0.60f)
                } else {
                    // Align vertical plumb guide to the athletic midfoot/shoelace balance line (~0.105m ahead of ankle).
                    lineX = pose.ankle.x + (pose.toe.x - pose.ankle.x) * 0.62f
                    botY = 0.02f
                    topY = (viewport.maxY - 0.16f).coerceAtLeast(1.10f)
                }
                cam.projectInto(lineX, botY, 0f, pA)
                cam.projectInto(lineX, topY, 0f, pB)
                canvas.drawLine(
                    pA.x, pA.y, pB.x, pB.y,
                    StagePalette.withAlpha(accentArgb, 0.52f * frontFade),
                    guideStroke,
                    dashed = true
                )
            }

            FormGuide.CHIN_OVER_BAR -> {
                if (pose.phaseKey != PhaseKey.SQUEEZE || prop !is EquipmentProp.PullupBar) return
                cam.projectInto(prop.anchor.x, prop.anchor.y, -0.42f, pA)
                cam.projectInto(prop.anchor.x, prop.anchor.y, 0.42f, pB)
                canvas.drawLine(pA.x, pA.y, pB.x, pB.y, guideColor, guideStroke, dashed = true)
            }

            FormGuide.NEUTRAL_SPINE -> {
                val active = pose.phaseKey == PhaseKey.DESCEND ||
                    pose.phaseKey == PhaseKey.BOTTOM ||
                    pose.phaseKey == PhaseKey.DRIVE_UP ||
                    pose.phaseKey == PhaseKey.PULL ||
                    pose.phaseKey == PhaseKey.SQUEEZE ||
                    pose.phaseKey == PhaseKey.LOCKOUT
                if (!active) return
                val frontFade = 1f - ((abs(sin(yawRad)) - 0.72f) / 0.24f).coerceIn(0f, 1f)
                if (frontFade <= 0.02f) return
                val p3 = pool.pose3D
                cam.projectInto(p3.hipCenter.x, p3.hipCenter.y, p3.hipCenter.z, pA)
                cam.projectInto(p3.shoulderCenter.x, p3.shoulderCenter.y, p3.shoulderCenter.z, pB)
                val dx = pB.x - pA.x
                val dy = pB.y - pA.y
                val len = hypot(dx, dy).coerceAtLeast(1f)
                val lift = (0.13f * pA.scale).coerceIn(canvas.dpToPx(8f), canvas.dpToPx(22f))
                var nx = (-dy / len) * lift
                var ny = (dx / len) * lift
                if (ny > 0f) {
                    nx = -nx
                    ny = -ny
                }
                canvas.drawLine(
                    pA.x + nx, pA.y + ny, pB.x + nx, pB.y + ny,
                    StagePalette.withAlpha(accentArgb, 0.62f * frontFade),
                    guideStroke,
                    dashed = true
                )
            }

            FormGuide.LOCKOUT_STACK -> {
                if (pose.phaseKey != PhaseKey.LOCKOUT) return
                val frontFade = 1f - ((abs(sin(yawRad)) - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.55f
                val p3 = pool.pose3D
                val lineX = p3.shoulderCenter.x
                val botY = 0.04f
                val topY = (maxOf(p3.rightHand.y, p3.leftHand.y, p3.head.y) + 0.08f)
                    .coerceAtMost(viewport.maxY - 0.08f)
                    .coerceAtLeast(1.10f)
                cam.projectInto(lineX, botY, 0f, pA)
                cam.projectInto(lineX, topY, 0f, pB)
                canvas.drawLine(
                    pA.x, pA.y, pB.x, pB.y,
                    StagePalette.withAlpha(accentArgb, 0.54f * frontFade),
                    guideStroke,
                    dashed = true
                )
            }
        }
    }

    fun drawPoseAndProps3D(
        canvas: StageCanvas,
        prop: EquipmentProp,
        pose: MutableEvaluatedPose,
        skeleton: Skeleton,
        lateral: LateralProfile,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val cam = pool.camera
        val p3 = pool.pose3D
        cam.keyLightScreenInto(pool.scratchLight2D)

        pool.clear()

        StagePropsRenderer3D.submitEnvironmentProps(prop, p3, lateral, cam, pool)

        // Legs & feet using shared Skeleton dimensions for 1:1 parity with AnimationAudit.
        // Joint pins attach directly to limb capsules so limbs never depth-fight or bury their own joints.
        pool.addCapsule(p3.leftHip, p3.leftKnee, skeleton.thighTopRadius, skeleton.kneeRadius, cam, dotStart = 1.0f, dotEnd = 1.0f)
        pool.addCapsule(p3.leftKnee, p3.leftAnkle, skeleton.kneeRadius, skeleton.ankleRadius, cam, dotStart = 1.0f)
        pool.addFoot(p3.leftAnkle, p3.leftHeel, p3.leftToe, skeleton.ankleRadius, cam)

        pool.addCapsule(p3.rightHip, p3.rightKnee, skeleton.thighTopRadius, skeleton.kneeRadius, cam, dotStart = 1.0f, dotEnd = 1.0f)
        pool.addCapsule(p3.rightKnee, p3.rightAnkle, skeleton.kneeRadius, skeleton.ankleRadius, cam, dotStart = 1.0f)
        pool.addFoot(p3.rightAnkle, p3.rightHeel, p3.rightToe, skeleton.ankleRadius, cam)

        val hipW = lateral.hipHalfWidth * 0.90f
        val waistW = lateral.hipHalfWidth * 0.86f
        val chestW = lateral.shoulderHalfWidth * 0.85f
        pool.addTorsoSegment(p3.hipCenter, p3.midSpine, skeleton.hipDepth, hipW, skeleton.waistDepth, waistW, 0, cam)
        pool.addTorsoSegment(p3.midSpine, p3.shoulderCenter, skeleton.waistDepth, waistW, skeleton.chestDepth, chestW, 1, cam)
        pool.addCapsule(p3.shoulderCenter, p3.neckTop, skeleton.neckRadius, skeleton.neckRadius * 0.88f, cam)
        pool.addHead(p3.neckTop, p3.head, skeleton.headRadius, cam)

        // Arms & sculpted hands (both sides, symmetric joint scales for 360-degree rotation).
        pool.addCapsule(p3.leftShoulder, p3.leftElbow, 0.041f, 0.029f, cam, dotStart = 1.0f, dotEnd = 0.85f)
        pool.addCapsule(p3.leftElbow, p3.leftHand, 0.029f, 0.021f, cam, dotStart = 0.85f)
        pool.addCapsule(p3.rightShoulder, p3.rightElbow, 0.041f, 0.029f, cam, dotStart = 1.0f, dotEnd = 0.85f)
        pool.addCapsule(p3.rightElbow, p3.rightHand, 0.029f, 0.021f, cam, dotStart = 0.85f)

        val contacts = pose.activeContacts
        val spineDx = p3.shoulderCenter.x - p3.hipCenter.x
        val spineDz = p3.shoulderCenter.z - p3.hipCenter.z
        val spineHorizLen = hypot(spineDx, spineDz)
        val palmDirX: Float
        val palmDirZ: Float
        if (spineHorizLen > 0.08f) {
            palmDirX = spineDx / spineHorizLen
            palmDirZ = spineDz / spineHorizLen
        } else {
            val fwdHorizLen = hypot(p3.shoulderForward.x, p3.shoulderForward.z)
            if (fwdHorizLen > 0.08f) {
                palmDirX = p3.shoulderForward.x / fwdHorizLen
                palmDirZ = p3.shoulderForward.z / fwdHorizLen
            } else {
                palmDirX = 1f
                palmDirZ = 0f
            }
        }
        val leftHandMode = resolveHandMode(p3.leftHand, isRight = false, prop = prop, contacts = contacts)
        val rightHandMode = resolveHandMode(p3.rightHand, isRight = true, prop = prop, contacts = contacts)
        pool.addHand(p3.leftElbow, p3.leftHand, palmDirX, 0f, palmDirZ, 0.021f, leftHandMode, isRight = false, cam = cam)
        pool.addHand(p3.rightElbow, p3.rightHand, palmDirX, 0f, palmDirZ, 0.021f, rightHandMode, isRight = true, cam = cam)

        StagePropsRenderer3D.submitHandheldProps(prop, p3, lateral, cam, pool)
        if (Contact.RINGS_GRIP in contacts || Contact.BAR_GRIP in contacts) {
            pool.addContactDot(p3.rightHand.x, p3.rightHand.y, p3.rightHand.z, 0.90f, cam)
            pool.addContactDot(p3.leftHand.x, p3.leftHand.y, p3.leftHand.z, 0.90f, cam)
        }
        if (Contact.HANDS_PINNED in contacts) {
            submitHandContact(p3.rightHand, prop, cam, pool)
            submitHandContact(p3.leftHand, prop, cam, pool)
        }
        if (Contact.HEELS_PINNED in contacts) {
            submitPointFootContact(p3.rightHeel, prop, cam, pool)
            submitPointFootContact(p3.leftHeel, prop, cam, pool)
        }
        if (Contact.TOES_PINNED in contacts) {
            submitPointFootContact(p3.rightToe, prop, cam, pool)
            submitPointFootContact(p3.leftToe, prop, cam, pool)
        }
        if (Contact.FEET_FLAT in contacts) {
            submitFlatFootContact(p3.rightHeel, p3.rightToe, prop, cam, pool)
            submitFlatFootContact(p3.leftHeel, p3.leftToe, prop, cam, pool)
        }
        if (Contact.BAR_ON_FLOOR in contacts && prop is EquipmentProp.Barbell && p3.hasBarbell &&
            p3.barbellCenter.y <= prop.plateRadius + 0.08f
        ) {
            val plateZ = maxOf(StagePropsRenderer3D.BARBELL_PLATE_Z, lateral.gripHalfWidth + 0.08f)
            pool.addContactRing(p3.barbellCenter.x, 0.005f, plateZ, 1f, 0f, 0.072f, 0.032f, 0.85f, cam)
            pool.addContactRing(p3.barbellCenter.x, 0.005f, -plateZ, 1f, 0f, 0.072f, 0.032f, 0.85f, cam)
        }

        pool.sortBackToFront()

        val pA = pool.pA
        val pB = pool.pB

        pool.forEachSorted { prim ->
            val shade = cam.depthShade(prim.sortDepth)
            val limbColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.INK, shade)

            when (prim.kind) {
                PrimKind.QUAD_3D -> StagePropsRenderer3D.drawQuad3D(canvas, prim, cam, pool, accentArgb)
                PrimKind.WALL_QUAD -> StagePropsRenderer3D.drawWallQuad3D(canvas, prim, cam, pool)
                PrimKind.VOLT_LINE -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    canvas.drawLine(
                        pA.x, pA.y, pB.x, pB.y,
                        argb = StagePalette.withAlpha(accentArgb, prim.rB),
                        strokePx = canvas.dpToPx(prim.rA),
                        roundCap = true
                    )
                }
                PrimKind.RIG_STRUT -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    val strutColor = StagePalette.withAlpha(
                        StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, shade),
                        prim.rB
                    )
                    canvas.drawLine(
                        pA.x, pA.y, pB.x, pB.y,
                        argb = strutColor,
                        strokePx = canvas.dpToPx(prim.rA),
                        roundCap = true
                    )
                }
                PrimKind.RIG_MOUNT -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    canvas.fillCircle(pA.x, pA.y, canvas.dpToPx(3f), StagePalette.INK_MUTED)
                }
                PrimKind.ROPE_SEGMENT -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    val ropeColor = if (prim.flag) {
                        StagePalette.lerpArgb(StagePalette.FIGURE_FAR, accentArgb, (shade * 0.7f + 0.3f).coerceIn(0f, 1f))
                    } else {
                        StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, (shade * 0.65f + 0.35f).coerceIn(0f, 1f))
                    }
                    canvas.drawLine(
                        pA.x, pA.y, pB.x, pB.y,
                        argb = ropeColor,
                        strokePx = canvas.dpToPx(prim.rA),
                        roundCap = true
                    )
                }
                PrimKind.CAPSULE -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    val rStart = (prim.rA * pA.scale).coerceIn(canvas.dpToPx(1.6f), canvas.dpToPx(10f))
                    val rEnd = (prim.rB * pB.scale).coerceIn(canvas.dpToPx(1.4f), canvas.dpToPx(9f))
                    drawTaperedLimb(
                        canvas = canvas,
                        sx = pA.x, sy = pA.y, depthA = pA.depth, scaleA = pA.scale,
                        ex = pB.x, ey = pB.y, depthB = pB.depth, scaleB = pB.scale,
                        startRadius = rStart, endRadius = rEnd,
                        dotStart = prim.rC, dotEnd = prim.rD,
                        color = limbColor, shade = shade, pool = pool
                    )
                }
                PrimKind.FOOT -> drawFoot3D(canvas, prim, limbColor, shade, cam, pool)
                PrimKind.HAND -> drawHand3D(canvas, prim, limbColor, shade, cam, pool)
                PrimKind.TORSO_SEGMENT -> {
                    val torsoColor = if (prim.intTag == 0) {
                        StagePalette.lerpArgb(StagePalette.FIGURE_PELVIS_FAR, StagePalette.FIGURE_PELVIS, (shade * 0.62f + 0.38f).coerceIn(0f, 1f))
                    } else {
                        StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.INK, (shade * 0.62f + 0.38f).coerceIn(0f, 1f))
                    }
                    drawTorsoSegment3D(canvas, prim, torsoColor, shade, cam, pool)
                }
                PrimKind.HEAD -> {
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    val headR = (prim.rA * pB.scale).coerceIn(canvas.dpToPx(5f), canvas.dpToPx(16f))
                    drawHead3D(
                        canvas = canvas,
                        headX = pB.x,
                        headY = pB.y,
                        radius = headR,
                        fillColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.INK, (shade * 0.55f + 0.45f).coerceIn(0f, 1f)),
                        shade = shade,
                        cam = cam,
                        pool = pool
                    )
                }
                PrimKind.BAR_SHAFT -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    val avgScale = (pA.scale + pB.scale) * 0.5f
                    val shaftRadiusM = if (prim.flag) 0.024f else 0.015f
                    val coreStroke = (shaftRadiusM * 2f * avgScale).coerceIn(
                        canvas.dpToPx(if (prim.flag) 3.4f else 2.2f),
                        canvas.dpToPx(if (prim.flag) 7.5f else 4.8f)
                    )
                    val barColor = StagePalette.lerpArgb(
                        StagePalette.FIGURE_FAR,
                        if (prim.flag) StagePalette.INK_MUTED else StagePalette.STAGE_RIG,
                        (shade * 0.65f + 0.35f).coerceIn(0f, 1f)
                    )
                    canvas.drawLine(
                        pA.x, pA.y, pB.x, pB.y,
                        argb = StagePalette.withAlpha(StagePalette.CANVAS, 0.78f),
                        strokePx = coreStroke + canvas.dpToPx(2.0f),
                        roundCap = true
                    )
                    canvas.drawLine(
                        pA.x, pA.y, pB.x, pB.y,
                        argb = barColor,
                        strokePx = coreStroke,
                        roundCap = true
                    )
                    canvas.drawLine(
                        pA.x, pA.y - coreStroke * 0.18f,
                        pB.x, pB.y - coreStroke * 0.18f,
                        argb = StagePalette.withAlpha(StagePalette.WHITE, (0.20f + 0.16f * shade).coerceIn(0f, 0.36f)),
                        strokePx = (coreStroke * 0.28f).coerceAtLeast(canvas.dpToPx(0.8f)),
                        roundCap = true
                    )
                }
                PrimKind.BAR_PLATE -> StagePropsRenderer3D.drawBarbellPlate3D(
                    canvas, prim.ax, prim.ay, prim.az, prim.rA, prim.rB, shade, cam, pool, accentArgb
                )
                PrimKind.FLYWHEEL -> StagePropsRenderer3D.drawFlywheel3D(
                    canvas, prim.ax, prim.ay, prim.az, prim.rA, prim.rB, shade, cam, pool, accentArgb
                )
                PrimKind.RING_STRAP -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    cam.projectInto(prim.bx, prim.by, prim.bz, pB)
                    val strapColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, StagePalette.STAGE_RIG, shade)
                    canvas.drawLine(pA.x, pA.y, pB.x, pB.y, strapColor, canvas.dpToPx(2.2f))
                }
                PrimKind.RING_LOOP -> {
                    val ringColor = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, accentArgb, (shade * 0.75f + 0.25f).coerceIn(0f, 1f))
                    StagePropsRenderer3D.drawRingLoop3D(canvas, prim.ax, prim.ay, prim.az, prim.rA, ringColor, cam, pool)
                }
                PrimKind.DUMBBELL -> {
                    StagePropsRenderer3D.drawDumbbell3D(
                        canvas, prim.ax, prim.ay, prim.az,
                        prim.bx, prim.by, prim.bz,
                        prim.rA, prim.rB, shade, cam, pool
                    )
                }
                PrimKind.KETTLEBELL -> {
                    StagePropsRenderer3D.drawKettlebell3D(
                        canvas, prim.ax, prim.ay, prim.az,
                        prim.bx, prim.by, prim.bz,
                        prim.cx, prim.cy, prim.cz,
                        prim.rA, prim.rB, shade, cam, pool, accentArgb
                    )
                }
                PrimKind.MED_BALL -> StagePropsRenderer3D.drawMedBall3D(canvas, prim.ax, prim.ay, prim.az, prim.rA, shade, cam, pool, accentArgb)
                PrimKind.CONTACT_RING -> drawContactRing3D(canvas, prim, shade, cam, pool, accentArgb)
                PrimKind.CONTACT_DOT -> {
                    cam.projectInto(prim.ax, prim.ay, prim.az, pA)
                    val symAlpha = (prim.rA * (0.68f + 0.32f * shade)).coerceIn(0f, 1f)
                    canvas.fillCircle(pA.x, pA.y, canvas.dpToPx(3.6f), StagePalette.withAlpha(StagePalette.CANVAS, 0.68f * symAlpha))
                    canvas.fillCircle(pA.x, pA.y, canvas.dpToPx(2.4f), StagePalette.withAlpha(accentArgb, symAlpha))
                }
            }
        }
    }

    private fun drawTorsoSegment3D(
        canvas: StageCanvas,
        prim: Primitive3D,
        color: Int,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val ax = prim.ax; val ay = prim.ay; val az = prim.az
        val bx = prim.bx; val by = prim.by; val bz = prim.bz
        val depthA = prim.rA; val widthA = prim.rB
        val depthB = prim.rC; val widthB = prim.rD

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

        buildOriented3DEllipsePoly(ax, ay, az, fwdA, depthA, rightA, widthA, cam, pU1, pool.polyX, pool.polyY)
        buildOriented3DEllipsePoly(bx, by, bz, fwdB, depthB, rightB, widthB, cam, pU2, pool.polyBX, pool.polyBY)

        val lightMod = cam.faceLight(
            (fwdA.x + fwdB.x) * 0.5f,
            (fwdA.y + fwdB.y) * 0.5f,
            (fwdA.z + fwdB.z) * 0.5f
        )
        val darkBase = if (prim.intTag == 0) StagePalette.FIGURE_PELVIS_FAR else StagePalette.FIGURE_FAR
        val shadedFill = StagePalette.lerpArgb(darkBase, color, (0.64f + 0.36f * lightMod).coerceIn(0f, 1f))
        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.76f)
        val waistContourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.50f)
        val contourPx = canvas.dpToPx(3f)
        val bottomRingContour = if (prim.intTag == 1) waistContourColor else contourColor
        val topRingContour = if (prim.intTag == 0) waistContourColor else contourColor

        if (hasHull) {
            val nx = -screenDy / screenLen
            val ny = screenDx / screenLen
            val extA = hypot(su1x * nx + su1y * ny, sv1x * nx + sv1y * ny)
            val extB = hypot(su2x * nx + su2y * ny, sv2x * nx + sv2y * ny)

            canvas.strokePolygon(pool.polyX, pool.polyY, TORSO_RING_SEGMENTS, bottomRingContour, contourPx, roundJoin = true)
            canvas.strokePolygon(pool.polyBX, pool.polyBY, TORSO_RING_SEGMENTS, topRingContour, contourPx, roundJoin = true)

            val hx = pool.hullX
            val hy = pool.hullY
            hx[0] = pA.x + nx * extA; hy[0] = pA.y + ny * extA
            hx[1] = pB.x + nx * extB; hy[1] = pB.y + ny * extB
            hx[2] = pB.x - nx * extB; hy[2] = pB.y - ny * extB
            hx[3] = pA.x - nx * extA; hy[3] = pA.y - ny * extA
            canvas.strokePolygon(hx, hy, 4, contourColor, contourPx, roundJoin = true)
            canvas.fillPolygon(hx, hy, 4, shadedFill)

            canvas.fillPolygon(pool.polyX, pool.polyY, TORSO_RING_SEGMENTS, shadedFill)
            canvas.fillPolygon(pool.polyBX, pool.polyBY, TORSO_RING_SEGMENTS, shadedFill)

            val lightDot = nx * pool.scratchLight2D.x + ny * pool.scratchLight2D.y
            val sideSign = if (lightDot >= 0f) 1f else -1f
            val rimAlpha = (0.14f + 0.16f * abs(lightDot)) * (0.45f + 0.55f * shade)
            canvas.drawLine(
                pA.x + nx * sideSign * extA * 0.72f,
                pA.y + ny * sideSign * extA * 0.72f,
                pB.x + nx * sideSign * extB * 0.72f,
                pB.y + ny * sideSign * extB * 0.72f,
                argb = StagePalette.withAlpha(StagePalette.WHITE, rimAlpha.coerceIn(0f, 0.30f)),
                strokePx = canvas.dpToPx(1.6f),
                roundCap = true
            )
            if (prim.intTag == 1) {
                val chestGlow = (0.08f + 0.08f * lightMod) * (0.45f + 0.55f * shade)
                canvas.drawLine(
                    pA.x + (pB.x - pA.x) * 0.28f + nx * sideSign * extA * 0.32f,
                    pA.y + (pB.y - pA.y) * 0.28f + ny * sideSign * extA * 0.32f,
                    pA.x + (pB.x - pA.x) * 0.86f + nx * sideSign * extB * 0.36f,
                    pA.y + (pB.y - pA.y) * 0.86f + ny * sideSign * extB * 0.36f,
                    argb = StagePalette.withAlpha(StagePalette.WHITE, chestGlow.coerceIn(0f, 0.18f)),
                    strokePx = canvas.dpToPx(2.4f),
                    roundCap = true
                )
            }
        } else {
            canvas.strokePolygon(pool.polyX, pool.polyY, TORSO_RING_SEGMENTS, bottomRingContour, contourPx, roundJoin = true)
            canvas.strokePolygon(pool.polyBX, pool.polyBY, TORSO_RING_SEGMENTS, topRingContour, contourPx, roundJoin = true)
            canvas.fillPolygon(pool.polyX, pool.polyY, TORSO_RING_SEGMENTS, shadedFill)
            canvas.fillPolygon(pool.polyBX, pool.polyBY, TORSO_RING_SEGMENTS, shadedFill)
        }
    }

    private fun buildOriented3DEllipsePoly(
        cx: Float,
        cy: Float,
        cz: Float,
        fwd: MutableVec3,
        depth: Float,
        right: MutableVec3,
        width: Float,
        cam: StageCamera3D,
        scratch: ProjectedPoint3D,
        outX: FloatArray,
        outY: FloatArray
    ) {
        val step = (2.0 * PI / TORSO_RING_SEGMENTS).toFloat()
        val ux = fwd.x * depth; val uy = fwd.y * depth; val uz = fwd.z * depth
        val vx = right.x * width; val vy = right.y * width; val vz = right.z * width
        for (i in 0 until TORSO_RING_SEGMENTS) {
            val ang = i * step
            val c = cos(ang)
            val s = sin(ang)
            cam.projectInto(cx + ux * c + vx * s, cy + uy * c + vy * s, cz + uz * c + vz * s, scratch)
            outX[i] = scratch.x
            outY[i] = scratch.y
        }
    }

    private fun buildXZEllipsePoly(
        cx: Float,
        cy: Float,
        cz: Float,
        rx: Float,
        rz: Float,
        cam: StageCamera3D,
        scratch: ProjectedPoint3D,
        outX: FloatArray,
        outY: FloatArray
    ) {
        val step = (2.0 * PI / SHADOW_SEGMENTS).toFloat()
        for (i in 0 until SHADOW_SEGMENTS) {
            val ang = i * step
            cam.projectInto(cx + cos(ang) * rx, cy, cz + sin(ang) * rz, scratch)
            outX[i] = scratch.x
            outY[i] = scratch.y
        }
    }

    private fun drawHead3D(
        canvas: StageCanvas,
        headX: Float,
        headY: Float,
        radius: Float,
        fillColor: Int,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        canvas.fillCircle(headX, headY, radius + canvas.dpToPx(1.6f), StagePalette.withAlpha(StagePalette.CANVAS, 0.80f))
        canvas.fillCircle(headX, headY, radius, fillColor)

        val lx = pool.scratchLight2D.x
        val ly = pool.scratchLight2D.y
        canvas.fillCircle(
            headX + lx * radius * 0.30f,
            headY + ly * radius * 0.30f,
            radius * 0.42f,
            StagePalette.withAlpha(StagePalette.WHITE, (0.14f + 0.10f * shade).coerceIn(0f, 0.24f))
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

        val visorCenterX = headX + camFwdX * radius * 0.66f + camUpX * radius * 0.12f
        val visorCenterY = headY + camFwdY * radius * 0.66f + camUpY * radius * 0.12f
        val halfSpan = radius * (0.28f + 0.24f * camFwdZ.coerceAtLeast(0f))
        val visorAlpha = ((camFwdZ + 0.22f) / 0.45f).coerceIn(0f, 1f)

        canvas.drawLine(
            visorCenterX - camRightX * halfSpan,
            visorCenterY - camRightY * halfSpan,
            visorCenterX + camRightX * halfSpan,
            visorCenterY + camRightY * halfSpan,
            argb = StagePalette.withAlpha(StagePalette.CANVAS, visorAlpha),
            strokePx = (radius * 0.22f).coerceIn(canvas.dpToPx(1.6f), canvas.dpToPx(3f)),
            roundCap = true
        )
    }

    private fun resolveHandMode(
        hand: MutableVec3,
        isRight: Boolean,
        prop: EquipmentProp,
        contacts: Set<Contact>
    ): Int {
        if (Contact.BAR_GRIP in contacts || Contact.RINGS_GRIP in contacts) return HAND_MODE_GRIP
        if (Contact.HANDS_PINNED in contacts && isHandOnSupportSurface(hand, prop)) {
            return when (prop) {
                is EquipmentProp.Dumbbell,
                is EquipmentProp.DipBars,
                is EquipmentProp.MachineRig,
                is EquipmentProp.ClimbingRope -> HAND_MODE_GRIP
                else -> HAND_MODE_PLANTED
            }
        }
        return when (prop) {
            is EquipmentProp.Barbell,
            is EquipmentProp.JumpRope,
            is EquipmentProp.ClimbingRope,
            is EquipmentProp.DipBars,
            is EquipmentProp.MachineRig -> HAND_MODE_GRIP
            is EquipmentProp.Dumbbell -> when (prop.attachment) {
                HandAttachment.RIGHT_ONLY -> if (isRight) HAND_MODE_GRIP else HAND_MODE_OPEN
                HandAttachment.LEFT_ONLY -> if (!isRight) HAND_MODE_GRIP else HAND_MODE_OPEN
                else -> HAND_MODE_GRIP
            }
            is EquipmentProp.Kettlebell -> when (prop.attachment) {
                HandAttachment.RIGHT_ONLY -> if (isRight) HAND_MODE_GRIP else HAND_MODE_OPEN
                HandAttachment.LEFT_ONLY -> if (!isRight) HAND_MODE_GRIP else HAND_MODE_OPEN
                else -> HAND_MODE_GRIP
            }
            else -> HAND_MODE_OPEN
        }
    }

    private fun drawHand3D(
        canvas: StageCanvas,
        prim: Primitive3D,
        color: Int,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val ex = prim.ax; val ey = prim.ay; val ez = prim.az
        val wx = prim.bx; val wy = prim.by; val wz = prim.bz
        val fdx = wx - ex; val fdy = wy - ey; val fdz = wz - ez
        val fLen = hypot(hypot(fdx, fdy), fdz).coerceAtLeast(1e-3f)
        val fx = fdx / fLen; val fy = fdy / fLen; val fz = fdz / fLen

        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.80f)
        val pA = pool.pA; val pB = pool.pB
        val lx = pool.scratchLight2D.x; val ly = pool.scratchLight2D.y

        when (prim.intTag) {
            HAND_MODE_GRIP -> {
                val kx = wx + fx * 0.012f
                val ky = wy + fy * 0.012f
                val kz = wz + fz * 0.012f
                cam.projectInto(wx, wy, wz, pA)
                cam.projectInto(kx, ky, kz, pB)
                val fistR = (0.029f * pB.scale).coerceIn(canvas.dpToPx(2.3f), canvas.dpToPx(6.2f))
                val pad = canvas.dpToPx(1.3f)
                val fill = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, color, (0.68f + 0.32f * shade).coerceIn(0f, 1f))
                canvas.fillCircle(pB.x, pB.y, fistR + pad, contourColor)
                canvas.fillCircle(pB.x, pB.y, fistR, fill)
                // Knuckle highlight & subtle wrist cuff.
                canvas.fillCircle(
                    pB.x + lx * fistR * 0.28f,
                    pB.y + ly * fistR * 0.28f,
                    fistR * 0.38f,
                    StagePalette.withAlpha(StagePalette.WHITE, (0.14f + 0.12f * shade).coerceIn(0f, 0.26f))
                )
                canvas.fillCircle(pA.x, pA.y, (fistR * 0.36f).coerceAtLeast(canvas.dpToPx(1.1f)), StagePalette.withAlpha(StagePalette.FIGURE_JOINT, 0.62f))
            }

            HAND_MODE_PLANTED -> {
                val px = prim.cx; val pz = prim.cz
                // Lateral width vector perpendicular to horizontal palm forward dir.
                val sx = -pz
                val sz = px
                val baseY = (wy - 0.010f).coerceAtLeast(0.004f)
                val topY = baseY + 0.014f
                val xs = pool.polyX; val ys = pool.polyY

                // 5-vertex flat palm wedge anchored under wrist extending forward along support surface.
                cam.projectInto(wx - px * 0.016f - sx * 0.024f, topY, wz - pz * 0.016f - sz * 0.024f, pA); xs[0] = pA.x; ys[0] = pA.y
                cam.projectInto(wx + px * 0.036f - sx * 0.030f, baseY + 0.008f, wz + pz * 0.036f - sz * 0.030f, pA); xs[1] = pA.x; ys[1] = pA.y
                cam.projectInto(wx + px * 0.062f, baseY + 0.004f, wz + pz * 0.062f, pA); xs[2] = pA.x; ys[2] = pA.y
                cam.projectInto(wx + px * 0.036f + sx * 0.030f, baseY + 0.008f, wz + pz * 0.036f + sz * 0.030f, pA); xs[3] = pA.x; ys[3] = pA.y
                cam.projectInto(wx - px * 0.016f + sx * 0.024f, topY, wz - pz * 0.016f + sz * 0.024f, pA); xs[4] = pA.x; ys[4] = pA.y

                val light = cam.faceLight(0f, 1f, 0f)
                val fill = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, color, (0.62f + 0.38f * light).coerceIn(0f, 1f))
                canvas.strokePolygon(xs, ys, 5, contourColor, canvas.dpToPx(2.4f), roundJoin = true)
                canvas.fillPolygon(xs, ys, 5, fill)
                canvas.drawLine(
                    (xs[0] + xs[4]) * 0.5f, (ys[0] + ys[4]) * 0.5f,
                    (xs[1] + xs[3]) * 0.5f, (ys[1] + ys[3]) * 0.5f,
                    argb = StagePalette.withAlpha(StagePalette.WHITE, (0.14f + 0.12f * shade).coerceIn(0f, 0.26f)),
                    strokePx = canvas.dpToPx(1.2f),
                    roundCap = true
                )
            }

            else -> {
                // HAND_MODE_OPEN: sleek rounded palm mitten extending along forearm axis (reads cleanly even edge-on).
                val tipX = wx + fx * 0.056f
                val tipY = wy + fy * 0.056f
                val tipZ = wz + fz * 0.056f
                cam.projectInto(wx, wy, wz, pA)
                cam.projectInto(tipX, tipY, tipZ, pB)
                val rWrist = (0.022f * pA.scale).coerceIn(canvas.dpToPx(1.8f), canvas.dpToPx(4.8f))
                val rTip = (0.018f * pB.scale).coerceIn(canvas.dpToPx(1.5f), canvas.dpToPx(4.0f))
                val fill = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, color, (0.66f + 0.34f * shade).coerceIn(0f, 1f))
                drawTaperedLimb(
                    canvas = canvas,
                    sx = pA.x, sy = pA.y, depthA = pA.depth, scaleA = pA.scale,
                    ex = pB.x, ey = pB.y, depthB = pB.depth, scaleB = pB.scale,
                    startRadius = rWrist, endRadius = rTip,
                    dotStart = 0f, dotEnd = 0f,
                    color = fill, shade = shade, pool = pool
                )
                canvas.fillCircle(
                    pA.x, pA.y,
                    (rWrist * 0.42f).coerceAtLeast(canvas.dpToPx(1.0f)),
                    StagePalette.withAlpha(StagePalette.FIGURE_JOINT, 0.52f)
                )
            }
        }
    }

    private fun drawFoot3D(
        canvas: StageCanvas,
        prim: Primitive3D,
        color: Int,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val ax = prim.ax; val ay = prim.ay; val az = prim.az
        val hx = prim.bx; val hy = prim.by; val hz = prim.bz
        val tx = prim.cx; val ty = prim.cy; val tz = prim.cz
        val ankleR = prim.rA

        val sdx = tx - hx; val sdy = ty - hy; val sdz = tz - hz
        val soleLen = hypot(hypot(sdx, sdy), sdz)
        if (soleLen < 1e-3f) {
            cam.projectInto(ax, ay, az, pool.pA)
            val r = (ankleR * pool.pA.scale).coerceIn(canvas.dpToPx(2f), canvas.dpToPx(6f))
            canvas.fillCircle(pool.pA.x, pool.pA.y, r + canvas.dpToPx(1.4f), StagePalette.withAlpha(StagePalette.CANVAS, 0.80f))
            canvas.fillCircle(pool.pA.x, pool.pA.y, r, color)
            return
        }
        val fx = sdx / soleLen; val fy = sdy / soleLen; val fz = sdz / soleLen

        val vax = ax - hx; val vay = ay - hy; val vaz = az - hz
        val alongAnkle = vax * fx + vay * fy + vaz * fz
        var dux = vax - fx * alongAnkle
        var duy = vay - fy * alongAnkle
        var duz = vaz - fz * alongAnkle
        var dorsalLen = hypot(hypot(dux, duy), duz)
        if (dorsalLen < 0.01f) {
            // Safe orthogonal fallback when ankle/heel/toe are nearly collinear.
            val refX = if (abs(fy) < 0.9f) 0f else 1f
            val refY = if (abs(fy) < 0.9f) 1f else 0f
            val dot = refX * fx + refY * fy
            dux = refX - fx * dot
            duy = refY - fy * dot
            duz = -fz * dot
            dorsalLen = hypot(hypot(dux, duy), duz).coerceAtLeast(1e-4f)
        }
        val ux = dux / dorsalLen; val uy = duy / dorsalLen; val uz = duz / dorsalLen
        val footH = dorsalLen.coerceIn(0.045f, 0.095f)

        var sx = fy * uz - fz * uy
        var sy = fz * ux - fx * uz
        var sz = fx * uy - fy * ux
        val sLen = hypot(hypot(sx, sy), sz).coerceAtLeast(1e-4f)
        sx /= sLen; sy /= sLen; sz /= sLen

        val distToToe = (soleLen - alongAnkle).coerceAtLeast(0.05f)
        val ankleBackF = (alongAnkle - ankleR * 0.85f).coerceAtLeast(-0.004f)
        val ankleFrontF = (alongAnkle + ankleR * 0.90f).coerceAtMost(soleLen - 0.020f)
        val vampF = maxOf(
            ankleFrontF + 0.008f,
            soleLen - (distToToe * 0.36f).coerceIn(0.025f, 0.075f)
        ).coerceAtMost(soleLen - 0.010f)
        val ballF = (soleLen - 0.018f).coerceAtLeast(ankleFrontF + 0.010f)

        val pf = pool.footFwd
        val pu = pool.footUp
        val pw = pool.footW
        // CCW profile in (fwd, up) plane: heel bottom -> ball bottom -> toe tip -> vamp -> ankle front -> ankle back -> heel counter
        pf[0] = 0.004f;           pu[0] = 0f;             pw[0] = 0.030f
        pf[1] = ballF;            pu[1] = 0f;             pw[1] = 0.042f
        pf[2] = soleLen + 0.004f; pu[2] = footH * 0.22f;  pw[2] = 0.029f
        pf[3] = vampF;            pu[3] = footH * 0.44f;  pw[3] = 0.038f
        pf[4] = ankleFrontF;      pu[4] = footH - 0.004f; pw[4] = ankleR * 1.04f
        pf[5] = ankleBackF;       pu[5] = footH - 0.004f; pw[5] = ankleR * 1.04f
        pf[6] = -0.008f;          pu[6] = footH * 0.42f;  pw[6] = 0.031f

        val pPlusX = pool.polyX; val pPlusY = pool.polyY
        val pMinusX = pool.polyBX; val pMinusY = pool.polyBY
        val scratch = pool.pA
        for (i in 0 until 7) {
            val bx = hx + fx * pf[i] + ux * pu[i]
            val by = hy + fy * pf[i] + uy * pu[i]
            val bz = hz + fz * pf[i] + uz * pu[i]
            val w = pw[i]
            cam.projectInto(bx + sx * w, by + sy * w, bz + sz * w, scratch)
            pPlusX[i] = scratch.x; pPlusY[i] = scratch.y
            cam.projectInto(bx - sx * w, by - sy * w, bz - sz * w, scratch)
            pMinusX[i] = scratch.x; pMinusY[i] = scratch.y
        }

        val midF = soleLen * 0.45f
        val midU = footH * 0.40f
        val cx = hx + fx * midF + ux * midU
        val cy = hy + fy * midF + uy * midU
        val cz = hz + fz * midF + uz * midU
        val plusSideVis = cam.isFaceVisible(cx + sx * 0.034f, cy + sy * 0.034f, cz + sz * 0.034f, sx, sy, sz)
        val minusSideVis = cam.isFaceVisible(cx - sx * 0.034f, cy - sy * 0.034f, cz - sz * 0.034f, -sx, -sy, -sz)

        val edgeVis = pool.footEdgeVis
        for (i in 0 until 7) {
            val j = (i + 1) % 7
            val df = pf[j] - pf[i]
            val du = pu[j] - pu[i]
            val eLen = hypot(df, du).coerceAtLeast(1e-4f)
            val nf = du / eLen
            val nu = -df / eLen
            val nx = fx * nf + ux * nu
            val ny = fy * nf + uy * nu
            val nz = fz * nf + uz * nu
            val mf = (pf[i] + pf[j]) * 0.5f
            val mu = (pu[i] + pu[j]) * 0.5f
            edgeVis[i] = cam.isFaceVisible(
                hx + fx * mf + ux * mu,
                hy + fy * mf + uy * mu,
                hz + fz * mf + uz * mu,
                nx, ny, nz
            )
        }

        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.80f)
        val contourPx = canvas.dpToPx(2.6f)
        val qx = pool.hullX; val qy = pool.hullY

        // Pass 1: stroke all visible faces first for one clean outer silhouette with zero internal dark seams.
        for (i in 0 until 7) {
            if (!edgeVis[i]) continue
            val j = (i + 1) % 7
            qx[0] = pMinusX[i]; qy[0] = pMinusY[i]
            qx[1] = pMinusX[j]; qy[1] = pMinusY[j]
            qx[2] = pPlusX[j];  qy[2] = pPlusY[j]
            qx[3] = pPlusX[i];  qy[3] = pPlusY[i]
            canvas.strokePolygon(qx, qy, 4, contourColor, contourPx, roundJoin = true)
        }
        if (plusSideVis) canvas.strokePolygon(pPlusX, pPlusY, 7, contourColor, contourPx, roundJoin = true)
        if (minusSideVis) canvas.strokePolygon(pMinusX, pMinusY, 7, contourColor, contourPx, roundJoin = true)

        // Pass 2: fill shaded 3D perimeter faces and visible side profile.
        val soleBase = StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, StagePalette.FIGURE_FAR, (0.38f + 0.42f * shade).coerceIn(0f, 1f))
        for (i in 0 until 7) {
            if (!edgeVis[i]) continue
            val j = (i + 1) % 7
            val df = pf[j] - pf[i]
            val du = pu[j] - pu[i]
            val eLen = hypot(df, du).coerceAtLeast(1e-4f)
            val nf = du / eLen
            val nu = -df / eLen
            val light = cam.faceLight(fx * nf + ux * nu, fy * nf + uy * nu, fz * nf + uz * nu)
            val faceFill = if (i == 0) {
                StagePalette.lerpArgb(StagePalette.CANVAS_ELEVATED, soleBase, (0.65f + 0.35f * light).coerceIn(0f, 1f))
            } else {
                StagePalette.lerpArgb(StagePalette.FIGURE_FAR, color, (0.58f + 0.42f * light).coerceIn(0f, 1f))
            }
            qx[0] = pMinusX[i]; qy[0] = pMinusY[i]
            qx[1] = pMinusX[j]; qy[1] = pMinusY[j]
            qx[2] = pPlusX[j];  qy[2] = pPlusY[j]
            qx[3] = pPlusX[i];  qy[3] = pPlusY[i]
            canvas.fillPolygon(qx, qy, 4, faceFill)
        }

        val outsoleColor = StagePalette.withAlpha(
            StagePalette.lerpArgb(StagePalette.FIGURE_JOINT, StagePalette.STAGE_RIG, shade * 0.25f),
            0.85f
        )
        val outsoleStroke = canvas.dpToPx(1.5f)
        if (plusSideVis) {
            val light = cam.faceLight(sx, sy, sz)
            val sideFill = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, color, (0.60f + 0.40f * light).coerceIn(0f, 1f))
            canvas.fillPolygon(pPlusX, pPlusY, 7, sideFill)
            canvas.drawLine(pPlusX[0], pPlusY[0], pPlusX[1], pPlusY[1], outsoleColor, outsoleStroke, roundCap = true)
            canvas.drawLine(pPlusX[1], pPlusY[1], pPlusX[2], pPlusY[2], outsoleColor, outsoleStroke, roundCap = true)
        }
        if (minusSideVis) {
            val light = cam.faceLight(-sx, -sy, -sz)
            val sideFill = StagePalette.lerpArgb(StagePalette.FIGURE_FAR, color, (0.60f + 0.40f * light).coerceIn(0f, 1f))
            canvas.fillPolygon(pMinusX, pMinusY, 7, sideFill)
            canvas.drawLine(pMinusX[0], pMinusY[0], pMinusX[1], pMinusY[1], outsoleColor, outsoleStroke, roundCap = true)
            canvas.drawLine(pMinusX[1], pMinusY[1], pMinusX[2], pMinusY[2], outsoleColor, outsoleStroke, roundCap = true)
        }

        // Subtle studio highlight along dorsal instep ridge when top vamp faces camera.
        if (edgeVis[2] || edgeVis[3]) {
            val rimAlpha = (0.14f + 0.14f * shade).coerceIn(0f, 0.28f)
            canvas.drawLine(
                (pMinusX[3] + pPlusX[3]) * 0.5f, (pMinusY[3] + pPlusY[3]) * 0.5f,
                (pMinusX[4] + pPlusX[4]) * 0.5f, (pMinusY[4] + pPlusY[4]) * 0.5f,
                argb = StagePalette.withAlpha(StagePalette.WHITE, rimAlpha),
                strokePx = canvas.dpToPx(1.2f),
                roundCap = true
            )
        }
    }

    private fun drawTaperedLimb(
        canvas: StageCanvas,
        sx: Float,
        sy: Float,
        depthA: Float,
        scaleA: Float,
        ex: Float,
        ey: Float,
        depthB: Float,
        scaleB: Float,
        startRadius: Float,
        endRadius: Float,
        dotStart: Float,
        dotEnd: Float,
        color: Int,
        shade: Float,
        pool: RenderPool3D
    ) {
        val contourColor = StagePalette.withAlpha(StagePalette.CANVAS, 0.80f)
        val contourPad = canvas.dpToPx(1.4f)
        val dx = ex - sx
        val dy = ey - sy
        val len = hypot(dx, dy)
        if (len < 1e-3f) {
            canvas.fillCircle(sx, sy, startRadius + contourPad, contourColor)
            canvas.fillCircle(sx, sy, startRadius, color)
            if (depthA >= depthB && dotStart > 0f) {
                val r = (0.016f * dotStart * scaleA).coerceIn(canvas.dpToPx(1.3f), canvas.dpToPx(2.8f))
                canvas.fillCircle(sx, sy, r, StagePalette.withAlpha(StagePalette.FIGURE_JOINT, 0.72f))
            } else if (depthB > depthA && dotEnd > 0f) {
                val r = (0.016f * dotEnd * scaleB).coerceIn(canvas.dpToPx(1.3f), canvas.dpToPx(2.8f))
                canvas.fillCircle(ex, ey, r, StagePalette.withAlpha(StagePalette.FIGURE_JOINT, 0.72f))
            }
            return
        }
        val nx = -dy / len
        val ny = dx / len
        val hx = pool.hullX
        val hy = pool.hullY

        hx[0] = sx + nx * (startRadius + contourPad); hy[0] = sy + ny * (startRadius + contourPad)
        hx[1] = ex + nx * (endRadius + contourPad); hy[1] = ey + ny * (endRadius + contourPad)
        hx[2] = ex - nx * (endRadius + contourPad); hy[2] = ey - ny * (endRadius + contourPad)
        hx[3] = sx - nx * (startRadius + contourPad); hy[3] = sy - ny * (startRadius + contourPad)
        canvas.fillPolygon(hx, hy, 4, contourColor)
        canvas.fillCircle(sx, sy, startRadius + contourPad, contourColor)
        canvas.fillCircle(ex, ey, endRadius + contourPad, contourColor)

        hx[0] = sx + nx * startRadius; hy[0] = sy + ny * startRadius
        hx[1] = ex + nx * endRadius; hy[1] = ey + ny * endRadius
        hx[2] = ex - nx * endRadius; hy[2] = ey - ny * endRadius
        hx[3] = sx - nx * startRadius; hy[3] = sy - ny * startRadius
        canvas.fillPolygon(hx, hy, 4, color)
        canvas.fillCircle(sx, sy, startRadius, color)
        canvas.fillCircle(ex, ey, endRadius, color)

        if (len > canvas.dpToPx(6f)) {
            val light2D = pool.scratchLight2D
            val dot = nx * light2D.x + ny * light2D.y
            val sign = if (dot >= 0f) 1f else -1f
            val rimAlpha = (0.10f + 0.16f * abs(dot)) * (0.40f + 0.60f * shade)
            canvas.drawLine(
                sx + nx * sign * startRadius * 0.48f,
                sy + ny * sign * startRadius * 0.48f,
                ex + nx * sign * endRadius * 0.48f,
                ey + ny * sign * endRadius * 0.48f,
                argb = StagePalette.withAlpha(StagePalette.WHITE, rimAlpha.coerceIn(0f, 0.26f)),
                strokePx = (minOf(startRadius, endRadius) * 0.36f).coerceIn(canvas.dpToPx(1f), canvas.dpToPx(2.2f)),
                roundCap = true
            )
        }

        // Attached joint pins fade smoothly only when the opposite end is nearer and eclipses this joint on screen.
        if (dotStart > 0f) {
            val vis = if (depthB > depthA + 0.03f) {
                ((len - endRadius * 0.45f) / (endRadius * 0.95f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            } else {
                1f
            }
            if (vis > 0.05f) {
                val r = (0.016f * dotStart * scaleA).coerceIn(canvas.dpToPx(1.3f), canvas.dpToPx(2.8f))
                canvas.fillCircle(sx, sy, r, StagePalette.withAlpha(StagePalette.FIGURE_JOINT, 0.72f * vis))
            }
        }
        if (dotEnd > 0f) {
            val vis = if (depthA > depthB + 0.03f) {
                ((len - startRadius * 0.45f) / (startRadius * 0.95f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            } else {
                1f
            }
            if (vis > 0.05f) {
                val r = (0.016f * dotEnd * scaleB).coerceIn(canvas.dpToPx(1.3f), canvas.dpToPx(2.8f))
                canvas.fillCircle(ex, ey, r, StagePalette.withAlpha(StagePalette.FIGURE_JOINT, 0.72f * vis))
            }
        }
    }

    private fun resolveBench(prop: EquipmentProp): EquipmentProp.Bench? = when (prop) {
        is EquipmentProp.Bench -> prop
        is EquipmentProp.Barbell -> prop.bench
        is EquipmentProp.Dumbbell -> prop.bench
        else -> null
    }

    private fun resolveHorizontalContactY(pt: MutableVec3, prop: EquipmentProp, tol: Float = 0.09f): Float? {
        if (pt.y <= tol) return 0.005f
        resolveBench(prop)?.let { b ->
            val halfL = b.length * 0.5f + 0.10f
            if (pt.x in (b.x - halfL)..(b.x + halfL) && abs(pt.y - b.height) <= tol + 0.03f) {
                return b.height + 0.005f
            }
        }
        return when (prop) {
            is EquipmentProp.PlyoBox -> {
                val halfW = prop.width * 0.5f + 0.10f
                if (pt.x in (prop.x - halfW)..(prop.x + halfW) && abs(pt.y - prop.height) <= tol + 0.03f) {
                    prop.height + 0.005f
                } else null
            }
            else -> null
        }
    }

    private fun submitHandContact(
        hand: MutableVec3,
        prop: EquipmentProp,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        if (!isHandOnSupportSurface(hand, prop)) return
        val surfY = if (prop is EquipmentProp.Dumbbell) null else resolveHorizontalContactY(hand, prop, tol = 0.08f)
        if (surfY != null) {
            pool.addContactRing(hand.x, surfY, hand.z, 1f, 0f, 0.052f, 0.052f, 0.88f, cam)
        } else {
            pool.addContactDot(hand.x, hand.y, hand.z, 0.90f, cam)
        }
    }

    private fun clampRingXToSurface(x: Float, surfY: Float, radius: Float, prop: EquipmentProp): Float {
        if (surfY <= 0.02f) return x
        resolveBench(prop)?.let { b ->
            val halfL = (b.length * 0.5f - radius).coerceAtLeast(0f)
            return x.coerceIn(b.x - halfL, b.x + halfL)
        }
        return when (prop) {
            is EquipmentProp.PlyoBox -> {
                val halfW = (prop.width * 0.5f - radius).coerceAtLeast(0f)
                x.coerceIn(prop.x - halfW, prop.x + halfW)
            }
            else -> x
        }
    }

    private fun submitPointFootContact(
        pt: MutableVec3,
        prop: EquipmentProp,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        if (!isFootPointOnSurface(pt, prop)) return
        val surfY = resolveHorizontalContactY(pt, prop)
        if (surfY != null) {
            val r = if (surfY > 0.02f) 0.042f else 0.052f
            val rx = clampRingXToSurface(pt.x, surfY, r, prop)
            pool.addContactRing(rx, surfY, pt.z, 1f, 0f, r, r, 0.86f, cam)
        } else {
            pool.addContactDot(pt.x, pt.y, pt.z, 0.84f, cam)
        }
    }

    private fun submitFlatFootContact(
        heel: MutableVec3,
        toe: MutableVec3,
        prop: EquipmentProp,
        cam: StageCamera3D,
        pool: RenderPool3D
    ) {
        val heelOn = isFootPointOnSurface(heel, prop)
        val toeOn = isFootPointOnSurface(toe, prop)
        if (!heelOn && !toeOn) return
        val heelSurfY = if (heelOn) resolveHorizontalContactY(heel, prop) else null
        val toeSurfY = if (toeOn) resolveHorizontalContactY(toe, prop) else null
        when {
            heelSurfY != null && toeSurfY != null && abs(heelSurfY - toeSurfY) < 0.05f -> {
                val cx = clampRingXToSurface((heel.x + toe.x) * 0.5f, heelSurfY, 0.145f, prop)
                val cz = (heel.z + toe.z) * 0.5f
                val dx = toe.x - heel.x
                val dz = toe.z - heel.z
                val len = hypot(dx, dz).coerceAtLeast(1e-3f)
                pool.addContactRing(cx, heelSurfY, cz, dx / len, dz / len, 0.145f, 0.058f, 0.84f, cam)
            }
            heelSurfY != null -> {
                val r = if (heelSurfY > 0.02f) 0.042f else 0.054f
                val cx = clampRingXToSurface(heel.x, heelSurfY, r, prop)
                pool.addContactRing(cx, heelSurfY, heel.z, 1f, 0f, r, r, 0.84f, cam)
            }
            toeSurfY != null -> {
                val r = if (toeSurfY > 0.02f) 0.042f else 0.054f
                val cx = clampRingXToSurface(toe.x, toeSurfY, r, prop)
                pool.addContactRing(cx, toeSurfY, toe.z, 1f, 0f, r, r, 0.84f, cam)
            }
            else -> {
                if (heelOn) pool.addContactDot(heel.x, heel.y, heel.z, 0.80f, cam)
                if (toeOn) pool.addContactDot(toe.x, toe.y, toe.z, 0.80f, cam)
            }
        }
    }

    private fun drawContactRing3D(
        canvas: StageCanvas,
        prim: Primitive3D,
        shade: Float,
        cam: StageCamera3D,
        pool: RenderPool3D,
        accentArgb: Int = StagePalette.VOLT
    ) {
        val cx = prim.ax; val cy = prim.ay; val cz = prim.az
        val dirX = prim.bx; val dirZ = prim.bz
        val rx = prim.rA; val rz = prim.rB
        val alpha = prim.rC * (0.65f + 0.35f * shade)
        val xs = pool.polyX; val ys = pool.polyY
        val scratch = pool.pA
        val step = (2.0 * PI / SHADOW_SEGMENTS).toFloat()
        for (i in 0 until SHADOW_SEGMENTS) {
            val ang = i * step
            val c = cos(ang) * rx
            val s = sin(ang) * rz
            cam.projectInto(
                cx + c * dirX - s * dirZ,
                cy,
                cz + c * dirZ + s * dirX,
                scratch
            )
            xs[i] = scratch.x
            ys[i] = scratch.y
        }
        canvas.fillPolygon(xs, ys, SHADOW_SEGMENTS, StagePalette.withAlpha(accentArgb, (0.14f * alpha).coerceIn(0f, 0.20f)))
        canvas.strokePolygon(
            xs, ys, SHADOW_SEGMENTS,
            StagePalette.withAlpha(accentArgb, (0.88f * alpha).coerceIn(0f, 0.95f)),
            canvas.dpToPx(1.5f),
            roundJoin = true
        )
    }

    /**
     * Returns true when a foot contact point (heel or toe) actually rests on the floor or a valid
     * prop support surface (PlyoBox top, Bench top, Wall, or MachineRig footrest/pedal).
     */
    internal fun isFootPointOnSurface(
        pt: MutableVec3,
        prop: EquipmentProp,
        tol: Float = 0.09f
    ): Boolean {
        if (pt.y <= tol) return true
        resolveBench(prop)?.let { b ->
            val halfL = b.length * 0.5f + 0.10f
            if (pt.x in (b.x - halfL)..(b.x + halfL) && abs(pt.y - b.height) <= tol + 0.03f) return true
        }
        return when (prop) {
            is EquipmentProp.PlyoBox -> {
                val halfW = prop.width * 0.5f + 0.10f
                pt.x in (prop.x - halfW)..(prop.x + halfW) && abs(pt.y - prop.height) <= tol + 0.03f
            }
            is EquipmentProp.Wall -> abs(pt.x - prop.x) <= 0.16f
            is EquipmentProp.MachineRig -> true
            else -> false
        }
    }

    /**
     * Returns true when a hand contact point rests on the floor or a valid prop support surface
     * (floor Dumbbell, PlyoBox top, Bench, DipBars, MachineRig, or ClimbingRope).
     */
    internal fun isHandOnSupportSurface(
        hand: MutableVec3,
        prop: EquipmentProp,
        tol: Float = 0.08f
    ): Boolean {
        if (hand.y <= tol) return true
        resolveBench(prop)?.let { b ->
            val halfL = b.length * 0.5f + 0.12f
            if (hand.x in (b.x - halfL)..(b.x + halfL) && abs(hand.y - b.height) <= tol + 0.04f) return true
        }
        return when (prop) {
            is EquipmentProp.Dumbbell -> hand.y <= prop.headRadius + tol
            is EquipmentProp.PlyoBox -> {
                val halfW = prop.width * 0.5f + 0.10f
                hand.x in (prop.x - halfW)..(prop.x + halfW) && abs(hand.y - prop.height) <= tol + 0.03f
            }
            is EquipmentProp.DipBars,
            is EquipmentProp.MachineRig,
            is EquipmentProp.ClimbingRope -> true
            else -> false
        }
    }
}
