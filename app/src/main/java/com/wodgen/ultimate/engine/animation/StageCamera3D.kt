package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin 3D camera + perspective projector for [ExerciseAnimationSpec].
 * Right-handed world space: +X forward (athlete faces right at yaw=0), +Y up (floor y=0), +Z athlete right/near side.
 * Zero per-frame heap allocations when used with [ProjectedPoint3D].
 */
class StageCamera3D {
    private var baseScale: Float = 1f
    private var centerScreenX: Float = 0f
    private var centerScreenY: Float = 0f
    private var targetX: Float = 0f
    private var targetY: Float = 0.85f
    private var camDist: Float = 4.8f

    private var cosYaw: Float = 1f
    private var sinYaw: Float = 0f
    private var cosPitch: Float = 1f
    private var sinPitch: Float = 0f

    // Cached world-space eye position and studio key light for exact back-face culling & shading.
    var eyeX: Float = 0f
        private set
    var eyeY: Float = 0.85f
        private set
    var eyeZ: Float = 4.8f
        private set
    private var lightX: Float = 0.25f
    private var lightY: Float = 0.80f
    private var lightZ: Float = 0.55f

    var yawDeg: Float = 0f
        private set
    var pitchDeg: Float = DEFAULT_PITCH_DEG
        private set

    fun configure(
        viewport: WorldRect,
        canvasWidth: Float,
        canvasHeight: Float,
        yawDeg: Float,
        pitchDeg: Float = DEFAULT_PITCH_DEG
    ) {
        this.yawDeg = normalizeYawDeg(yawDeg)
        this.pitchDeg = clampPitchDeg(pitchDeg)

        val yawRad = this.yawDeg * DEG_TO_RAD
        cosYaw = cos(yawRad)
        sinYaw = sin(yawRad)

        val pitchRad = this.pitchDeg * DEG_TO_RAD
        cosPitch = cos(pitchRad)
        sinPitch = sin(pitchRad)

        val padX = canvasWidth * 0.036f
        val padTop = canvasHeight * 0.11f
        val padBottom = canvasHeight * 0.13f
        val availW = (canvasWidth - padX * 2f).coerceAtLeast(1f)
        val availH = (canvasHeight - padTop - padBottom).coerceAtLeast(1f)

        val effectiveW = maxOf(viewport.width, MIN_WORLD_WIDTH)
        val effectiveH = maxOf(viewport.height, MIN_WORLD_HEIGHT)
        baseScale = min(availW / effectiveW, availH / effectiveH)

        targetX = (viewport.minX + viewport.maxX) * 0.5f
        targetY = (viewport.minY + viewport.maxY) * 0.5f
        camDist = maxOf(effectiveW, effectiveH) * 2.75f

        val camDirX = sinYaw * cosPitch
        val camDirY = sinPitch
        val camDirZ = cosYaw * cosPitch
        eyeX = targetX + camDist * camDirX
        eyeY = targetY + camDist * camDirY
        eyeZ = camDist * camDirZ

        val rawLx = camDirX * 0.55f + 0.25f
        val rawLy = camDirY * 0.35f + 0.85f
        val rawLz = camDirZ * 0.55f + 0.20f
        val lLen = hypot(hypot(rawLx, rawLy), rawLz).coerceAtLeast(1e-4f)
        lightX = rawLx / lLen
        lightY = rawLy / lLen
        lightZ = rawLz / lLen

        centerScreenX = padX + availW * 0.5f
        centerScreenY = padTop + availH * 0.5f
    }

    /**
     * Projects world-space (wx, wy, wz) into screen pixels + camera-space depth into [out] without allocating.
     */
    fun projectInto(wx: Float, wy: Float, wz: Float, out: ProjectedPoint3D) {
        val dx = wx - targetX
        val dy = wy - targetY
        val dz = wz

        val rx = dx * cosYaw - dz * sinYaw
        val rz = dx * sinYaw + dz * cosYaw

        val ry = dy * cosPitch - rz * sinPitch
        val camZ = dy * sinPitch + rz * cosPitch

        val denom = (camDist - camZ).coerceAtLeast(camDist * 0.25f)
        val persp = camDist / denom

        out.x = centerScreenX + rx * baseScale * persp
        out.y = centerScreenY - ry * baseScale * persp
        out.depth = camZ
        out.scale = baseScale * persp
    }

    /**
     * Projects a world-space unit direction (dx, dy, dz) into camera-space (rx, ry, camZ) for orientation cues.
     */
    fun rotateDirectionInto(dx: Float, dy: Float, dz: Float, out: MutableVec3) {
        val rx = dx * cosYaw - dz * sinYaw
        val rz = dx * sinYaw + dz * cosYaw
        val ry = dy * cosPitch - rz * sinPitch
        val camZ = dy * sinPitch + rz * cosPitch
        out.set(rx, ry, camZ)
    }

    /**
     * Exact perspective back-face culling test: returns true if a face centered at (fx, fy, fz)
     * with outward world normal (nx, ny, nz) faces the camera.
     */
    fun isFaceVisible(fx: Float, fy: Float, fz: Float, nx: Float, ny: Float, nz: Float): Boolean {
        return nx * (eyeX - fx) + ny * (eyeY - fy) + nz * (eyeZ - fz) > 0f
    }

    /**
     * Directional studio Lambertian lighting factor in [0.18f, 1f] for a world-space unit normal.
     */
    fun faceLight(nx: Float, ny: Float, nz: Float): Float {
        val ndl = nx * lightX + ny * lightY + nz * lightZ
        return (0.38f + 0.62f * ndl.coerceIn(0f, 1f)).coerceIn(0.18f, 1f)
    }

    /**
     * Studio key-light screen-space direction (unit 2D vector pointing toward the overhead studio key light)
     * for subtle cylindrical limb/head highlight accents.
     */
    fun keyLightScreenInto(out: MutableVec2) {
        val rx = lightX * cosYaw - lightZ * sinYaw
        val rz = lightX * sinYaw + lightZ * cosYaw
        val ry = lightY * cosPitch - rz * sinPitch
        val sx = rx
        val sy = -ry
        val len = hypot(sx, sy).coerceAtLeast(1e-4f)
        out.set(sx / len, sy / len)
    }

    /**
     * Normalized depth factor in [0f, 1f] (0 = farthest limb, 1 = nearest limb) for smooth depth shading.
     */
    fun depthShade(camZ: Float): Float = ((camZ + 0.48f) / 0.96f).coerceIn(0f, 1f)

    companion object {
        private const val DEG_TO_RAD = (PI / 180.0).toFloat()
        const val DEFAULT_PITCH_DEG = 10f
        const val MIN_PITCH_DEG = 4f
        const val MAX_PITCH_DEG = 34f
        const val MIN_WORLD_WIDTH = 1.24f
        const val MIN_WORLD_HEIGHT = 0.72f

        const val PRESET_SIDE_YAW = 0f
        const val PRESET_THREE_QUARTER_YAW = 32f
        const val PRESET_FRONT_YAW = 86f

        fun clampPitchDeg(raw: Float): Float = raw.coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)

        fun normalizeYawDeg(raw: Float): Float {
            var a = raw % 360f
            if (a > 180f) a -= 360f
            if (a <= -180f) a += 360f
            return a
        }

        fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
            return normalizeYawDeg(toDeg - fromDeg)
        }

        fun isNearAngle(currentDeg: Float, targetDeg: Float, toleranceDeg: Float = 8f): Boolean =
            abs(shortestAngleDelta(currentDeg, targetDeg)) <= toleranceDeg

        /**
         * Computes tight, orbit-safe world bounds swept across the full animation cycle
         * (all 21 3D joints, props, and motion path) with a grounded floor margin so
         * low-profile floor specs fill phone viewports cleanly without clipping at any yaw.
         */
        fun autoFitViewport(spec: ExerciseAnimationSpec, sampleCount: Int = 60): WorldRect {
            val pose2D = MutableEvaluatedPose()
            val p3 = MutablePose3D()
            val kbDir3D = MutableVec3()
            val midElbow3D = MutableVec3()
            val midHand3D = MutableVec3()
            val driver2D = MutableVec2()
            val sk = spec.skeleton
            val prop = spec.prop

            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var maxAbsZ = 0f

            fun includePoint(x: Float, y: Float, z: Float, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f) {
                if (x - rx < minX) minX = x - rx
                if (x + rx > maxX) maxX = x + rx
                if (y - ry < minY) minY = y - ry
                if (y + ry > maxY) maxY = y + ry
                val az = abs(z) + rz
                if (az > maxAbsZ) maxAbsZ = az
            }

            fun includeVec(v: MutableVec3, r: Float = 0.045f) {
                includePoint(v.x, v.y, v.z, r, r, r)
            }

            fun sampleAt(t: Float) {
                KinematicsEvaluator.evaluateInto(spec, t, pose2D)
                p3.liftFrom(pose2D, spec.lateral, sk)

                includeVec(p3.rightHeel, 0.04f)
                includeVec(p3.rightAnkle, 0.04f)
                includeVec(p3.rightToe, 0.04f)
                includeVec(p3.rightKnee, sk.kneeRadius)
                includeVec(p3.rightHip, sk.hipDepth)
                includeVec(p3.rightShoulder, sk.chestDepth * 0.85f)
                includeVec(p3.rightElbow, 0.045f)
                includeVec(p3.rightHand, 0.045f)

                includeVec(p3.leftHeel, 0.04f)
                includeVec(p3.leftAnkle, 0.04f)
                includeVec(p3.leftToe, 0.04f)
                includeVec(p3.leftKnee, sk.kneeRadius)
                includeVec(p3.leftHip, sk.hipDepth)
                includeVec(p3.leftShoulder, sk.chestDepth * 0.85f)
                includeVec(p3.leftElbow, 0.045f)
                includeVec(p3.leftHand, 0.045f)

                includeVec(p3.hipCenter, sk.hipDepth)
                includeVec(p3.midSpine, sk.waistDepth)
                includeVec(p3.shoulderCenter, sk.chestDepth)
                includeVec(p3.neckTop, sk.neckRadius)
                includeVec(p3.head, sk.headRadius + 0.015f)

                if (KinematicsEvaluator.readDriverJointInto(spec.motionPathTarget, pose2D, driver2D)) {
                    includePoint(driver2D.x, driver2D.y, 0f, 0.02f, 0.02f, 0f)
                }

                when (prop) {
                    is EquipmentProp.Barbell -> if (p3.hasBarbell) {
                        val plateZ = maxOf(StagePropsRenderer3D.BARBELL_PLATE_Z, spec.lateral.gripHalfWidth + 0.08f)
                        includePoint(
                            p3.barbellCenter.x, p3.barbellCenter.y, p3.barbellCenter.z,
                            rx = 0.06f, ry = prop.plateRadius + 0.01f, rz = plateZ + 0.06f
                        )
                    }
                    is EquipmentProp.Dumbbell -> {
                        val r = prop.headRadius + prop.handleHalfLen * 0.65f
                        when (prop.attachment) {
                            HandAttachment.CENTERED_BOTH -> includePoint(
                                (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                                (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                                (p3.rightHand.z + p3.leftHand.z) * 0.5f, r, r, r
                            )
                            HandAttachment.RIGHT_ONLY -> includeVec(p3.rightHand, r)
                            HandAttachment.LEFT_ONLY -> includeVec(p3.leftHand, r)
                            HandAttachment.BOTH_HANDS -> {
                                includeVec(p3.rightHand, r)
                                includeVec(p3.leftHand, r)
                            }
                        }
                    }
                    is EquipmentProp.Kettlebell -> {
                        val offset = prop.handleHeight + prop.bodyRadius * 0.72f
                        fun includeKb(sh: MutableVec3, el: MutableVec3, ha: MutableVec3, sideSign: Float) {
                            KinematicsEvaluator.computeKettlebellDir3DInto(
                                p3.kbPoseModeA, p3.kbPoseModeB, p3.kbPoseBlend,
                                sh, el, ha, p3.shoulderForward, p3.shoulderRight, sideSign, kbDir3D
                            )
                            includePoint(
                                ha.x + kbDir3D.x * offset,
                                ha.y + kbDir3D.y * offset,
                                ha.z + kbDir3D.z * offset,
                                prop.bodyRadius, prop.bodyRadius, prop.bodyRadius
                            )
                        }
                        when (prop.attachment) {
                            HandAttachment.RIGHT_ONLY ->
                                includeKb(p3.rightShoulder, p3.rightElbow, p3.rightHand, 1f)
                            HandAttachment.LEFT_ONLY ->
                                includeKb(p3.leftShoulder, p3.leftElbow, p3.leftHand, -1f)
                            HandAttachment.BOTH_HANDS -> {
                                includeKb(p3.rightShoulder, p3.rightElbow, p3.rightHand, 1f)
                                includeKb(p3.leftShoulder, p3.leftElbow, p3.leftHand, -1f)
                            }
                            HandAttachment.CENTERED_BOTH -> {
                                midElbow3D.set(
                                    (p3.rightElbow.x + p3.leftElbow.x) * 0.5f,
                                    (p3.rightElbow.y + p3.leftElbow.y) * 0.5f,
                                    (p3.rightElbow.z + p3.leftElbow.z) * 0.5f
                                )
                                midHand3D.set(
                                    (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                                    (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                                    (p3.rightHand.z + p3.leftHand.z) * 0.5f
                                )
                                includeKb(p3.shoulderCenter, midElbow3D, midHand3D, 0f)
                            }
                        }
                    }
                    is EquipmentProp.MedBall -> {
                        val bx = if (p3.hasPropTarget) p3.propTarget.x else (p3.rightHand.x + p3.leftHand.x) * 0.5f
                        val by = if (p3.hasPropTarget) p3.propTarget.y else (p3.rightHand.y + p3.leftHand.y) * 0.5f
                        val bz = if (p3.hasPropTarget) p3.propTarget.z else (p3.rightHand.z + p3.leftHand.z) * 0.5f
                        includePoint(bx, by, bz, prop.radius, prop.radius, prop.radius)
                    }
                    is EquipmentProp.Rings -> if (p3.hasRing) {
                        includeVec(p3.rightRingCenter, prop.ringRadius)
                        includeVec(p3.leftRingCenter, prop.ringRadius)
                    }
                    is EquipmentProp.JumpRope -> {
                        val midX = (p3.rightHand.x + p3.leftHand.x) * 0.5f
                        val midY = (p3.rightHand.y + p3.leftHand.y) * 0.5f
                        includePoint(midX, midY, 0f, rx = prop.arcRadius * 0.90f, ry = prop.arcRadius * 0.95f, rz = 0.35f)
                    }
                    else -> Unit
                }
            }

            for (i in 0 until sampleCount) {
                sampleAt(i / sampleCount.toFloat())
            }
            for (kf in spec.keyframes) {
                sampleAt(if (kf.t >= 0.9999f) 0.9999f else kf.t)
            }

            // Include static environment prop extents without letting tall studio walls dominate low postures.
            fun includeBench(bench: EquipmentProp.Bench) {
                includePoint(bench.x, 0f, 0f, rx = bench.length * 0.5f, ry = 0f, rz = bench.width * 0.5f)
                val inclineRise = if (bench.inclineDeg > 1f) {
                    val rad = bench.inclineDeg * DEG_TO_RAD
                    0.74f * sin(rad)
                } else {
                    0f
                }
                val topY = maxOf(
                    if (bench.hasRack) bench.height + 0.62f else bench.height,
                    bench.height + inclineRise
                )
                includePoint(bench.x, topY, 0f, rx = bench.length * 0.5f, ry = 0f, rz = bench.width * 0.5f)
            }
            fun includeWall(wall: EquipmentProp.Wall) {
                includePoint(wall.x, 0f, 0f, rx = 0.04f, ry = 0f, rz = 0.32f)
                wall.targetY?.let { targetY ->
                    includePoint(wall.x, targetY + 0.08f, 0f, rx = 0.04f, ry = 0f, rz = 0.32f)
                }
            }
            when (prop) {
                is EquipmentProp.PlyoBox -> {
                    includePoint(prop.x, 0f, 0f, rx = prop.width * 0.5f, ry = 0f, rz = prop.depth * 0.5f)
                    includePoint(prop.x, prop.height, 0f, rx = prop.width * 0.5f, ry = 0f, rz = prop.depth * 0.5f)
                }
                is EquipmentProp.PullupBar -> {
                    includePoint(prop.anchor.x, prop.rigBeamY + 0.04f, 0f, rx = 0.08f, ry = 0f, rz = 0.56f)
                }
                is EquipmentProp.Rings -> {
                    val halfSpan = maxOf(spec.lateral.gripHalfWidth + 0.22f, 0.46f)
                    includePoint(prop.anchor.x, prop.rigBeamY + 0.04f, 0f, rx = 0.08f, ry = 0f, rz = halfSpan)
                }
                is EquipmentProp.AbMat -> {
                    includePoint(prop.x, prop.height, 0f, rx = prop.width * 0.5f, ry = 0f, rz = 0.16f)
                }
                is EquipmentProp.DipBars -> {
                    includePoint(prop.x, prop.height, 0f, rx = 0.36f, ry = 0f, rz = prop.halfWidth)
                    includePoint(prop.x, 0f, 0f, rx = 0.36f, ry = 0f, rz = prop.halfWidth)
                }
                is EquipmentProp.Bench -> includeBench(prop)
                is EquipmentProp.Barbell -> prop.bench?.let { includeBench(it) }
                is EquipmentProp.Dumbbell -> prop.bench?.let { includeBench(it) }
                is EquipmentProp.Wall -> includeWall(prop)
                is EquipmentProp.MedBall -> prop.wall?.let { includeWall(it) }
                is EquipmentProp.ClimbingRope -> {
                    includePoint(prop.x, prop.topY, 0f, rx = 0.08f, ry = 0f, rz = 0.48f)
                }
                is EquipmentProp.MachineRig -> {
                    val ax = prop.anchorX
                    when (prop.type) {
                        MachineType.ROWER -> {
                            includePoint(ax - 0.72f, 0f, 0f)
                            includePoint(ax + 1.00f, 0.74f, 0f, rz = 0.24f)
                        }
                        MachineType.BIKE -> {
                            includePoint(ax - 0.45f, 0f, 0f)
                            includePoint(ax + 0.71f, 0.90f, 0f, rz = 0.24f)
                        }
                        MachineType.SKIERG -> {
                            includePoint(ax + 0.10f, 0f, 0f)
                            includePoint(ax + 0.77f, 2.10f, 0f, rz = 0.28f)
                        }
                        MachineType.GHD -> {
                            includePoint(ax - 0.48f, 0f, 0f)
                            includePoint(ax + 0.65f, 0.90f, 0f, rz = 0.24f)
                        }
                        MachineType.SLED, MachineType.SLED_PUSH -> {
                            includePoint(ax - 0.42f, 0f, 0f)
                            includePoint(ax + 0.42f, 0.96f, 0f, rz = 0.24f)
                        }
                    }
                }
                else -> Unit
            }

            // Apply grounded floor margin, headroom, and orbit-safe horizontal margin.
            val fittedMinY = minOf(minY - 0.03f, -0.05f)
            val fittedMaxY = maxOf(maxY + 0.04f, fittedMinY + MIN_WORLD_HEIGHT)
            var fittedMinX = minX - 0.035f
            var fittedMaxX = maxX + 0.035f

            val minWidthForOrbit = maxOf(MIN_WORLD_WIDTH, maxAbsZ * 2f + 0.12f)
            val currentWidth = fittedMaxX - fittedMinX
            if (currentWidth < minWidthForOrbit) {
                val expand = (minWidthForOrbit - currentWidth) * 0.5f
                fittedMinX -= expand
                fittedMaxX += expand
            }

            return WorldRect(
                minX = fittedMinX,
                minY = fittedMinY,
                maxX = fittedMaxX,
                maxY = fittedMaxY
            )
        }
    }
}

/**
 * Reusable screen-space projection result (zero allocation per frame).
 */
class ProjectedPoint3D(
    var x: Float = 0f,
    var y: Float = 0f,
    var depth: Float = 0f,
    var scale: Float = 1f
)

/**
 * Reusable bilateral 3D skeleton lifted from a 2D [MutableEvaluatedPose] + [LateralProfile].
 * Supports independent left/right limbs, frontal-plane abduction, torso twist, body roll, and Z translation.
 */
class MutablePose3D {
    val rightHeel = MutableVec3()
    val rightAnkle = MutableVec3()
    val rightToe = MutableVec3()
    val rightKnee = MutableVec3()
    val rightHip = MutableVec3()
    val rightShoulder = MutableVec3()
    val rightElbow = MutableVec3()
    val rightHand = MutableVec3()

    val leftHeel = MutableVec3()
    val leftAnkle = MutableVec3()
    val leftToe = MutableVec3()
    val leftKnee = MutableVec3()
    val leftHip = MutableVec3()
    val leftShoulder = MutableVec3()
    val leftElbow = MutableVec3()
    val leftHand = MutableVec3()

    val hipCenter = MutableVec3()
    val midSpine = MutableVec3()
    val shoulderCenter = MutableVec3()
    val neckTop = MutableVec3()
    val head = MutableVec3()

    val rightRingAnchor = MutableVec3()
    val rightRingStrapEnd = MutableVec3()
    val rightRingCenter = MutableVec3()
    val leftRingAnchor = MutableVec3()
    val leftRingStrapEnd = MutableVec3()
    val leftRingCenter = MutableVec3()
    var hasRing: Boolean = false

    val barbellCenter = MutableVec3()
    var hasBarbell: Boolean = false

    val propTarget = MutableVec3()
    var hasPropTarget: Boolean = false
    var ropePhaseDeg: Float = 0f
    var dbAxisYawDeg: Float = Float.NaN
    var dbForearmAlign: Float = 0f
    var kbPoseModeA: KettlebellPoseMode = KettlebellPoseMode.PENDULUM
    var kbPoseModeB: KettlebellPoseMode = KettlebellPoseMode.PENDULUM
    var kbPoseBlend: Float = 0f

    // Rotated 3D orientation frames so torso frustums and head visor stay locked to shoulders/hips under roll, twist, and side bend.
    val hipForward = MutableVec3(1f, 0f, 0f)
    val hipRight = MutableVec3(0f, 0f, 1f)
    val midSpineForward = MutableVec3(1f, 0f, 0f)
    val midSpineRight = MutableVec3(0f, 0f, 1f)
    val shoulderForward = MutableVec3(1f, 0f, 0f)
    val shoulderRight = MutableVec3(0f, 0f, 1f)
    val headForward = MutableVec3(1f, 0f, 0f)
    val headRight = MutableVec3(0f, 0f, 1f)
    val headUp = MutableVec3(0f, 1f, 0f)

    fun liftFrom(pose: MutableEvaluatedPose, lateral: LateralProfile, skeleton: Skeleton = DEFAULT_SKELETON) {
        val hipZ = lateral.hipHalfWidth
        val shZ = lateral.shoulderHalfWidth
        val abd = pose.lateralAbduction
        val stanceZ = lateral.stanceHalfWidth + abd * 0.24f
        val toeZ = stanceZ + lateral.toeOutZ
        val gripZ = lateral.gripHalfWidth + abd * 0.30f
        val zShift = pose.lateralOffsetZ

        // Modulate knee tracking and elbow flare independently per side by actual joint flexion.
        val rightKneeBend = jointFlexionFactor(
            pose.ankle.x, pose.ankle.y,
            pose.knee.x, pose.knee.y,
            pose.hip.x, pose.hip.y
        )
        val leftKneeBend = jointFlexionFactor(
            pose.farAnkle.x, pose.farAnkle.y,
            pose.farKnee.x, pose.farKnee.y,
            pose.farHip.x, pose.farHip.y
        )
        val straightKneeZ = stanceZ + (hipZ - stanceZ) * 0.494f
        val bentKneeZ = stanceZ + lateral.kneeOutZ
        val rightKneeZ = straightKneeZ + (bentKneeZ - straightKneeZ) * rightKneeBend
        val leftKneeZ = straightKneeZ + (bentKneeZ - straightKneeZ) * leftKneeBend

        val rightElbowBend = jointFlexionFactor(
            pose.shoulder.x, pose.shoulder.y,
            pose.nearElbow.x, pose.nearElbow.y,
            pose.nearHand.x, pose.nearHand.y
        )
        val leftElbowBend = jointFlexionFactor(
            pose.farShoulder.x, pose.farShoulder.y,
            pose.farElbow.x, pose.farElbow.y,
            pose.farHand.x, pose.farHand.y
        )
        val straightElbowZ = shZ + (gripZ - shZ) * 0.517f
        val flaredElbowZ = maxOf(shZ + lateral.elbowFlareZ, gripZ * 0.72f)
        val rightElbowZ = straightElbowZ + (flaredElbowZ - straightElbowZ) * rightElbowBend
        val leftElbowZ = straightElbowZ + (flaredElbowZ - straightElbowZ) * leftElbowBend

        // Right side (+Z) from near chain + optional cross-midline hand offset.
        rightHeel.set(pose.heel.x, pose.heel.y, stanceZ)
        rightAnkle.set(pose.ankle.x, pose.ankle.y, stanceZ)
        rightToe.set(pose.toe.x, pose.toe.y, toeZ)
        rightKnee.set(pose.knee.x, pose.knee.y, rightKneeZ)
        rightHip.set(pose.hip.x, pose.hip.y, hipZ)
        rightShoulder.set(pose.shoulder.x, pose.shoulder.y, shZ)
        rightElbow.set(pose.nearElbow.x, pose.nearElbow.y, rightElbowZ + pose.nearHandZOffset * 0.45f)
        rightHand.set(pose.nearHand.x, pose.nearHand.y, gripZ + pose.nearHandZOffset)

        // Left side (-Z) directly from independent far chain + optional cross-midline hand/foot offset.
        val farFootZ = pose.farFootZOffset
        leftHeel.set(pose.farHeel.x, pose.farHeel.y, -stanceZ + farFootZ)
        leftAnkle.set(pose.farAnkle.x, pose.farAnkle.y, -stanceZ + farFootZ)
        leftToe.set(pose.farToe.x, pose.farToe.y, -toeZ + farFootZ)
        leftKnee.set(pose.farKnee.x, pose.farKnee.y, -leftKneeZ + farFootZ * 0.62f)
        leftHip.set(pose.farHip.x, pose.farHip.y, -hipZ)
        leftShoulder.set(pose.farShoulder.x, pose.farShoulder.y, -shZ)
        leftElbow.set(pose.farElbow.x, pose.farElbow.y, -leftElbowZ + pose.farHandZOffset * 0.45f)
        leftHand.set(pose.farHand.x, pose.farHand.y, -gripZ + pose.farHandZOffset)

        // Preserve exact 3D anatomical limb lengths when lateral flare/abduction/cross-midline Z offsets are active.
        constrainTwoBone3D(rightHip, rightKnee, rightAnkle, skeleton.thigh, skeleton.shin)
        constrainTwoBone3D(leftHip, leftKnee, leftAnkle, skeleton.thigh, skeleton.shin)
        constrainTwoBone3D(rightShoulder, rightElbow, rightHand, skeleton.upperArm, skeleton.forearm)
        constrainTwoBone3D(leftShoulder, leftElbow, leftHand, skeleton.upperArm, skeleton.forearm)

        // Optional true 3D frontal-plane arm abduction around each shoulder's X axis (preserves exact humerus/forearm lengths).
        if (abs(pose.armAbductionDeg) > 0.05f) {
            val abdRad = pose.armAbductionDeg * (PI / 180.0).toFloat()
            val ca = cos(abdRad)
            val sa = sin(abdRad)
            // Right arm (+Z): rotate by -abdRad around X so downward (-Y) sweeps outward (+Z) and up.
            rotateAroundShoulderX(rightElbow, rightShoulder, ca, -sa)
            rotateAroundShoulderX(rightHand, rightShoulder, ca, -sa)
            // Left arm (-Z): rotate by +abdRad around X so downward (-Y) sweeps outward (-Z) and up.
            rotateAroundShoulderX(leftElbow, leftShoulder, ca, sa)
            rotateAroundShoulderX(leftHand, leftShoulder, ca, sa)
        }

        // Midline spine & head at z = 0.
        hipCenter.set(pose.hip.x, pose.hip.y, 0f)
        midSpine.set(pose.midSpine.x, pose.midSpine.y, 0f)
        shoulderCenter.set(pose.shoulder.x, pose.shoulder.y, 0f)
        neckTop.set(pose.neckTop.x, pose.neckTop.y, 0f)
        head.set(pose.head.x, pose.head.y, 0f)

        // Initialize un-rotated sagittal local frames for torso rings & head visor.
        val fwdSign = if (pose.invertedFacingForward) -1f else 1f
        setSagittalForward(hipCenter, midSpine, hipForward, fwdSign)
        hipRight.set(0f, 0f, 1f)
        setSagittalForward(midSpine, shoulderCenter, shoulderForward, fwdSign)
        midSpineForward.set(
            (hipForward.x + shoulderForward.x) * 0.5f,
            (hipForward.y + shoulderForward.y) * 0.5f,
            0f
        )
        normalizeDir(midSpineForward)
        midSpineRight.set(0f, 0f, 1f)
        shoulderRight.set(0f, 0f, 1f)

        val hdx = head.x - neckTop.x
        val hdy = head.y - neckTop.y
        val hLen = hypot(hdx, hdy).coerceAtLeast(1e-3f)
        headUp.set(hdx / hLen, hdy / hLen, 0f)
        headForward.set((hdy / hLen) * fwdSign, (-hdx / hLen) * fwdSign, 0f)
        headRight.set(0f, 0f, 1f)

        // Optional lower-body frontal-plane leg sweep around hip X axis (e.g., supine windshield wipers).
        if (abs(pose.legSweepZDeg) > 0.05f) {
            val sweepRad = pose.legSweepZDeg * (PI / 180.0).toFloat()
            val cs = cos(sweepRad)
            val ss = sin(sweepRad)
            val py = hipCenter.y
            rollYZAround(rightHeel, py, cs, ss)
            rollYZAround(rightAnkle, py, cs, ss)
            rollYZAround(rightToe, py, cs, ss)
            rollYZAround(rightKnee, py, cs, ss)
            rollYZAround(rightHip, py, cs, ss)
            rollYZAround(leftHeel, py, cs, ss)
            rollYZAround(leftAnkle, py, cs, ss)
            rollYZAround(leftToe, py, cs, ss)
            rollYZAround(leftKnee, py, cs, ss)
            rollYZAround(leftHip, py, cs, ss)
            rollDirYZ(hipForward, cs, ss)
            rollDirYZ(hipRight, cs, ss)
        }

        // Optional frontal-plane upper-body lateral bend around hip X axis (e.g., dumbbell side bend).
        if (abs(pose.lateralBendDeg) > 0.05f) {
            val bendRad = pose.lateralBendDeg * (PI / 180.0).toFloat()
            val cb = cos(bendRad)
            val sb = sin(bendRad)
            val halfRad = bendRad * 0.5f
            val ch = cos(halfRad)
            val sh = sin(halfRad)
            val py = hipCenter.y
            rollYZAround(midSpine, py, ch, sh)
            rollYZAround(shoulderCenter, py, cb, sb)
            rollYZAround(neckTop, py, cb, sb)
            rollYZAround(head, py, cb, sb)
            rollYZAround(rightShoulder, py, cb, sb)
            rollYZAround(leftShoulder, py, cb, sb)
            rollYZAround(rightElbow, py, cb, sb)
            rollYZAround(leftElbow, py, cb, sb)
            rollYZAround(rightHand, py, cb, sb)
            rollYZAround(leftHand, py, cb, sb)

            rollDirYZ(midSpineForward, ch, sh)
            rollDirYZ(midSpineRight, ch, sh)
            rollDirYZ(shoulderForward, cb, sb)
            rollDirYZ(shoulderRight, cb, sb)
            rollDirYZ(headForward, cb, sb)
            rollDirYZ(headRight, cb, sb)
            rollDirYZ(headUp, cb, sb)
        }

        // Optional torso twist around spine axis (rotates upper body shoulders, arms, chest frame & head visor).
        if (abs(pose.torsoTwistDeg) > 0.05f) {
            val twistRad = pose.torsoTwistDeg * (PI / 180.0).toFloat()
            val ct = cos(twistRad)
            val st = sin(twistRad)
            val halfRad = twistRad * 0.45f
            val ch = cos(halfRad)
            val sh = sin(halfRad)
            val px = shoulderCenter.x
            rotateXZAround(rightShoulder, px, ct, st)
            rotateXZAround(leftShoulder, px, ct, st)
            rotateXZAround(rightElbow, px, ct, st)
            rotateXZAround(leftElbow, px, ct, st)
            rotateXZAround(rightHand, px, ct, st)
            rotateXZAround(leftHand, px, ct, st)

            rotateDirXZ(midSpineForward, ch, sh)
            rotateDirXZ(midSpineRight, ch, sh)
            rotateDirXZ(shoulderForward, ct, st)
            rotateDirXZ(shoulderRight, ct, st)
            rotateDirXZ(headForward, ct, st)
            rotateDirXZ(headRight, ct, st)
        }

        // Optional 3D body roll around the spine's longitudinal X-Y axis centered on hipCenter (e.g., side plank, Copenhagen plank).
        if (abs(pose.bodyRollDeg) > 0.05f) {
            val rollRad = pose.bodyRollDeg * (PI / 180.0).toFloat()
            val cr = cos(rollRad)
            val sr = sin(rollRad)
            val px = hipCenter.x
            val py = hipCenter.y
            val sdx = shoulderCenter.x - px
            val sdy = shoulderCenter.y - py
            val sLen = hypot(sdx, sdy)
            val ux = if (sLen > 1e-3f) sdx / sLen else 1f
            val uy = if (sLen > 1e-3f) sdy / sLen else 0f

            rollAroundAxisXY(rightHeel, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightAnkle, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightToe, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightKnee, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightHip, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightShoulder, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightElbow, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(rightHand, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftHeel, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftAnkle, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftToe, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftKnee, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftHip, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftShoulder, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftElbow, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(leftHand, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(hipCenter, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(midSpine, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(shoulderCenter, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(neckTop, px, py, ux, uy, cr, sr)
            rollAroundAxisXY(head, px, py, ux, uy, cr, sr)

            rollDirAroundAxisXY(hipForward, ux, uy, cr, sr)
            rollDirAroundAxisXY(hipRight, ux, uy, cr, sr)
            rollDirAroundAxisXY(midSpineForward, ux, uy, cr, sr)
            rollDirAroundAxisXY(midSpineRight, ux, uy, cr, sr)
            rollDirAroundAxisXY(shoulderForward, ux, uy, cr, sr)
            rollDirAroundAxisXY(shoulderRight, ux, uy, cr, sr)
            rollDirAroundAxisXY(headForward, ux, uy, cr, sr)
            rollDirAroundAxisXY(headRight, ux, uy, cr, sr)
            rollDirAroundAxisXY(headUp, ux, uy, cr, sr)

            // Stack the bottom supporting forearm directly beneath the bottom shoulder on the floor.
            if (abs(pose.bodyRollDeg) > 45f && Contact.HANDS_PINNED in pose.activeContacts) {
                val bottomIsLeft = pose.bodyRollDeg < 0f
                val sh = if (bottomIsLeft) leftShoulder else rightShoulder
                val el = if (bottomIsLeft) leftElbow else rightElbow
                val ha = if (bottomIsLeft) leftHand else rightHand
                val upperLen = hypot(hypot(el.x - sh.x, el.y - sh.y), el.z - sh.z).coerceIn(0.24f, 0.34f)
                val foreLen = hypot(hypot(ha.x - el.x, ha.y - el.y), ha.z - el.z).coerceIn(0.22f, 0.32f)
                val fwdSign = if (shoulderForward.z >= 0f) 1f else -1f
                val targetElY = (sh.y - upperLen).coerceAtLeast(0.025f)
                val dy = targetElY - sh.y
                val dz = sqrt((upperLen * upperLen - dy * dy).coerceAtLeast(0f)) * fwdSign
                el.set(sh.x, targetElY, sh.z + dz)
                ha.set(el.x, targetElY, el.z + foreLen * fwdSign)
            }
        }

        // Apply optional world Z lateral shift (e.g., lateral hops).
        if (abs(zShift) > 1e-4f) {
            shiftAllZ(zShift)
        }

        hasRing = pose.hasRing
        if (pose.hasRing) {
            rightRingAnchor.set(pose.ringAnchor.x, pose.ringAnchor.y, gripZ + zShift)
            rightRingStrapEnd.set(pose.ringStrapEnd.x, pose.ringStrapEnd.y, gripZ + zShift)
            rightRingCenter.set(pose.ringCenter.x, pose.ringCenter.y, gripZ + zShift)
            leftRingAnchor.set(pose.ringAnchor.x, pose.ringAnchor.y, -gripZ + zShift)
            leftRingStrapEnd.set(pose.ringStrapEnd.x, pose.ringStrapEnd.y, -gripZ + zShift)
            leftRingCenter.set(pose.ringCenter.x, pose.ringCenter.y, -gripZ + zShift)
        }

        hasBarbell = pose.hasBarbell
        if (pose.hasBarbell) {
            barbellCenter.set(pose.barbellCenter.x, pose.barbellCenter.y, zShift)
        }

        hasPropTarget = pose.hasPropTarget
        if (pose.hasPropTarget) {
            propTarget.set(pose.propTarget.x, pose.propTarget.y, zShift)
        }
        ropePhaseDeg = pose.ropePhaseDeg
        dbAxisYawDeg = pose.dbAxisYawDeg
        dbForearmAlign = pose.dbForearmAlign
        kbPoseModeA = pose.kbPoseModeA
        kbPoseModeB = pose.kbPoseModeB
        kbPoseBlend = pose.kbPoseBlend
    }

    /**
     * Lowest vertical Y coordinate (meters) across all 21 lifted 3D body joints & head bottom.
     * Catches true 3D floor penetration during rolled poses (side plank, Copenhagen plank, wipers).
     */
    fun minJointY3D(headRadius: Float): Float {
        return minOf(
            minOf(rightHeel.y, rightAnkle.y, rightToe.y, rightKnee.y, rightHip.y),
            minOf(leftHeel.y, leftAnkle.y, leftToe.y, leftKnee.y, leftHip.y),
            minOf(rightShoulder.y, rightElbow.y, rightHand.y, leftShoulder.y, leftElbow.y, leftHand.y),
            minOf(hipCenter.y, midSpine.y, shoulderCenter.y, neckTop.y, head.y - headRadius)
        )
    }

    private fun setSagittalForward(a: MutableVec3, b: MutableVec3, out: MutableVec3, sign: Float = 1f) {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(1e-3f)
        out.set((dy / len) * sign, (-dx / len) * sign, 0f)
    }

    /**
     * Projects [mid] onto the exact 3D circle of points at distance [l1] from [root] and [l2] from [end],
     * preserving the desired 3D flare/bend pole direction while eliminating lateral Z bone stretching.
     */
    private fun constrainTwoBone3D(
        root: MutableVec3,
        mid: MutableVec3,
        end: MutableVec3,
        l1: Float,
        l2: Float
    ) {
        val dx = end.x - root.x
        val dy = end.y - root.y
        val dz = end.z - root.z
        val rawD = hypot(hypot(dx, dy), dz)
        if (rawD < 1e-4f) return
        val ux = dx / rawD
        val uy = dy / rawD
        val uz = dz / rawD

        val maxD = (l1 + l2) * 0.999f
        val minD = (abs(l1 - l2) * 1.005f).coerceAtLeast(1e-3f)
        if (rawD >= maxD) {
            val ratio = l1 / (l1 + l2)
            mid.set(root.x + dx * ratio, root.y + dy * ratio, root.z + dz * ratio)
            return
        }
        val d = rawD.coerceAtLeast(minD)
        val a = (l1 * l1 + d * d - l2 * l2) / (2f * d)
        val h = sqrt((l1 * l1 - a * a).coerceAtLeast(0f))
        val cx = root.x + ux * a
        val cy = root.y + uy * a
        val cz = root.z + uz * a

        val rx = mid.x - cx
        val ry = mid.y - cy
        val rz = mid.z - cz
        val dot = rx * ux + ry * uy + rz * uz
        val px = rx - ux * dot
        val py = ry - uy * dot
        val pz = rz - uz * dot
        val pLen = hypot(hypot(px, py), pz)
        if (pLen > 1e-4f) {
            val scale = h / pLen
            mid.set(cx + px * scale, cy + py * scale, cz + pz * scale)
        } else {
            mid.set(cx, cy, cz)
        }
    }

    private fun normalizeDir(v: MutableVec3) {
        val len = hypot(hypot(v.x, v.y), v.z).coerceAtLeast(1e-4f)
        v.set(v.x / len, v.y / len, v.z / len)
    }

    private fun rotateXZAround(v: MutableVec3, pivotX: Float, c: Float, s: Float) {
        val dx = v.x - pivotX
        val dz = v.z
        v.x = pivotX + dx * c - dz * s
        v.z = dx * s + dz * c
    }

    private fun rotateDirXZ(v: MutableVec3, c: Float, s: Float) {
        val x = v.x
        val z = v.z
        v.x = x * c - z * s
        v.z = x * s + z * c
    }

    private fun rollAroundAxisXY(
        v: MutableVec3,
        pivotX: Float,
        pivotY: Float,
        ux: Float,
        uy: Float,
        c: Float,
        s: Float
    ) {
        val nx = -uy
        val ny = ux
        val rx = v.x - pivotX
        val ry = v.y - pivotY
        val along = rx * ux + ry * uy
        val dn = rx * nx + ry * ny
        val dz = v.z
        val newN = dn * c - dz * s
        val newZ = dn * s + dz * c
        v.x = pivotX + along * ux + newN * nx
        v.y = pivotY + along * uy + newN * ny
        v.z = newZ
    }

    private fun rollDirAroundAxisXY(v: MutableVec3, ux: Float, uy: Float, c: Float, s: Float) {
        val nx = -uy
        val ny = ux
        val along = v.x * ux + v.y * uy
        val dn = v.x * nx + v.y * ny
        val dz = v.z
        val newN = dn * c - dz * s
        val newZ = dn * s + dz * c
        v.x = along * ux + newN * nx
        v.y = along * uy + newN * ny
        v.z = newZ
    }

    private fun rollYZAround(v: MutableVec3, pivotY: Float, c: Float, s: Float) {
        val dy = v.y - pivotY
        val dz = v.z
        v.y = pivotY + dy * c - dz * s
        v.z = dy * s + dz * c
    }

    private fun rotateAroundShoulderX(v: MutableVec3, pivot: MutableVec3, c: Float, s: Float) {
        val dy = v.y - pivot.y
        val dz = v.z - pivot.z
        v.y = pivot.y + dy * c - dz * s
        v.z = pivot.z + dy * s + dz * c
    }

    private fun rollDirYZ(v: MutableVec3, c: Float, s: Float) {
        val y = v.y
        val z = v.z
        v.y = y * c - z * s
        v.z = y * s + z * c
    }

    private fun shiftAllZ(dz: Float) {
        rightHeel.z += dz; rightAnkle.z += dz; rightToe.z += dz; rightKnee.z += dz
        rightHip.z += dz; rightShoulder.z += dz; rightElbow.z += dz; rightHand.z += dz
        leftHeel.z += dz; leftAnkle.z += dz; leftToe.z += dz; leftKnee.z += dz
        leftHip.z += dz; leftShoulder.z += dz; leftElbow.z += dz; leftHand.z += dz
        hipCenter.z += dz; midSpine.z += dz; shoulderCenter.z += dz; neckTop.z += dz; head.z += dz
    }

    private fun jointFlexionFactor(
        ax: Float, ay: Float,
        bx: Float, by: Float,
        cx: Float, cy: Float
    ): Float {
        val v1x = bx - ax
        val v1y = by - ay
        val v2x = cx - bx
        val v2y = cy - by
        val len1 = hypot(v1x, v1y)
        val len2 = hypot(v2x, v2y)
        if (len1 < 1e-4f || len2 < 1e-4f) return 0f
        val dot = ((v1x * v2x + v1y * v2y) / (len1 * len2)).coerceIn(-1f, 1f)
        return ((1f - dot) / 0.25f).coerceIn(0f, 1f)
    }

    companion object {
        private val DEFAULT_SKELETON = Skeleton()
    }
}
