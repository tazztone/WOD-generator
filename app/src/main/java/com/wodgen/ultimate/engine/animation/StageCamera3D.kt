package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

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

    // Cached world-space eye position and view direction (target -> camera) for exact back-face culling.
    private var eyeX: Float = 0f
    private var eyeY: Float = 0.85f
    private var eyeZ: Float = 4.8f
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

        // Reserve top/bottom chrome breathing room while guaranteeing front-view width fits barbell sleeves.
        val padX = canvasWidth * 0.06f
        val padTop = canvasHeight * 0.14f
        val padBottom = canvasHeight * 0.16f
        val availW = (canvasWidth - padX * 2f).coerceAtLeast(1f)
        val availH = (canvasHeight - padTop - padBottom).coerceAtLeast(1f)

        val effectiveW = maxOf(viewport.width, MIN_WORLD_WIDTH)
        val effectiveH = maxOf(viewport.height, 1.05f)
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

        // Studio key light tracks camera slightly from upper-right for consistent 3D form modeling at any orbit angle.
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

        // Positive yaw orbits camera from +Z (Side) toward +X (Front).
        val rx = dx * cosYaw - dz * sinYaw
        val rz = dx * sinYaw + dz * cosYaw

        // Positive pitch elevates camera slightly above target looking down onto the floor.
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
     * Normalized depth factor in [0f, 1f] (0 = farthest limb, 1 = nearest limb) for smooth depth shading.
     */
    fun depthShade(camZ: Float): Float = ((camZ + 0.48f) / 0.96f).coerceIn(0f, 1f)

    companion object {
        private const val DEG_TO_RAD = (PI / 180.0).toFloat()
        const val DEFAULT_PITCH_DEG = 10f
        const val MIN_PITCH_DEG = 4f
        const val MAX_PITCH_DEG = 28f
        const val MIN_WORLD_WIDTH = 1.56f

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
 * Right side lives at +Z; left side lives at -Z (with 2D FAR_OFFSET stripped so Front view is symmetric).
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

    fun liftFrom(pose: MutableEvaluatedPose, lateral: LateralProfile) {
        val fx = KinematicsEvaluator.FAR_OFFSET_X
        val fy = KinematicsEvaluator.FAR_OFFSET_Y

        val hipZ = lateral.hipHalfWidth
        val shZ = lateral.shoulderHalfWidth
        val stanceZ = lateral.stanceHalfWidth
        val toeZ = stanceZ + lateral.toeOutZ
        val gripZ = lateral.gripHalfWidth

        // Modulate knee tracking and elbow flare by actual joint flexion so locked-out limbs stay aligned.
        val kneeBend = jointFlexionFactor(
            pose.ankle.x, pose.ankle.y,
            pose.knee.x, pose.knee.y,
            pose.hip.x, pose.hip.y
        )
        val straightKneeZ = stanceZ + (hipZ - stanceZ) * 0.494f
        val bentKneeZ = stanceZ + lateral.kneeOutZ
        val kneeZ = straightKneeZ + (bentKneeZ - straightKneeZ) * kneeBend

        val elbowBend = jointFlexionFactor(
            pose.shoulder.x, pose.shoulder.y,
            pose.nearElbow.x, pose.nearElbow.y,
            pose.nearHand.x, pose.nearHand.y
        )
        val straightElbowZ = shZ + (gripZ - shZ) * 0.517f
        val flaredElbowZ = maxOf(shZ + lateral.elbowFlareZ, gripZ * 0.72f)
        val elbowZ = straightElbowZ + (flaredElbowZ - straightElbowZ) * elbowBend

        // Right side (+Z) directly from evaluated near chain.
        rightHeel.set(pose.heel.x, pose.heel.y, stanceZ)
        rightAnkle.set(pose.ankle.x, pose.ankle.y, stanceZ)
        rightToe.set(pose.toe.x, pose.toe.y, toeZ)
        rightKnee.set(pose.knee.x, pose.knee.y, kneeZ)
        rightHip.set(pose.hip.x, pose.hip.y, hipZ)
        rightShoulder.set(pose.shoulder.x, pose.shoulder.y, shZ)
        rightElbow.set(pose.nearElbow.x, pose.nearElbow.y, elbowZ)
        rightHand.set(pose.nearHand.x, pose.nearHand.y, gripZ)

        // Left side (-Z) from far chain with legacy 2D fake-depth shift removed.
        leftHeel.set(pose.farHeel.x - fx, pose.farHeel.y - fy, -stanceZ)
        leftAnkle.set(pose.farAnkle.x - fx, pose.farAnkle.y - fy, -stanceZ)
        leftToe.set(pose.farToe.x - fx, pose.farToe.y - fy, -toeZ)
        leftKnee.set(pose.farKnee.x - fx, pose.farKnee.y - fy, -kneeZ)
        leftHip.set(pose.farHip.x - fx, pose.farHip.y - fy, -hipZ)
        leftShoulder.set(pose.farShoulder.x - fx, pose.farShoulder.y - fy, -shZ)
        leftElbow.set(pose.farElbow.x - fx, pose.farElbow.y - fy, -elbowZ)
        leftHand.set(pose.farHand.x - fx, pose.farHand.y - fy, -gripZ)

        // Midline spine & head at z = 0.
        hipCenter.set(pose.hip.x, pose.hip.y, 0f)
        midSpine.set(pose.midSpine.x, pose.midSpine.y, 0f)
        shoulderCenter.set(pose.shoulder.x, pose.shoulder.y, 0f)
        neckTop.set(pose.neckTop.x, pose.neckTop.y, 0f)
        head.set(pose.head.x, pose.head.y, 0f)

        hasRing = pose.hasRing
        if (pose.hasRing) {
            rightRingAnchor.set(pose.ringAnchor.x, pose.ringAnchor.y, gripZ)
            rightRingStrapEnd.set(pose.ringStrapEnd.x, pose.ringStrapEnd.y, gripZ)
            rightRingCenter.set(pose.ringCenter.x, pose.ringCenter.y, gripZ)
            leftRingAnchor.set(pose.ringAnchor.x, pose.ringAnchor.y, -gripZ)
            leftRingStrapEnd.set(pose.ringStrapEnd.x, pose.ringStrapEnd.y, -gripZ)
            leftRingCenter.set(pose.ringCenter.x, pose.ringCenter.y, -gripZ)
        }

        hasBarbell = pose.hasBarbell
        if (pose.hasBarbell) {
            barbellCenter.set(pose.barbellCenter.x, pose.barbellCenter.y, 0f)
        }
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
}
