package com.wodgen.ultimate.engine.animation

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin biomechanical collision, floor-clearance, bar-path, and continuity auditor.
 * Enforces physical realism across all existing and future [ExerciseAnimationSpec]s using the
 * exact body envelope radii from [Skeleton] so rendering and collision tests share one source of truth.
 */
object AnimationAudit {

    data class CollisionFinding(
        val exerciseId: String,
        val t: Float,
        val part: String,
        val penetrationMeters: Float,
        val detail: String
    )

    data class AuditSummary(
        val exerciseId: String,
        val minBodyClearanceMeters: Float,
        val minFloorY: Float,
        val barMinX: Float,
        val barMaxX: Float,
        val maxFrameJumpMeters: Float,
        val findings: List<CollisionFinding>
    ) {
        val barSwingMeters: Float get() = if (barMaxX >= barMinX) barMaxX - barMinX else 0f
        val isClean: Boolean get() = findings.isEmpty()
    }

    // Allowable contact/clothing grazing tolerance (8 mm) before flagging an interior body penetration.
    private const val CONTACT_GRAZE_TOL = 0.008f
    private const val FLOOR_TOL = -0.018f

    /**
     * Audits a single [spec] across [sampleCount] evenly spaced cycle frames for:
     * 1. Barbell shaft vs head, neck, upper torso, lower torso, thighs, knees, and shins.
     * 2. 3D Dumbbell / Kettlebell vs head, neck, torso, and knees/thighs/shins.
     * 3. Floor penetration (all joints, head top/bottom, barbell plates, dumbbells, kettlebells).
     * 4. Frame-to-frame joint continuity (catches 270° angle-wrap pops or IK flips).
     */
    fun auditSpec(spec: ExerciseAnimationSpec, sampleCount: Int = 120): AuditSummary {
        val findings = mutableListOf<CollisionFinding>()
        val poseBuf = MutableEvaluatedPose()
        val pose3D = MutablePose3D()
        val kbDir3D = MutableVec3()
        val midElbow3D = MutableVec3()
        val midHand3D = MutableVec3()
        val sk = spec.skeleton
        val prop = spec.prop

        var minClearance = Float.POSITIVE_INFINITY
        var minFloorY = Float.POSITIVE_INFINITY
        var barMinX = Float.POSITIVE_INFINITY
        var barMaxX = Float.NEGATIVE_INFINITY
        var maxJump = 0f

        var prevHipX = 0f; var prevHipY = 0f
        var prevHandX = 0f; var prevHandY = 0f
        var prevElbowX = 0f; var prevElbowY = 0f
        var prevFarHandX = 0f; var prevFarHandY = 0f
        var prevFarElbowX = 0f; var prevFarElbowY = 0f
        var prevKneeX = 0f; var prevKneeY = 0f
        var prevFarKneeX = 0f; var prevFarKneeY = 0f
        var prevAnkleX = 0f; var prevAnkleY = 0f
        var prevFarAnkleX = 0f; var prevFarAnkleY = 0f
        var hasPrev = false

        for (i in 0..sampleCount) {
            val t = i / sampleCount.toFloat()
            KinematicsEvaluator.evaluateInto(spec, t, poseBuf)
            pose3D.liftFrom(poseBuf, spec.lateral, spec.skeleton)

            // Full-body continuity check across hip, both arms, and both legs (skip wrap seam checked by loop closure).
            if (hasPrev && i < sampleCount) {
                val jumpHip = hypot(poseBuf.hip.x - prevHipX, poseBuf.hip.y - prevHipY)
                val jumpHand = hypot(poseBuf.nearHand.x - prevHandX, poseBuf.nearHand.y - prevHandY)
                val jumpElbow = hypot(poseBuf.nearElbow.x - prevElbowX, poseBuf.nearElbow.y - prevElbowY)
                val jumpFarHand = hypot(poseBuf.farHand.x - prevFarHandX, poseBuf.farHand.y - prevFarHandY)
                val jumpFarElbow = hypot(poseBuf.farElbow.x - prevFarElbowX, poseBuf.farElbow.y - prevFarElbowY)
                val jumpKnee = hypot(poseBuf.knee.x - prevKneeX, poseBuf.knee.y - prevKneeY)
                val jumpFarKnee = hypot(poseBuf.farKnee.x - prevFarKneeX, poseBuf.farKnee.y - prevFarKneeY)
                val jumpAnkle = hypot(poseBuf.ankle.x - prevAnkleX, poseBuf.ankle.y - prevAnkleY)
                val jumpFarAnkle = hypot(poseBuf.farAnkle.x - prevFarAnkleX, poseBuf.farAnkle.y - prevFarAnkleY)
                val frameMax = maxOf(
                    maxOf(jumpHip, jumpHand, jumpElbow),
                    maxOf(jumpFarHand, jumpFarElbow, jumpKnee),
                    maxOf(jumpFarKnee, jumpAnkle, jumpFarAnkle)
                )
                if (frameMax > maxJump) maxJump = frameMax
                if (frameMax > 0.24f) {
                    findings += CollisionFinding(
                        spec.exerciseId, t, "continuity", frameMax,
                        "Discontinuous frame jump (${fmt(frameMax)}m) between samples"
                    )
                }
            }
            prevHipX = poseBuf.hip.x; prevHipY = poseBuf.hip.y
            prevHandX = poseBuf.nearHand.x; prevHandY = poseBuf.nearHand.y
            prevElbowX = poseBuf.nearElbow.x; prevElbowY = poseBuf.nearElbow.y
            prevFarHandX = poseBuf.farHand.x; prevFarHandY = poseBuf.farHand.y
            prevFarElbowX = poseBuf.farElbow.x; prevFarElbowY = poseBuf.farElbow.y
            prevKneeX = poseBuf.knee.x; prevKneeY = poseBuf.knee.y
            prevFarKneeX = poseBuf.farKnee.x; prevFarKneeY = poseBuf.farKnee.y
            prevAnkleX = poseBuf.ankle.x; prevAnkleY = poseBuf.ankle.y
            prevFarAnkleX = poseBuf.farAnkle.x; prevFarAnkleY = poseBuf.farAnkle.y
            hasPrev = true

            // True 3D floor clearance across all 21 lifted joints & head (catches rolled poses like side plank).
            val jointMinY = pose3D.minJointY3D(sk.headRadius)
            if (jointMinY < minFloorY) minFloorY = jointMinY
            if (jointMinY < FLOOR_TOL) {
                findings += CollisionFinding(
                    spec.exerciseId, t, "floor_body", -jointMinY,
                    "Body dips below floor in 3D (y=${fmt(jointMinY)}m)"
                )
            }

            // PlyoBox 3D solid-volume clearance for both feet (near & far heels/toes).
            if (prop is EquipmentProp.PlyoBox) {
                val x0 = prop.x - prop.width * 0.5f + 0.015f
                val x1 = prop.x + prop.width * 0.5f - 0.015f
                val zHalf = prop.depth * 0.5f - 0.015f
                val topLimit = prop.height - 0.015f
                val feetChecks = listOf(
                    "near_heel" to pose3D.rightHeel,
                    "near_toe" to pose3D.rightToe,
                    "far_heel" to pose3D.leftHeel,
                    "far_toe" to pose3D.leftToe
                )
                for ((label, pt) in feetChecks) {
                    if (pt.x in x0..x1 && pt.y < topLimit && abs(pt.z) <= zHalf) {
                        val pen = minOf(topLimit - pt.y, min(pt.x - x0, x1 - pt.x), zHalf - abs(pt.z))
                        if (-pen < minClearance) minClearance = -pen
                        findings += CollisionFinding(
                            spec.exerciseId, t, "plyobox_$label", pen,
                            "Foot $label (${fmt(pt.x)}, ${fmt(pt.y)}, ${fmt(pt.z)}) clips inside PlyoBox"
                        )
                    }
                }
            }

            // Barbell shaft vs body & floor.
            if (prop is EquipmentProp.Barbell && poseBuf.hasBarbell) {
                val bx = poseBuf.barbellCenter.x
                val by = poseBuf.barbellCenter.y
                if (bx < barMinX) barMinX = bx
                if (bx > barMaxX) barMaxX = bx

                val plateBottomY = by - prop.plateRadius
                if (plateBottomY < minFloorY) minFloorY = plateBottomY
                if (plateBottomY < FLOOR_TOL) {
                    findings += CollisionFinding(
                        spec.exerciseId, t, "floor_barbell", -plateBottomY,
                        "Barbell plate dips below floor (bottom y=${fmt(plateBottomY)}m)"
                    )
                }

                val shaftR = prop.shaftRadius
                val checks = listOf(
                    "head" to (hypot(bx - poseBuf.head.x, by - poseBuf.head.y) - (sk.headRadius + shaftR)),
                    "neck" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.shoulder.x, poseBuf.shoulder.y, sk.neckRadius,
                        poseBuf.neckTop.x, poseBuf.neckTop.y, sk.neckRadius
                    ) - shaftR),
                    "upper_torso" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.midSpine.x, poseBuf.midSpine.y, sk.waistDepth,
                        poseBuf.shoulder.x, poseBuf.shoulder.y, sk.chestDepth
                    ) - shaftR),
                    "lower_torso" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.hip.x, poseBuf.hip.y, sk.hipDepth,
                        poseBuf.midSpine.x, poseBuf.midSpine.y, sk.waistDepth
                    ) - shaftR),
                    "near_thigh" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.hip.x, poseBuf.hip.y, sk.thighTopRadius,
                        poseBuf.knee.x, poseBuf.knee.y, sk.kneeRadius
                    ) - shaftR),
                    "near_shin" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.knee.x, poseBuf.knee.y, sk.kneeRadius,
                        poseBuf.ankle.x, poseBuf.ankle.y, sk.ankleRadius
                    ) - shaftR),
                    "far_thigh" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.farHip.x, poseBuf.farHip.y, sk.thighTopRadius,
                        poseBuf.farKnee.x, poseBuf.farKnee.y, sk.kneeRadius
                    ) - shaftR),
                    "far_shin" to (distToTaperedCapsule2D(
                        bx, by,
                        poseBuf.farKnee.x, poseBuf.farKnee.y, sk.kneeRadius,
                        poseBuf.farAnkle.x, poseBuf.farAnkle.y, sk.ankleRadius
                    ) - shaftR)
                )
                for ((part, clearance) in checks) {
                    if (clearance < minClearance) minClearance = clearance
                    if (clearance < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "barbell_$part", -clearance,
                            "Barbell (${fmt(bx)}, ${fmt(by)}) penetrates $part by ${fmt(-clearance)}m"
                        )
                    }
                }
            }

            // 3D Dumbbell clearance vs torso, head, and knees/thighs + floor.
            if (prop is EquipmentProp.Dumbbell) {
                val effectiveBottom = if (prop.orientation == DumbbellOrientation.VERTICAL_GOBLET) {
                    prop.handleHalfLen * 1.15f + prop.headRadius
                } else {
                    prop.headRadius
                }
                val dbHands = resolveDumbbellCenters3D(pose3D, spec.lateral, prop)
                for ((label, pt) in dbHands) {
                    val bottomY = pt.y - effectiveBottom
                    if (bottomY < minFloorY) minFloorY = bottomY
                    if (bottomY < FLOOR_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "floor_db_$label", -bottomY,
                            "Dumbbell $label dips below floor (y=${fmt(bottomY)}m)"
                        )
                    }
                    val dbR = prop.headRadius * 0.72f
                    val torsoClear = distToTorso3D(pt, pose3D, sk, spec.lateral) - dbR
                    val headClear = dist3D(pt, pose3D.head) - (sk.headRadius + dbR)
                    val rKneeClear = distToCapsule3D(pt, pose3D.rightHip, pose3D.rightKnee, sk.thighTopRadius, sk.kneeRadius) - dbR
                    val rShinClear = distToCapsule3D(pt, pose3D.rightKnee, pose3D.rightAnkle, sk.kneeRadius, sk.ankleRadius) - dbR
                    val lKneeClear = distToCapsule3D(pt, pose3D.leftHip, pose3D.leftKnee, sk.thighTopRadius, sk.kneeRadius) - dbR
                    val lShinClear = distToCapsule3D(pt, pose3D.leftKnee, pose3D.leftAnkle, sk.kneeRadius, sk.ankleRadius) - dbR
                    val legThighClear = min(rKneeClear, lKneeClear)
                    val legShinClear = min(rShinClear, lShinClear)
                    val minDb = minOf(torsoClear, headClear, legThighClear, legShinClear)
                    if (minDb < minClearance) minClearance = minDb
                    if (torsoClear < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "db_torso_$label", -torsoClear,
                            "Dumbbell $label penetrates torso by ${fmt(-torsoClear)}m"
                        )
                    }
                    if (headClear < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "db_head_$label", -headClear,
                            "Dumbbell $label penetrates head by ${fmt(-headClear)}m"
                        )
                    }
                    if (legThighClear < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "db_thigh_$label", -legThighClear,
                            "Dumbbell $label penetrates thigh/knee by ${fmt(-legThighClear)}m"
                        )
                    }
                    if (legShinClear < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "db_shin_$label", -legShinClear,
                            "Dumbbell $label penetrates shin by ${fmt(-legShinClear)}m"
                        )
                    }
                }
            }

            // Kettlebell 3D floor & head/torso clearance across all attachment & pose modes.
            if (prop is EquipmentProp.Kettlebell) {
                fun checkKb3D(
                    label: String,
                    sh: MutableVec3,
                    elbow: MutableVec3,
                    hand: MutableVec3,
                    sideSign: Float
                ) {
                    KinematicsEvaluator.computeKettlebellDir3DInto(
                        pose3D.kbPoseModeA, pose3D.kbPoseModeB, pose3D.kbPoseBlend,
                        sh, elbow, hand,
                        pose3D.shoulderForward, pose3D.shoulderRight, sideSign,
                        kbDir3D
                    )
                    val offset = prop.handleHeight + prop.bodyRadius * 0.72f
                    val bodyX = hand.x + kbDir3D.x * offset
                    val bodyY = hand.y + kbDir3D.y * offset
                    val bodyZ = hand.z + kbDir3D.z * offset
                    val bottomY = bodyY - prop.bodyRadius
                    if (bottomY < minFloorY) minFloorY = bottomY
                    if (bottomY < FLOOR_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "floor_kb_$label", -bottomY,
                            "Kettlebell $label dips below floor (bottom y=${fmt(bottomY)}m)"
                        )
                    }
                    val kbPt = Vec3(bodyX, bodyY, bodyZ)
                    val torsoClear = distToTorso3D(kbPt, pose3D, sk, spec.lateral) - prop.bodyRadius * 0.8f
                    val headClear = dist3D(kbPt, pose3D.head) - (sk.headRadius + prop.bodyRadius * 0.8f)
                    val minKb = min(torsoClear, headClear)
                    if (minKb < minClearance) minClearance = minKb
                    if (torsoClear < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "kb_torso_$label", -torsoClear,
                            "Kettlebell $label penetrates torso by ${fmt(-torsoClear)}m"
                        )
                    }
                    if (headClear < -CONTACT_GRAZE_TOL) {
                        findings += CollisionFinding(
                            spec.exerciseId, t, "kb_head_$label", -headClear,
                            "Kettlebell $label penetrates head by ${fmt(-headClear)}m"
                        )
                    }
                }
                when (prop.attachment) {
                    HandAttachment.CENTERED_BOTH -> {
                        midElbow3D.set(
                            (pose3D.rightElbow.x + pose3D.leftElbow.x) * 0.5f,
                            (pose3D.rightElbow.y + pose3D.leftElbow.y) * 0.5f,
                            (pose3D.rightElbow.z + pose3D.leftElbow.z) * 0.5f
                        )
                        midHand3D.set(
                            (pose3D.rightHand.x + pose3D.leftHand.x) * 0.5f,
                            (pose3D.rightHand.y + pose3D.leftHand.y) * 0.5f,
                            (pose3D.rightHand.z + pose3D.leftHand.z) * 0.5f
                        )
                        checkKb3D("center", pose3D.shoulderCenter, midElbow3D, midHand3D, 0f)
                    }
                    HandAttachment.RIGHT_ONLY ->
                        checkKb3D("right", pose3D.rightShoulder, pose3D.rightElbow, pose3D.rightHand, 1f)
                    HandAttachment.LEFT_ONLY ->
                        checkKb3D("left", pose3D.leftShoulder, pose3D.leftElbow, pose3D.leftHand, -1f)
                    HandAttachment.BOTH_HANDS -> {
                        checkKb3D("right", pose3D.rightShoulder, pose3D.rightElbow, pose3D.rightHand, 1f)
                        checkKb3D("left", pose3D.leftShoulder, pose3D.leftElbow, pose3D.leftHand, -1f)
                    }
                }
            }

            // Medicine ball floor & head/torso clearance (supports both hand-held and dynamic flight).
            if (prop is EquipmentProp.MedBall) {
                val mbPt = if (pose3D.hasPropTarget) {
                    pose3D.propTarget.toVec3()
                } else {
                    Vec3(
                        (pose3D.rightHand.x + pose3D.leftHand.x) * 0.5f,
                        (pose3D.rightHand.y + pose3D.leftHand.y) * 0.5f,
                        (pose3D.rightHand.z + pose3D.leftHand.z) * 0.5f
                    )
                }
                val bottomY = mbPt.y - prop.radius
                if (bottomY < minFloorY) minFloorY = bottomY
                if (bottomY < FLOOR_TOL) {
                    findings += CollisionFinding(
                        spec.exerciseId, t, "floor_medball", -bottomY,
                        "MedBall dips below floor (bottom y=${fmt(bottomY)}m)"
                    )
                }
                val mbR = prop.radius * 0.72f
                val torsoClear = distToTorso3D(mbPt, pose3D, sk, spec.lateral) - mbR
                val headClear = dist3D(mbPt, pose3D.head) - (sk.headRadius + mbR)
                val minMb = min(torsoClear, headClear)
                if (minMb < minClearance) minClearance = minMb
                if (torsoClear < -CONTACT_GRAZE_TOL) {
                    findings += CollisionFinding(
                        spec.exerciseId, t, "medball_torso", -torsoClear,
                        "MedBall penetrates torso by ${fmt(-torsoClear)}m"
                    )
                }
                if (headClear < -CONTACT_GRAZE_TOL) {
                    findings += CollisionFinding(
                        spec.exerciseId, t, "medball_head", -headClear,
                        "MedBall penetrates head by ${fmt(-headClear)}m"
                    )
                }
            }
        }

        return AuditSummary(
            exerciseId = spec.exerciseId,
            minBodyClearanceMeters = if (minClearance.isFinite()) minClearance else 1f,
            minFloorY = minFloorY,
            barMinX = barMinX,
            barMaxX = barMaxX,
            maxFrameJumpMeters = maxJump,
            findings = findings
        )
    }

    private fun resolveDumbbellCenters3D(
        p3: MutablePose3D,
        lateral: LateralProfile,
        prop: EquipmentProp.Dumbbell
    ): List<Pair<String, Vec3>> {
        val centered = prop.attachment == HandAttachment.CENTERED_BOTH || lateral.gripHalfWidth <= 0.10f
        return when {
            centered -> listOf(
                "center" to Vec3(
                    (p3.rightHand.x + p3.leftHand.x) * 0.5f,
                    (p3.rightHand.y + p3.leftHand.y) * 0.5f,
                    0f
                )
            )
            prop.attachment == HandAttachment.RIGHT_ONLY -> listOf("right" to p3.rightHand.toVec3())
            prop.attachment == HandAttachment.LEFT_ONLY -> listOf("left" to p3.leftHand.toVec3())
            else -> listOf("right" to p3.rightHand.toVec3(), "left" to p3.leftHand.toVec3())
        }
    }

    /**
     * Exact signed distance from 2D point (px, py) to a tapered capsule between (ax, ay, rA) and (bx, by, rB).
     */
    fun distToTaperedCapsule2D(
        px: Float, py: Float,
        ax: Float, ay: Float, rA: Float,
        bx: Float, by: Float, rB: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        val s = if (abLenSq < 1e-6f) 0f else (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + abx * s
        val cy = ay + aby * s
        val radiusAtS = rA + (rB - rA) * s
        return hypot(px - cx, py - cy) - radiusAtS
    }

    private fun distToCapsule3D(
        p: Vec3,
        a: MutableVec3,
        b: MutableVec3,
        rA: Float,
        rB: Float
    ): Float {
        val abx = b.x - a.x; val aby = b.y - a.y; val abz = b.z - a.z
        val abLenSq = abx * abx + aby * aby + abz * abz
        val s = if (abLenSq < 1e-6f) 0f else (
            ((p.x - a.x) * abx + (p.y - a.y) * aby + (p.z - a.z) * abz) / abLenSq
            ).coerceIn(0f, 1f)
        val cx = a.x + abx * s; val cy = a.y + aby * s; val cz = a.z + abz * s
        val r = rA + (rB - rA) * s
        return hypot(hypot(p.x - cx, p.y - cy), p.z - cz) - r
    }

    private fun distToTorso3D(
        p: Vec3,
        p3: MutablePose3D,
        sk: Skeleton,
        lateral: LateralProfile
    ): Float {
        val lower = distToEllipticalFrustum3D(
            p, p3.hipCenter, p3.midSpine,
            sk.hipDepth, lateral.hipHalfWidth,
            sk.waistDepth, lateral.hipHalfWidth * 0.92f
        )
        val upper = distToEllipticalFrustum3D(
            p, p3.midSpine, p3.shoulderCenter,
            sk.waistDepth, lateral.hipHalfWidth * 0.92f,
            sk.chestDepth, lateral.shoulderHalfWidth * 0.96f
        )
        return min(lower, upper)
    }

    private fun distToEllipticalFrustum3D(
        p: Vec3,
        a: MutableVec3,
        b: MutableVec3,
        depthA: Float, widthA: Float,
        depthB: Float, widthB: Float
    ): Float {
        val abx = b.x - a.x; val aby = b.y - a.y; val abz = b.z - a.z
        val abLenSq = abx * abx + aby * aby + abz * abz
        val s = if (abLenSq < 1e-6f) 0f else (
            ((p.x - a.x) * abx + (p.y - a.y) * aby + (p.z - a.z) * abz) / abLenSq
            ).coerceIn(0f, 1f)
        val cx = a.x + abx * s; val cy = a.y + aby * s; val cz = a.z + abz * s
        val dx = p.x - cx; val dy = p.y - cy; val dz = p.z - cz
        val radialXY = hypot(dx, dy)
        val depthAtS = depthA + (depthB - depthA) * s
        val widthAtS = widthA + (widthB - widthA) * s
        // Normalized ellipsoidal distance scaled to meters along the smallest local radius.
        val norm = hypot(radialXY / depthAtS.coerceAtLeast(0.01f), abs(dz) / widthAtS.coerceAtLeast(0.01f))
        return (norm - 1f) * min(depthAtS, widthAtS)
    }

    private fun dist3D(p: Vec3, q: MutableVec3): Float =
        hypot(hypot(p.x - q.x, p.y - q.y), p.z - q.z)

    private fun fmt(v: Float): String = ((v * 1000f).toInt() / 1000f).toString()
}
