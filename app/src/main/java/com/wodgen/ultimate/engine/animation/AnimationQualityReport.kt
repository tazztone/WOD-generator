package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Non-blocking biomechanical & visual quality analyzer used to triage all 128 specs
 * and surface subtle flaws beyond [AnimationAudit]'s hard collision/floor invariants.
 * Clean checks can be graduated into hard CI assertions as family packs are polished.
 */
object AnimationQualityScorer {

    enum class Severity {
        CRITICAL,
        WARN,
        INFO
    }

    data class QualityFinding(
        val category: String,
        val severity: Severity,
        val t: Float,
        val detail: String
    )

    data class QualityMetrics(
        val hardFindingCount: Int,
        val maxLoopJointGapMeters: Float,
        val loopVelocitySeamMeters: Float,
        val maxContactDriftMeters: Float,
        val airborneContactFrames: Int,
        val maxAccelJerkMeters: Float,
        val maxSelfCollisionPenMeters: Float,
        val maxPropWallBenchPenMeters: Float,
        val maxIkOverreachMeters: Float,
        val bendFlipCount: Int,
        val maxSpineKinkDeg: Float,
        val maxNeckKinkDeg: Float,
        val maxKneeHyperextDeg: Float,
        val maxKneeFlexDeg: Float,
        val maxElbowFlexDeg: Float,
        val maxElbowReverseDeg: Float,
        val worstAnkleAngleDeg: Float,
        val maxHipHyperextDeg: Float,
        val maxShoulderViolationDeg: Float,
        val maxBoneStretch3DRatio: Float,
        val heightFillRatio: Float,
        val minEdgeMarginRatio: Float
    )

    data class QualitySummary(
        val exerciseId: String,
        val packName: String,
        val score: Int,
        val metrics: QualityMetrics,
        val findings: List<QualityFinding>
    )

    private const val RAD_TO_DEG = (180.0 / PI).toFloat()

    fun evaluate(
        spec: ExerciseAnimationSpec,
        packName: String = "unknown",
        sampleCount: Int = 120
    ): QualitySummary {
        val findings = mutableListOf<QualityFinding>()
        val hardAudit = AnimationAudit.auditSpec(spec, sampleCount = max(sampleCount, 120))
        if (!hardAudit.isClean) {
            hardAudit.findings.groupBy { it.part }.forEach { (part, list) ->
                val worst = list.maxBy { it.penetrationMeters }
                findings += QualityFinding(
                    category = "hard_audit_$part",
                    severity = Severity.CRITICAL,
                    t = worst.t,
                    detail = "${worst.detail} (${list.size} frames)"
                )
            }
        }

        val sk = spec.skeleton
        val cam = StageCamera3D()
        val refW = 400f
        val refH = 300f
        cam.configure(spec.viewport, refW, refH, spec.lateral.defaultYawDeg, StageCamera3D.DEFAULT_PITCH_DEG)
        val proj = ProjectedPoint3D()

        // Pre-sample 3D joints and contacts across the unit cycle [0, 1).
        val n = sampleCount.coerceAtLeast(24)
        val poses2D = Array(n) { MutableEvaluatedPose() }
        val poses3D = Array(n) { MutablePose3D() }
        for (i in 0 until n) {
            val t = i / n.toFloat()
            KinematicsEvaluator.evaluateInto(spec, t, poses2D[i])
            poses3D[i].liftFrom(poses2D[i], spec.lateral, spec.skeleton)
        }

        // 1. All-joint loop closure (t = 0 vs t = 0.9999) + velocity seam.
        val endBuf = MutableEvaluatedPose()
        val end3D = MutablePose3D()
        KinematicsEvaluator.evaluateInto(spec, 0.9999f, endBuf)
        end3D.liftFrom(endBuf, spec.lateral, spec.skeleton)
        val start3D = poses3D[0]
        val loopPairs = listOf(
            "hip" to dist3D(start3D.hipCenter, end3D.hipCenter),
            "shoulder" to dist3D(start3D.shoulderCenter, end3D.shoulderCenter),
            "r_knee" to dist3D(start3D.rightKnee, end3D.rightKnee),
            "l_knee" to dist3D(start3D.leftKnee, end3D.leftKnee),
            "r_ankle" to dist3D(start3D.rightAnkle, end3D.rightAnkle),
            "l_ankle" to dist3D(start3D.leftAnkle, end3D.leftAnkle),
            "r_elbow" to dist3D(start3D.rightElbow, end3D.rightElbow),
            "l_elbow" to dist3D(start3D.leftElbow, end3D.leftElbow),
            "r_hand" to dist3D(start3D.rightHand, end3D.rightHand),
            "l_hand" to dist3D(start3D.leftHand, end3D.leftHand)
        )
        val worstLoop = loopPairs.maxBy { it.second }
        val maxLoopGap = worstLoop.second
        if (maxLoopGap > 0.03f) {
            findings += QualityFinding(
                category = "loop_closure",
                severity = if (maxLoopGap > 0.08f) Severity.CRITICAL else Severity.WARN,
                t = 0.999f,
                detail = "Loop seam gap on ${worstLoop.first}: ${fmt(maxLoopGap)}m"
            )
        }

        // Velocity seam across t = (n-1)/n -> 0 -> 1/n.
        val vSeam = maxOf(
            velocitySeam(poses3D[n - 1].hipCenter, poses3D[0].hipCenter, poses3D[1].hipCenter),
            velocitySeam(poses3D[n - 1].rightHand, poses3D[0].rightHand, poses3D[1].rightHand),
            velocitySeam(poses3D[n - 1].leftHand, poses3D[0].leftHand, poses3D[1].leftHand),
            velocitySeam(poses3D[n - 1].rightAnkle, poses3D[0].rightAnkle, poses3D[1].rightAnkle),
            velocitySeam(poses3D[n - 1].leftAnkle, poses3D[0].leftAnkle, poses3D[1].leftAnkle)
        )
        if (vSeam > 0.09f) {
            findings += QualityFinding(
                category = "loop_velocity",
                severity = Severity.WARN,
                t = 0f,
                detail = "Velocity kink across loop seam (${fmt(vSeam)}m/step)"
            )
        }

        // 2. Contact / anchor drift, airborne contact bugs, acceleration jerk, ROM/bend flips, self-collision, Wall/Bench clearance, framing.
        var maxContactDrift = 0f
        var worstContactT = 0f
        var worstContactLabel = ""
        var airborneContactFrames = 0
        var firstAirborneT = 0f
        var firstAirborneDetail = ""

        var maxAccelJerk = 0f
        var worstJerkT = 0f
        var worstJerkJoint = ""

        var maxSelfPen = 0f
        var worstSelfT = 0f
        var worstSelfDetail = ""

        var maxWallBenchPen = 0f
        var worstPropT = 0f
        var worstPropDetail = ""

        var maxIkOverreach = 0f
        var worstIkT = 0f
        var worstIkLabel = ""

        var bendFlips = 0
        var firstFlipT = 0f
        var firstFlipJoint = ""
        var prevRElbowSign = 0
        var prevLElbowSign = 0
        var prevRKneeSign = 0
        var prevLKneeSign = 0

        var maxSpineKink = 0f
        var maxSpineKinkT = 0f
        var maxNeckKink = 0f
        var maxNeckKinkT = 0f

        var maxKneeHyperext = 0f
        var worstKneeHyperextT = 0f
        var worstKneeHyperextSide = ""
        var maxKneeFlex = 0f
        var worstKneeFlexT = 0f
        var worstKneeFlexSide = ""

        var worstAnkleDev = 0f
        var worstAnkleAngle = 90f
        var worstAnkleT = 0f
        var worstAnkleDetail = ""

        var maxElbowFlex = 0f
        var worstElbowFlexT = 0f
        var worstElbowFlexSide = ""
        var maxElbowReverse = 0f
        var worstElbowRevT = 0f
        var worstElbowRevSide = ""

        var maxHipFlex = 0f
        var worstHipFlexT = 0f
        var worstHipFlexSide = ""
        var maxHipHyperext = 0f
        var worstHipHyperextT = 0f
        var worstHipHyperextSide = ""

        var worstShoulderViolation = 0f
        var worstShoulderDetail = ""
        var worstShoulderT = 0f
        var worstShoulderCritical = false

        var maxBoneStretch3D = 0f
        var worstBoneStretchT = 0f
        var worstBoneStretchDetail = ""

        var minScreenX = Float.POSITIVE_INFINITY
        var maxScreenX = Float.NEGATIVE_INFINITY
        var minScreenY = Float.POSITIVE_INFINITY
        var maxScreenY = Float.NEGATIVE_INFINITY

        val wallProp: EquipmentProp.Wall? = when (val p = spec.prop) {
            is EquipmentProp.Wall -> p
            is EquipmentProp.MedBall -> p.wall
            else -> null
        }
        val benchProp: EquipmentProp.Bench? = when (val p = spec.prop) {
            is EquipmentProp.Bench -> p
            is EquipmentProp.Barbell -> p.bench
            is EquipmentProp.Dumbbell -> p.bench
            else -> null
        }
        // Determine which side of a Wall the athlete starts on (+1 or -1).
        val wallSide = if (wallProp != null) {
            if (poses3D[0].hipCenter.x >= wallProp.x) 1f else -1f
        } else {
            0f
        }

        // Distinguish stationary stance/hand-pin specs from intentional stepping/translating locomotion specs.
        val anchorXSpan = spec.keyframes.maxOf { it.pose.anchorX } - spec.keyframes.minOf { it.pose.anchorX }
        val hasIndependentLegMotion = spec.keyframes.any {
            it.pose.farThighRelAngle != null || it.pose.farShinAngle != null || it.pose.farAnchorX != null
        }
        val alwaysHasFootPin = spec.keyframes.all {
            Contact.FEET_FLAT in it.contacts || Contact.HEELS_PINNED in it.contacts || Contact.TOES_PINNED in it.contacts
        }
        val isStationaryFootSpec = ((spec.anchorMode == AnchorMode.FEET_PINNED_FK ||
            spec.anchorMode == AnchorMode.SEATED_HIP_ANCHOR) && anchorXSpan <= 0.02f) ||
            (spec.anchorMode == AnchorMode.FREE_ROOT_HIP && anchorXSpan <= 0.20f && !hasIndependentLegMotion && alwaysHasFootPin)
        val handAnchorXs = spec.keyframes.mapNotNull { it.pose.handAnchorX }
        val handAnchorSpan = if (handAnchorXs.size >= 2) handAnchorXs.max() - handAnchorXs.min() else 0f
        val isStationaryHandSpec = (spec.anchorMode == AnchorMode.HANDS_PINNED_INVERTED ||
            spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK) && handAnchorSpan <= 0.02f

        // Track contiguous grounded contact anchor reference points per limb.
        var feetRefX = 0f; var feetRefY = 0f; var feetActive = false; var feetPinIsToe = false
        var rHandRefX = 0f; var rHandRefY = 0f; var rHandActive = false
        var lHandRefX = 0f; var lHandRefY = 0f; var lHandActive = false

        // Check every authored keyframe for unreachable explicit/pinned arm IK targets.
        val kfBuf = MutableEvaluatedPose()
        for (kf in spec.keyframes) {
            val evalT = if (kf.t >= 0.9999f) 0.9999f else (kf.t + 1e-4f).coerceAtMost(0.9999f)
            KinematicsEvaluator.evaluateInto(spec, evalT, kfBuf)
            checkKeyframeIkOverreach(spec, kf.pose, kfBuf, sk.upperArm + sk.forearm) { label, overreach ->
                if (overreach > maxIkOverreach) {
                    maxIkOverreach = overreach
                    worstIkT = kf.t
                    worstIkLabel = label
                }
            }
        }

        for (i in 0 until n) {
            val t = i / n.toFloat()
            val p2 = poses2D[i]
            val p3 = poses3D[i]
            val contacts = p2.activeContacts

            // Airborne contact-tag bugs (contact tag active while NEITHER limb touches any valid support surface).
            val hasFootPin = Contact.FEET_FLAT in contacts || Contact.HEELS_PINNED in contacts || Contact.TOES_PINNED in contacts
            if (hasFootPin) {
                val rOnSurface = StageSceneRenderer3D.isFootPointOnSurface(p3.rightHeel, spec.prop, tol = 0.14f) ||
                    StageSceneRenderer3D.isFootPointOnSurface(p3.rightToe, spec.prop, tol = 0.14f)
                val lOnSurface = StageSceneRenderer3D.isFootPointOnSurface(p3.leftHeel, spec.prop, tol = 0.14f) ||
                    StageSceneRenderer3D.isFootPointOnSurface(p3.leftToe, spec.prop, tol = 0.14f)
                if (!rOnSurface && !lOnSurface) {
                    airborneContactFrames++
                    if (firstAirborneDetail.isEmpty()) {
                        firstAirborneT = t
                        val minFootY = minOf(p3.rightHeel.y, p3.rightToe.y, p3.leftHeel.y, p3.leftToe.y)
                        firstAirborneDetail = "Foot contact tag active while airborne (min foot y=${fmt(minFootY)}m)"
                    }
                }
            }
            if (Contact.HANDS_PINNED in contacts) {
                val rHandOnSurface = StageSceneRenderer3D.isHandOnSupportSurface(p3.rightHand, spec.prop, tol = 0.18f)
                val lHandOnSurface = StageSceneRenderer3D.isHandOnSupportSurface(p3.leftHand, spec.prop, tol = 0.18f)
                if (!rHandOnSurface && !lHandOnSurface) {
                    airborneContactFrames++
                    if (firstAirborneDetail.isEmpty()) {
                        firstAirborneT = t
                        val minHandY = minOf(p3.rightHand.y, p3.leftHand.y)
                        firstAirborneDetail = "HANDS_PINNED active while both hands airborne (min hand y=${fmt(minHandY)}m)"
                    }
                }
            }
            if (Contact.BAR_ON_FLOOR in contacts && spec.prop is EquipmentProp.Barbell && p3.hasBarbell) {
                val clearance = p3.barbellCenter.y - spec.prop.plateRadius
                if (clearance > 0.10f) {
                    airborneContactFrames++
                    if (firstAirborneDetail.isEmpty()) {
                        firstAirborneT = t
                        firstAirborneDetail = "BAR_ON_FLOOR active while barbell lifted (${fmt(clearance)}m above floor)"
                    }
                }
            }

            // Contact drift on stationary planted feet / hands / bar / rings.
            if (hasFootPin && isStationaryFootSpec) {
                val isToe = Contact.TOES_PINNED in contacts
                val fx = if (isToe) p2.toe.x else p2.heel.x
                val fy = if (isToe) p2.toe.y else p2.heel.y
                if (!feetActive || isToe != feetPinIsToe) {
                    feetRefX = fx; feetRefY = fy; feetActive = true; feetPinIsToe = isToe
                } else {
                    val drift = hypot(fx - feetRefX, fy - feetRefY)
                    if (drift > maxContactDrift) {
                        maxContactDrift = drift; worstContactT = t; worstContactLabel = "foot_pin"
                    }
                }
            } else {
                feetActive = false
            }

            if (Contact.HANDS_PINNED in contacts && isStationaryHandSpec) {
                if (StageSceneRenderer3D.isHandOnSupportSurface(p3.rightHand, spec.prop, tol = 0.05f)) {
                    if (!rHandActive) {
                        rHandRefX = p2.nearHand.x; rHandRefY = p2.nearHand.y; rHandActive = true
                    } else {
                        val drift = hypot(p2.nearHand.x - rHandRefX, p2.nearHand.y - rHandRefY)
                        if (drift > maxContactDrift) {
                            maxContactDrift = drift; worstContactT = t; worstContactLabel = "r_hand_pin"
                        }
                    }
                } else {
                    rHandActive = false
                }
                if (StageSceneRenderer3D.isHandOnSupportSurface(p3.leftHand, spec.prop, tol = 0.05f)) {
                    if (!lHandActive) {
                        lHandRefX = p2.farHand.x; lHandRefY = p2.farHand.y; lHandActive = true
                    } else {
                        val drift = hypot(p2.farHand.x - lHandRefX, p2.farHand.y - lHandRefY)
                        if (drift > maxContactDrift) {
                            maxContactDrift = drift; worstContactT = t; worstContactLabel = "l_hand_pin"
                        }
                    }
                } else {
                    lHandActive = false
                }
            } else {
                rHandActive = false
                lHandActive = false
            }

            if (Contact.BAR_GRIP in contacts && spec.prop is EquipmentProp.PullupBar) {
                val bar = spec.prop.anchor
                val drift = hypot(p2.nearHand.x - bar.x, p2.nearHand.y - bar.y)
                if (drift > maxContactDrift) {
                    maxContactDrift = drift; worstContactT = t; worstContactLabel = "bar_grip"
                }
            }
            if (Contact.RINGS_GRIP in contacts && p2.hasRing) {
                val drift = hypot(p2.nearHand.x - p2.ringGrip.x, p2.nearHand.y - p2.ringGrip.y)
                if (drift > maxContactDrift) {
                    maxContactDrift = drift; worstContactT = t; worstContactLabel = "rings_grip"
                }
            }

            // Acceleration jerk (2nd difference over interior cycle samples).
            if (i in 1 until n - 1) {
                val prev = poses3D[i - 1]
                val next = poses3D[i + 1]
                val jerkPairs = arrayOf(
                    "hip" to accelMag(prev.hipCenter, p3.hipCenter, next.hipCenter),
                    "r_hand" to accelMag(prev.rightHand, p3.rightHand, next.rightHand),
                    "l_hand" to accelMag(prev.leftHand, p3.leftHand, next.leftHand),
                    "r_elbow" to accelMag(prev.rightElbow, p3.rightElbow, next.rightElbow),
                    "r_knee" to accelMag(prev.rightKnee, p3.rightKnee, next.rightKnee),
                    "r_ankle" to accelMag(prev.rightAnkle, p3.rightAnkle, next.rightAnkle)
                )
                for ((name, j) in jerkPairs) {
                    if (j > maxAccelJerk) {
                        maxAccelJerk = j; worstJerkT = t; worstJerkJoint = name
                    }
                }
            }

            // Bend-sign flips on bent elbows/knees (catches sudden IK bend inversions).
            val rESign = bendSign2D(p2.shoulder, p2.nearElbow, p2.nearHand)
            if (rESign != 0 && prevRElbowSign != 0 && rESign != prevRElbowSign) {
                bendFlips++; if (firstFlipJoint.isEmpty()) { firstFlipT = t; firstFlipJoint = "right_elbow" }
            }
            if (rESign != 0) prevRElbowSign = rESign

            val lESign = bendSign2D(p2.farShoulder, p2.farElbow, p2.farHand)
            if (lESign != 0 && prevLElbowSign != 0 && lESign != prevLElbowSign) {
                bendFlips++; if (firstFlipJoint.isEmpty()) { firstFlipT = t; firstFlipJoint = "left_elbow" }
            }
            if (lESign != 0) prevLElbowSign = lESign

            val rKSign = bendSign2D(p2.hip, p2.knee, p2.ankle)
            if (rKSign != 0 && prevRKneeSign != 0 && rKSign != prevRKneeSign) {
                bendFlips++; if (firstFlipJoint.isEmpty()) { firstFlipT = t; firstFlipJoint = "right_knee" }
            }
            if (rKSign != 0) prevRKneeSign = rKSign

            val lKSign = bendSign2D(p2.farHip, p2.farKnee, p2.farAnkle)
            if (lKSign != 0 && prevLKneeSign != 0 && lKSign != prevLKneeSign) {
                bendFlips++; if (firstFlipJoint.isEmpty()) { firstFlipT = t; firstFlipJoint = "left_knee" }
            }
            if (lKSign != 0) prevLKneeSign = lKSign

            // Spine & neck kink angles.
            val spineKink = angleBetween2D(
                p2.midSpine.x - p2.hip.x, p2.midSpine.y - p2.hip.y,
                p2.shoulder.x - p2.midSpine.x, p2.shoulder.y - p2.midSpine.y
            )
            if (spineKink > maxSpineKink) { maxSpineKink = spineKink; maxSpineKinkT = t }

            val neckKink = angleBetween2D(
                p2.shoulder.x - p2.midSpine.x, p2.shoulder.y - p2.midSpine.y,
                p2.head.x - p2.shoulder.x, p2.head.y - p2.shoulder.y
            )
            if (neckKink > maxNeckKink) { maxNeckKink = neckKink; maxNeckKinkT = t }

            val facingSign = if (p2.invertedFacingForward) -1f else 1f

            // Anatomical knee ROM: signed posterior flexion (negative = anterior hyperextension / ostrich knee).
            val nearKneeFlex = -facingSign * signedAngleDeg2D(
                p2.knee.x - p2.hip.x, p2.knee.y - p2.hip.y,
                p2.ankle.x - p2.knee.x, p2.ankle.y - p2.knee.y
            )
            if (-nearKneeFlex > maxKneeHyperext) { maxKneeHyperext = -nearKneeFlex; worstKneeHyperextT = t; worstKneeHyperextSide = "right" }
            if (nearKneeFlex > maxKneeFlex) { maxKneeFlex = nearKneeFlex; worstKneeFlexT = t; worstKneeFlexSide = "right" }

            val farKneeFlex = -facingSign * signedAngleDeg2D(
                p2.farKnee.x - p2.farHip.x, p2.farKnee.y - p2.farHip.y,
                p2.farAnkle.x - p2.farKnee.x, p2.farAnkle.y - p2.farKnee.y
            )
            if (-farKneeFlex > maxKneeHyperext) { maxKneeHyperext = -farKneeFlex; worstKneeHyperextT = t; worstKneeHyperextSide = "left" }
            if (farKneeFlex > maxKneeFlex) { maxKneeFlex = farKneeFlex; worstKneeFlexT = t; worstKneeFlexSide = "left" }

            // Anatomical ankle/foot ROM: neutral standing = +90 deg, plantarflex down to ~15 deg, dorsiflex up to ~140 deg.
            val nearAnkle = facingSign * signedAngleDeg2D(
                p2.ankle.x - p2.knee.x, p2.ankle.y - p2.knee.y,
                p2.toe.x - p2.heel.x, p2.toe.y - p2.heel.y
            )
            val nearAnkleDev = ankleViolationDeg(nearAnkle)
            if (nearAnkleDev > worstAnkleDev) {
                worstAnkleDev = nearAnkleDev
                worstAnkleAngle = nearAnkle
                worstAnkleT = t
                worstAnkleDetail = describeAnkleViolation("Right", nearAnkle)
            }
            val farAnkle = facingSign * signedAngleDeg2D(
                p2.farAnkle.x - p2.farKnee.x, p2.farAnkle.y - p2.farKnee.y,
                p2.farToe.x - p2.farHeel.x, p2.farToe.y - p2.farHeel.y
            )
            val farAnkleDev = ankleViolationDeg(farAnkle)
            if (farAnkleDev > worstAnkleDev) {
                worstAnkleDev = farAnkleDev
                worstAnkleAngle = farAnkle
                worstAnkleT = t
                worstAnkleDetail = describeAnkleViolation("Left", farAnkle)
            }

            // True 3D anatomical elbow & shoulder ROM in the rotated upper-torso local frame (covers BACK_RACK & rolled/twisted 3D poses).
            evaluateArmRom3D(
                side = "right",
                p3 = p3,
                sh = p3.rightShoulder,
                el = p3.rightElbow,
                ha = p3.rightHand,
                fallbackLatSign = 1f,
                onElbowFlex = { deg ->
                    if (deg > maxElbowFlex) { maxElbowFlex = deg; worstElbowFlexT = t; worstElbowFlexSide = "right" }
                },
                onElbowReverse = { deg ->
                    if (deg > maxElbowReverse) { maxElbowReverse = deg; worstElbowRevT = t; worstElbowRevSide = "right" }
                },
                onShoulderViolation = { depth, critical, detail ->
                    if (depth > worstShoulderViolation) {
                        worstShoulderViolation = depth
                        worstShoulderCritical = critical
                        worstShoulderT = t
                        worstShoulderDetail = detail
                    }
                }
            )
            evaluateArmRom3D(
                side = "left",
                p3 = p3,
                sh = p3.leftShoulder,
                el = p3.leftElbow,
                ha = p3.leftHand,
                fallbackLatSign = -1f,
                onElbowFlex = { deg ->
                    if (deg > maxElbowFlex) { maxElbowFlex = deg; worstElbowFlexT = t; worstElbowFlexSide = "left" }
                },
                onElbowReverse = { deg ->
                    if (deg > maxElbowReverse) { maxElbowReverse = deg; worstElbowRevT = t; worstElbowRevSide = "left" }
                },
                onShoulderViolation = { depth, critical, detail ->
                    if (depth > worstShoulderViolation) {
                        worstShoulderViolation = depth
                        worstShoulderCritical = critical
                        worstShoulderT = t
                        worstShoulderDetail = detail
                    }
                }
            )

            // Anatomical hip ROM: anterior flexion (+0..162 deg) and posterior extension (-48..0 deg).
            val spineDownX = p2.hip.x - p2.midSpine.x
            val spineDownY = p2.hip.y - p2.midSpine.y
            val nearHipFlex = facingSign * signedAngleDeg2D(spineDownX, spineDownY, p2.knee.x - p2.hip.x, p2.knee.y - p2.hip.y)
            if (nearHipFlex > maxHipFlex) { maxHipFlex = nearHipFlex; worstHipFlexT = t; worstHipFlexSide = "right" }
            if (-nearHipFlex > maxHipHyperext) { maxHipHyperext = -nearHipFlex; worstHipHyperextT = t; worstHipHyperextSide = "right" }

            val farHipFlex = facingSign * signedAngleDeg2D(spineDownX, spineDownY, p2.farKnee.x - p2.farHip.x, p2.farKnee.y - p2.farHip.y)
            if (farHipFlex > maxHipFlex) { maxHipFlex = farHipFlex; worstHipFlexT = t; worstHipFlexSide = "left" }
            if (-farHipFlex > maxHipHyperext) { maxHipHyperext = -farHipFlex; worstHipHyperextT = t; worstHipHyperextSide = "left" }

            // 3D lifted bone-length integrity check (catches rubbery stretching from large Z offsets/abduction/twist).
            checkBoneStretch3D(p3, sk) { label, ratioErr ->
                if (ratioErr > maxBoneStretch3D) {
                    maxBoneStretch3D = ratioErr
                    worstBoneStretchT = t
                    worstBoneStretchDetail = "$label 3D length distorts ${(ratioErr * 100f).toInt()}%"
                }
            }

            // Self-collision: hands inside head sphere; knees deep inside upper torso.
            val handHeadTol = sk.headRadius * 0.78f
            val rHandHead = handHeadTol - dist3D(p3.rightHand, p3.head)
            if (rHandHead > maxSelfPen) {
                maxSelfPen = rHandHead; worstSelfT = t; worstSelfDetail = "Right hand clips head (${fmt(rHandHead)}m)"
            }
            val lHandHead = handHeadTol - dist3D(p3.leftHand, p3.head)
            if (lHandHead > maxSelfPen) {
                maxSelfPen = lHandHead; worstSelfT = t; worstSelfDetail = "Left hand clips head (${fmt(lHandHead)}m)"
            }
            val rKneeTorso = -distPointToSegment3D(p3.rightKnee, p3.midSpine, p3.shoulderCenter) + sk.chestDepth * 0.65f
            if (rKneeTorso > maxSelfPen) {
                maxSelfPen = rKneeTorso; worstSelfT = t; worstSelfDetail = "Right knee clips upper torso (${fmt(rKneeTorso)}m)"
            }
            val lKneeTorso = -distPointToSegment3D(p3.leftKnee, p3.midSpine, p3.shoulderCenter) + sk.chestDepth * 0.65f
            if (lKneeTorso > maxSelfPen) {
                maxSelfPen = lKneeTorso; worstSelfT = t; worstSelfDetail = "Left knee clips upper torso (${fmt(lKneeTorso)}m)"
            }

            // Extended prop clearance: Wall plane penetration.
            if (wallProp != null && wallSide != 0f) {
                val joints = arrayOf(
                    "head" to p3.head, "shoulder" to p3.shoulderCenter, "hip" to p3.hipCenter,
                    "r_knee" to p3.rightKnee, "r_toe" to p3.rightToe, "r_hand" to p3.rightHand
                )
                for ((label, pt) in joints) {
                    val signedDist = (pt.x - wallProp.x) * wallSide
                    val radius = if (label == "head") sk.headRadius * 0.8f else 0.02f
                    val pen = radius - signedDist
                    if (pen > 0.02f && pen > maxWallBenchPen) {
                        maxWallBenchPen = pen
                        worstPropT = t
                        worstPropDetail = "$label penetrates Wall plane by ${fmt(pen)}m"
                    }
                }
            }

            // Extended prop clearance: Bench pad solid-volume interior check (flat seat + inclined backrest).
            if (benchProp != null) {
                val yTop = benchProp.height
                val yBot = (benchProp.height - 0.065f).coerceAtLeast(0.05f)
                val zHalf = benchProp.width * 0.5f - 0.02f
                val seatX0 = if (benchProp.inclineDeg > 1f) benchProp.x - 0.02f + 0.02f else benchProp.x - benchProp.length * 0.5f + 0.02f
                val seatX1 = benchProp.x + benchProp.length * 0.5f - 0.02f
                val checkPts = arrayOf("r_knee" to p3.rightKnee, "l_knee" to p3.leftKnee, "r_ankle" to p3.rightAnkle, "r_hand" to p3.rightHand)
                for ((label, pt) in checkPts) {
                    if (pt.x in seatX0..seatX1 && pt.y in yBot..yTop && abs(pt.z) <= zHalf) {
                        val pen = min(yTop - pt.y, pt.y - yBot)
                        if (pen > maxWallBenchPen) {
                            maxWallBenchPen = pen
                            worstPropT = t
                            worstPropDetail = "$label clips inside Bench pad (${fmt(pen)}m)"
                        }
                    }
                    if (benchProp.inclineDeg > 1f && abs(pt.z) <= zHalf) {
                        val rad = benchProp.inclineDeg.coerceIn(10f, 78f) * (PI / 180.0).toFloat()
                        val alongX = -cos(rad); val alongY = sin(rad)
                        val normX = sin(rad); val normY = cos(rad)
                        val dx = pt.x - (benchProp.x - 0.02f)
                        val dy = pt.y - benchProp.height
                        val s = dx * alongX + dy * alongY
                        val nDist = dx * normX + dy * normY
                        if (s in 0.02f..0.70f && nDist in -0.065f..0f) {
                            val pen = min(-nDist, nDist + 0.065f)
                            if (pen > maxWallBenchPen) {
                                maxWallBenchPen = pen
                                worstPropT = t
                                worstPropDetail = "$label clips inside inclined Bench backrest (${fmt(pen)}m)"
                            }
                        }
                    }
                }
            }

            // 2-bone arm IK overreach check during active HANDS_PINNED intervals (catches mid-segment floor-hand lift).
            if (Contact.HANDS_PINNED in contacts) {
                checkIkHandOverreach(spec, t, p2, sk.upperArm + sk.forearm) { label, overreach ->
                    if (overreach > maxIkOverreach) {
                        maxIkOverreach = overreach
                        worstIkT = t
                        worstIkLabel = label
                    }
                }
            }

            // Screen-space framing extent in default 3/4 view.
            val framePts = arrayOf(
                p3.head, p3.shoulderCenter, p3.hipCenter,
                p3.rightHand, p3.leftHand, p3.rightToe, p3.leftToe, p3.rightHeel, p3.leftHeel
            )
            for (pt in framePts) {
                cam.projectInto(pt.x, pt.y, pt.z, proj)
                if (proj.x < minScreenX) minScreenX = proj.x
                if (proj.x > maxScreenX) maxScreenX = proj.x
                if (proj.y < minScreenY) minScreenY = proj.y
                if (proj.y > maxScreenY) maxScreenY = proj.y
            }
        }

        // Convert collected metrics to actionable findings.
        if (airborneContactFrames > 0) {
            findings += QualityFinding(
                category = "airborne_contact",
                severity = Severity.WARN,
                t = firstAirborneT,
                detail = "$firstAirborneDetail ($airborneContactFrames frames)"
            )
        }
        if (maxContactDrift > 0.03f) {
            findings += QualityFinding(
                category = "contact_drift",
                severity = if (maxContactDrift > 0.08f) Severity.WARN else Severity.INFO,
                t = worstContactT,
                detail = "Active $worstContactLabel drifts ${fmt(maxContactDrift)}m"
            )
        }
        if (maxAccelJerk > 0.09f) {
            findings += QualityFinding(
                category = "motion_jerk",
                severity = if (maxAccelJerk > 0.16f) Severity.WARN else Severity.INFO,
                t = worstJerkT,
                detail = "Acceleration spike on $worstJerkJoint (${fmt(maxAccelJerk)}m/step²)"
            )
        }
        if (bendFlips > 0) {
            findings += QualityFinding(
                category = "joint_flip",
                severity = Severity.WARN,
                t = firstFlipT,
                detail = "$bendFlips limb bend-sign inversion(s) (first: $firstFlipJoint)"
            )
        }
        if (maxSelfPen > 0.02f) {
            findings += QualityFinding(
                category = "self_collision",
                severity = if (maxSelfPen > 0.05f) Severity.WARN else Severity.INFO,
                t = worstSelfT,
                detail = worstSelfDetail
            )
        }
        if (maxWallBenchPen > 0.02f) {
            findings += QualityFinding(
                category = "prop_clearance",
                severity = if (maxWallBenchPen > 0.06f) Severity.WARN else Severity.INFO,
                t = worstPropT,
                detail = worstPropDetail
            )
        }
        if (maxIkOverreach > 0.015f) {
            findings += QualityFinding(
                category = "ik_reach_clamp",
                severity = if (maxIkOverreach > 0.05f) Severity.CRITICAL else Severity.WARN,
                t = worstIkT,
                detail = "$worstIkLabel IK target exceeds arm reach by ${fmt(maxIkOverreach)}m"
            )
        }
        if (maxSpineKink > 48f) {
            findings += QualityFinding(
                category = "spine_rom",
                severity = if (maxSpineKink > 55f) Severity.WARN else Severity.INFO,
                t = maxSpineKinkT,
                detail = "Sharp lumbar/thoracic bend (${maxSpineKink.toInt()}°)"
            )
        }
        if (maxNeckKink > 55f) {
            findings += QualityFinding(
                category = "neck_rom",
                severity = if (maxNeckKink > 60f) Severity.WARN else Severity.INFO,
                t = maxNeckKinkT,
                detail = "Sharp neck angle (${maxNeckKink.toInt()}°)"
            )
        }
        if (maxKneeHyperext > 8f) {
            findings += QualityFinding(
                category = "knee_rom",
                severity = if (maxKneeHyperext > 18f) Severity.CRITICAL else Severity.WARN,
                t = worstKneeHyperextT,
                detail = "Impossible $worstKneeHyperextSide knee hyperextension (${maxKneeHyperext.toInt()}° backwards)"
            )
        }
        if (maxKneeFlex > 158f) {
            findings += QualityFinding(
                category = "knee_rom",
                severity = if (maxKneeFlex > 168f) Severity.CRITICAL else Severity.WARN,
                t = worstKneeFlexT,
                detail = "Extreme $worstKneeFlexSide knee over-flexion (${maxKneeFlex.toInt()}°)"
            )
        }
        if (worstAnkleDev > 0f) {
            findings += QualityFinding(
                category = "ankle_rom",
                severity = if (worstAnkleAngle < -5f || worstAnkleAngle > 165f) Severity.CRITICAL else Severity.WARN,
                t = worstAnkleT,
                detail = worstAnkleDetail
            )
        }
        if (maxElbowFlex > 158f) {
            findings += QualityFinding(
                category = "elbow_rom",
                severity = if (maxElbowFlex > 168f) Severity.CRITICAL else Severity.WARN,
                t = worstElbowFlexT,
                detail = "Extreme $worstElbowFlexSide elbow over-flexion (${maxElbowFlex.toInt()}°)"
            )
        }
        if (maxElbowReverse > 14f) {
            findings += QualityFinding(
                category = "elbow_rom",
                severity = if (maxElbowReverse > 35f) Severity.CRITICAL else Severity.WARN,
                t = worstElbowRevT,
                detail = "Backwards $worstElbowRevSide elbow bend (${maxElbowReverse.toInt()}°)"
            )
        }
        if (maxHipFlex > 162f) {
            findings += QualityFinding(
                category = "hip_rom",
                severity = if (maxHipFlex > 172f) Severity.CRITICAL else Severity.WARN,
                t = worstHipFlexT,
                detail = "Extreme $worstHipFlexSide hip over-flexion (${maxHipFlex.toInt()}°)"
            )
        }
        if (maxHipHyperext > 48f) {
            findings += QualityFinding(
                category = "hip_rom",
                severity = if (maxHipHyperext > 62f) Severity.CRITICAL else Severity.WARN,
                t = worstHipHyperextT,
                detail = "Impossible $worstHipHyperextSide hip hyperextension (${maxHipHyperext.toInt()}° behind spine)"
            )
        }
        if (worstShoulderViolation > 0f) {
            findings += QualityFinding(
                category = "shoulder_rom",
                severity = if (worstShoulderCritical) Severity.CRITICAL else Severity.WARN,
                t = worstShoulderT,
                detail = worstShoulderDetail
            )
        }
        if (maxBoneStretch3D > 0.16f) {
            findings += QualityFinding(
                category = "bone_stretch_3d",
                severity = if (maxBoneStretch3D > 0.28f) Severity.CRITICAL else Severity.WARN,
                t = worstBoneStretchT,
                detail = worstBoneStretchDetail
            )
        }

        val heightFill = if (maxScreenY > minScreenY) ((maxScreenY - minScreenY) / refH).coerceIn(0f, 1.5f) else 0f
        val widthFill = if (maxScreenX > minScreenX) ((maxScreenX - minScreenX) / refW).coerceIn(0f, 1.5f) else 0f
        val minEdgePx = minOf(minScreenX, refW - maxScreenX, minScreenY, refH - maxScreenY)
        val minEdgeRatio = minEdgePx / min(refW, refH)
        if (heightFill < 0.34f && widthFill < 0.58f) {
            findings += QualityFinding(
                category = "framing",
                severity = Severity.INFO,
                t = spec.teachingFrameT,
                detail = "Athlete looks small in viewport (${(heightFill * 100).toInt()}% height)"
            )
        } else if (minEdgeRatio < 0.02f) {
            findings += QualityFinding(
                category = "framing",
                severity = Severity.WARN,
                t = spec.teachingFrameT,
                detail = "Athlete sits very close to/outside viewport edge (margin ${(minEdgeRatio * 100).toInt()}%)"
            )
        }

        // Compute deterministic 0..100 triage score (lower = inspect sooner).
        var score = 100
        for (f in findings) {
            score -= when (f.severity) {
                Severity.CRITICAL -> 25
                Severity.WARN -> 10
                Severity.INFO -> 4
            }
        }
        score = score.coerceIn(0, 100)

        return QualitySummary(
            exerciseId = spec.exerciseId,
            packName = packName,
            score = score,
            metrics = QualityMetrics(
                hardFindingCount = hardAudit.findings.size,
                maxLoopJointGapMeters = maxLoopGap,
                loopVelocitySeamMeters = vSeam,
                maxContactDriftMeters = maxContactDrift,
                airborneContactFrames = airborneContactFrames,
                maxAccelJerkMeters = maxAccelJerk,
                maxSelfCollisionPenMeters = max(0f, maxSelfPen),
                maxPropWallBenchPenMeters = max(0f, maxWallBenchPen),
                maxIkOverreachMeters = max(0f, maxIkOverreach),
                bendFlipCount = bendFlips,
                maxSpineKinkDeg = maxSpineKink,
                maxNeckKinkDeg = maxNeckKink,
                maxKneeHyperextDeg = maxKneeHyperext,
                maxKneeFlexDeg = maxKneeFlex,
                maxElbowFlexDeg = maxElbowFlex,
                maxElbowReverseDeg = maxElbowReverse,
                worstAnkleAngleDeg = worstAnkleAngle,
                maxHipHyperextDeg = maxHipHyperext,
                maxShoulderViolationDeg = worstShoulderViolation,
                maxBoneStretch3DRatio = maxBoneStretch3D,
                heightFillRatio = heightFill,
                minEdgeMarginRatio = minEdgeRatio
            ),
            findings = findings.sortedBy { it.severity.ordinal }
        )
    }

    private fun dist3D(a: MutableVec3, b: MutableVec3): Float =
        hypot(hypot(a.x - b.x, a.y - b.y), a.z - b.z)

    private fun velocitySeam(prev: MutableVec3, mid: MutableVec3, next: MutableVec3): Float {
        val v1x = mid.x - prev.x; val v1y = mid.y - prev.y; val v1z = mid.z - prev.z
        val v2x = next.x - mid.x; val v2y = next.y - mid.y; val v2z = next.z - mid.z
        return hypot(hypot(v2x - v1x, v2y - v1y), v2z - v1z)
    }

    private fun accelMag(prev: MutableVec3, cur: MutableVec3, next: MutableVec3): Float {
        val ax = next.x - 2f * cur.x + prev.x
        val ay = next.y - 2f * cur.y + prev.y
        val az = next.z - 2f * cur.z + prev.z
        return hypot(hypot(ax, ay), az)
    }

    private fun bendSign2D(a: MutableVec2, b: MutableVec2, c: MutableVec2): Int {
        val v1x = b.x - a.x; val v1y = b.y - a.y
        val v2x = c.x - b.x; val v2y = c.y - b.y
        val l1 = hypot(v1x, v1y); val l2 = hypot(v2x, v2y)
        if (l1 < 1e-4f || l2 < 1e-4f) return 0
        val cross = (v1x * v2y - v1y * v2x) / (l1 * l2)
        // Ignore nearly straight limbs (< ~18 deg bend) where sign naturally transitions through 0.
        return when {
            cross > 0.30f -> 1
            cross < -0.30f -> -1
            else -> 0
        }
    }

    private fun angleBetween2D(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val l1 = hypot(x1, y1); val l2 = hypot(x2, y2)
        if (l1 < 1e-4f || l2 < 1e-4f) return 0f
        val dot = ((x1 * x2 + y1 * y2) / (l1 * l2)).coerceIn(-1f, 1f)
        return acos(dot) * RAD_TO_DEG
    }

    private fun signedAngleDeg2D(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val l1 = hypot(x1, y1); val l2 = hypot(x2, y2)
        if (l1 < 1e-4f || l2 < 1e-4f) return 0f
        return atan2(x1 * y2 - y1 * x2, x1 * x2 + y1 * y2) * RAD_TO_DEG
    }

    // Valid anatomical ankle angle between shin (knee->ankle) and foot (heel->toe) is [8°, 145°] (90° = standing flat).
    private fun ankleViolationDeg(angleDeg: Float): Float = when {
        angleDeg < 8f -> 8f - angleDeg
        angleDeg > 145f -> angleDeg - 145f
        else -> 0f
    }

    private fun describeAnkleViolation(side: String, angleDeg: Float): String = when {
        angleDeg < -5f -> "$side foot reversed/inverted relative to shin (${angleDeg.toInt()}°)"
        angleDeg < 8f -> "$side ankle over-plantarflexed (${angleDeg.toInt()}°)"
        else -> "$side ankle over-dorsiflexed into shin (${angleDeg.toInt()}°)"
    }

    // Impossible posterior shoulder hyperextension dead-zone behind back: (-142°, -82°).
    private fun shoulderDeadZoneDepth(angleDeg: Float): Float {
        if (angleDeg <= -142f || angleDeg >= -82f) return 0f
        return min(angleDeg - (-142f), (-82f) - angleDeg)
    }

    /**
     * Evaluates true 3D elbow flexion, 3D elbow hinge reverse-bend (via minimal swing-twist
     * decomposition in the rotated upper-torso local basis, covering BACK_RACK external rotation
     * and rolled/twisted poses), and 3D shoulder hyperextension/cross-torso impingement.
     */
    private fun evaluateArmRom3D(
        side: String,
        p3: MutablePose3D,
        sh: MutableVec3,
        el: MutableVec3,
        ha: MutableVec3,
        fallbackLatSign: Float,
        onElbowFlex: (Float) -> Unit,
        onElbowReverse: (Float) -> Unit,
        onShoulderViolation: (depthDeg: Float, critical: Boolean, detail: String) -> Unit
    ) {
        // 1. Build orthonormal rotated chest basis (F = anterior, D = inferior/pelvis, L = lateral outward).
        val dx = p3.midSpine.x - p3.shoulderCenter.x
        val dy = p3.midSpine.y - p3.shoulderCenter.y
        val dz = p3.midSpine.z - p3.shoulderCenter.z
        val dLen = hypot(hypot(dx, dy), dz)
        if (dLen < 1e-4f) return
        val dX = dx / dLen; val dY = dy / dLen; val dZ = dz / dLen

        val fDotD = p3.shoulderForward.x * dX + p3.shoulderForward.y * dY + p3.shoulderForward.z * dZ
        var fX = p3.shoulderForward.x - dX * fDotD
        var fY = p3.shoulderForward.y - dY * fDotD
        var fZ = p3.shoulderForward.z - dZ * fDotD
        val fLen = hypot(hypot(fX, fY), fZ)
        if (fLen < 1e-4f) return
        fX /= fLen; fY /= fLen; fZ /= fLen

        var lX = sh.x - p3.shoulderCenter.x
        var lY = sh.y - p3.shoulderCenter.y
        var lZ = sh.z - p3.shoulderCenter.z
        val lDotD = lX * dX + lY * dY + lZ * dZ
        val lDotF = lX * fX + lY * fY + lZ * fZ
        lX -= dX * lDotD + fX * lDotF
        lY -= dY * lDotD + fY * lDotF
        lZ -= dZ * lDotD + fZ * lDotF
        val lLen = hypot(hypot(lX, lY), lZ)
        if (lLen > 1e-4f) {
            lX /= lLen; lY /= lLen; lZ /= lLen
        } else {
            lX = p3.shoulderRight.x * fallbackLatSign
            lY = p3.shoulderRight.y * fallbackLatSign
            lZ = p3.shoulderRight.z * fallbackLatSign
        }

        // 2. Unit upper-arm (u) and forearm (f) vectors in world space.
        val ux = el.x - sh.x; val uy = el.y - sh.y; val uz = el.z - sh.z
        val uLen = hypot(hypot(ux, uy), uz)
        val fx = ha.x - el.x; val fy = ha.y - el.y; val fz = ha.z - el.z
        val foreLen = hypot(hypot(fx, fy), fz)
        if (uLen < 1e-4f || foreLen < 1e-4f) return
        val uX = ux / uLen; val uY = uy / uLen; val uZ = uz / uLen
        val foreX = fx / foreLen; val foreY = fy / foreLen; val foreZ = fz / foreLen

        // Express u in local torso basis (F, D, L).
        val uFwd = uX * fX + uY * fY + uZ * fZ
        val uDown = uX * dX + uY * dY + uZ * dZ
        val uLat = uX * lX + uY * lY + uZ * lZ

        // 3. True 3D shoulder ROM in rotated chest frame.
        val sagLen = hypot(uDown, uFwd)
        if (sagLen > 0.45f && uLat < 0.78f) {
            val sagAng = atan2(uFwd, uDown) * RAD_TO_DEG
            val depth = shoulderDeadZoneDepth(sagAng)
            if (depth > 0f) {
                onShoulderViolation(
                    depth,
                    sagAng in -135f..-95f,
                    "Impossible $side 3D shoulder posterior hyperextension (${sagAng.toInt()}°)"
                )
            }
        }
        // Catch upper arm piercing medially through ribcage/spine without anterior clearance.
        if (uLat < -0.62f && uFwd < 0.15f && uDown > -0.75f) {
            val depth = (-0.62f - uLat) * 90f
            onShoulderViolation(
                depth,
                uLat < -0.78f,
                "Impossible $side 3D shoulder medial cross-torso impingement (lat=${fmt(uLat)}, fwd=${fmt(uFwd)})"
            )
        }

        // 4. True 3D elbow flexion angle.
        val ufDot = (uX * foreX + uY * foreY + uZ * foreZ).coerceIn(-1f, 1f)
        val elbowFlexDeg = acos(ufDot) * RAD_TO_DEG
        onElbowFlex(elbowFlexDeg)

        // 5. True 3D elbow reverse-bend check via minimal swing-twist decomposition.
        if (elbowFlexDeg <= 14f) return
        var bx = foreX - uX * ufDot
        var by = foreY - uY * ufDot
        var bz = foreZ - uZ * ufDot
        val bLen = hypot(hypot(bx, by), bz)
        if (bLen < 1e-4f) return
        bx /= bLen; by /= bLen; bz /= bLen

        val bFwd = bx * fX + by * fY + bz * fZ
        val bDown = bx * dX + by * dY + bz * dZ
        val bLat = bx * lX + by * lY + bz * lZ

        if (uDown > -0.88f) {
            // Minimal swing rotation R_swing(D -> u) mapping neutral flexion F -> e0 and external rotation L -> eExt.
            val inv = 1f / (1f + uDown)
            val e0F = 1f - uFwd * uFwd * inv
            val e0D = -uFwd
            val e0L = -uFwd * uLat * inv

            val eExtF = -uLat * uFwd * inv
            val eExtD = -uLat
            val eExtL = 1f - uLat * uLat * inv

            val cFlex = bFwd * e0F + bDown * e0D + bLat * e0L
            val cExt = bFwd * eExtF + bDown * eExtD + bLat * eExtL
            val humeralRotDeg = atan2(cExt, cFlex) * RAD_TO_DEG

            // Anatomical humeral axial rotation bounds: [-112° internal, +140° external (covers BACK_RACK)].
            val excessRot = when {
                humeralRotDeg < -112f -> -112f - humeralRotDeg
                humeralRotDeg > 140f -> humeralRotDeg - 140f
                else -> 0f
            }
            if (excessRot > 0f) {
                val reverseDeg = min(elbowFlexDeg, excessRot * 1.5f)
                onElbowReverse(reverseDeg)
            }
        } else {
            // Near-overhead arm (uDown <= -0.88): forearms fold medially/posteriorly/anteriorly, never laterally outward.
            if (bLat > 0.65f) {
                val reverseDeg = min(elbowFlexDeg, (bLat - 0.65f) * 140f)
                onElbowReverse(reverseDeg)
            }
        }
    }

    private fun checkBoneStretch3D(
        p3: MutablePose3D,
        sk: Skeleton,
        onStretch: (label: String, ratioErr: Float) -> Unit
    ) {
        fun check(label: String, a: MutableVec3, b: MutableVec3, expected: Float) {
            if (expected <= 1e-4f) return
            val err = abs(dist3D(a, b) - expected) / expected
            if (err > 0.16f) onStretch(label, err)
        }
        check("right_upper_arm", p3.rightShoulder, p3.rightElbow, sk.upperArm)
        check("left_upper_arm", p3.leftShoulder, p3.leftElbow, sk.upperArm)
        check("right_forearm", p3.rightElbow, p3.rightHand, sk.forearm)
        check("left_forearm", p3.leftElbow, p3.leftHand, sk.forearm)
        check("right_thigh", p3.rightHip, p3.rightKnee, sk.thigh)
        check("left_thigh", p3.leftHip, p3.leftKnee, sk.thigh)
        check("right_shin", p3.rightKnee, p3.rightAnkle, sk.shin)
        check("left_shin", p3.leftKnee, p3.leftAnkle, sk.shin)
        check("lower_spine", p3.hipCenter, p3.midSpine, sk.lowerSpine)
        check("upper_spine", p3.midSpine, p3.shoulderCenter, sk.upperSpine)
    }

    private fun distPointToSegment3D(p: MutableVec3, a: MutableVec3, b: MutableVec3): Float {
        val abx = b.x - a.x; val aby = b.y - a.y; val abz = b.z - a.z
        val lenSq = abx * abx + aby * aby + abz * abz
        val s = if (lenSq < 1e-6f) 0f else (
            ((p.x - a.x) * abx + (p.y - a.y) * aby + (p.z - a.z) * abz) / lenSq
            ).coerceIn(0f, 1f)
        val cx = a.x + abx * s; val cy = a.y + aby * s; val cz = a.z + abz * s
        return hypot(hypot(p.x - cx, p.y - cy), p.z - cz)
    }

    private fun checkKeyframeIkOverreach(
        spec: ExerciseAnimationSpec,
        pose: PoseAngles,
        p2: MutableEvaluatedPose,
        maxReach: Float,
        onOverreach: (label: String, overreachMeters: Float) -> Unit
    ) {
        val prop = spec.prop
        val isRackBar = prop is EquipmentProp.Barbell && prop.mount != BarbellMount.HANDS
        val isFixedOverheadProp = (prop is EquipmentProp.Rings &&
            (spec.anchorMode == AnchorMode.HEEL_PIVOT_RING_IK ||
                spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK ||
                spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK)) ||
            (prop is EquipmentProp.PullupBar &&
                (spec.anchorMode == AnchorMode.OVERHEAD_BAR_HANG_IK || spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK)) ||
            (prop is EquipmentProp.DipBars && spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK)
        if (isRackBar || isFixedOverheadProp) return

        if (spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK || spec.anchorMode == AnchorMode.HANDS_PINNED_INVERTED) {
            val nearTx = pose.handTargetX ?: pose.handAnchorX
            val nearTy = pose.handTargetY ?: 0.02f
            val nearOver = hypot(nearTx - p2.shoulder.x, nearTy - p2.shoulder.y) - maxReach
            if (nearOver > 0f) onOverreach("r_hand", nearOver)

            val farTx = pose.farHandTargetX ?: pose.handAnchorX
            val farTy = pose.farHandTargetY ?: 0.02f
            val farOver = hypot(farTx - p2.farShoulder.x, farTy - p2.farShoulder.y) - maxReach
            if (farOver > 0f) onOverreach("l_hand", farOver)
            return
        }

        if (pose.handTargetX != null && pose.handTargetY != null) {
            val over = hypot(pose.handTargetX - p2.shoulder.x, pose.handTargetY - p2.shoulder.y) - maxReach
            if (over > 0f) onOverreach("r_hand", over)
        }
        if (pose.farHandTargetX != null && pose.farHandTargetY != null) {
            val over = hypot(pose.farHandTargetX - p2.farShoulder.x, pose.farHandTargetY - p2.farShoulder.y) - maxReach
            if (over > 0f) onOverreach("l_hand", over)
        }
    }

    private fun checkIkHandOverreach(
        spec: ExerciseAnimationSpec,
        t: Float,
        p2: MutableEvaluatedPose,
        maxReach: Float,
        onOverreach: (label: String, overreachMeters: Float) -> Unit
    ) {
        val prop = spec.prop
        val isRackBar = prop is EquipmentProp.Barbell && prop.mount != BarbellMount.HANDS
        val isFixedOverheadProp = (prop is EquipmentProp.Rings &&
            (spec.anchorMode == AnchorMode.HEEL_PIVOT_RING_IK ||
                spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK ||
                spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK)) ||
            (prop is EquipmentProp.PullupBar &&
                (spec.anchorMode == AnchorMode.OVERHEAD_BAR_HANG_IK || spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK)) ||
            (prop is EquipmentProp.DipBars && spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK)
        if (isRackBar || isFixedOverheadProp) return

        val kfs = spec.keyframes
        var idxA = 0
        for (i in 0 until kfs.size - 1) {
            if (t >= kfs[i].t && t <= kfs[i + 1].t) {
                idxA = i
                break
            }
        }
        val kfA = kfs[idxA]
        val kfB = kfs[idxA + 1]
        val span = (kfB.t - kfA.t).coerceAtLeast(1e-5f)
        val u = ((t - kfA.t) / span).coerceIn(0f, 1f)
        val easedU = when (kfA.easing) {
            SegmentEasing.LINEAR -> u
            SegmentEasing.HOLD -> 0f
            SegmentEasing.EASE_IN -> u * u
            SegmentEasing.EASE_OUT, SegmentEasing.BALLISTIC -> 1f - (1f - u) * (1f - u)
            SegmentEasing.EASE_IN_OUT -> u * u * (3f - 2f * u)
        }
        val a = kfA.pose
        val b = kfB.pose

        if (spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK || spec.anchorMode == AnchorMode.HANDS_PINNED_INVERTED) {
            val handAnchorX = a.handAnchorX + (b.handAnchorX - a.handAnchorX) * easedU
            val nearTx = (a.handTargetX ?: handAnchorX) + ((b.handTargetX ?: handAnchorX) - (a.handTargetX ?: handAnchorX)) * easedU
            val nearTy = (a.handTargetY ?: 0.02f) + ((b.handTargetY ?: 0.02f) - (a.handTargetY ?: 0.02f)) * easedU
            val nearOver = hypot(nearTx - p2.shoulder.x, nearTy - p2.shoulder.y) - maxReach
            if (nearOver > 0f) onOverreach("r_hand", nearOver)

            val farTx = (a.farHandTargetX ?: handAnchorX) + ((b.farHandTargetX ?: handAnchorX) - (a.farHandTargetX ?: handAnchorX)) * easedU
            val farTy = (a.farHandTargetY ?: 0.02f) + ((b.farHandTargetY ?: 0.02f) - (a.farHandTargetY ?: 0.02f)) * easedU
            val farOver = hypot(farTx - p2.farShoulder.x, farTy - p2.farShoulder.y) - maxReach
            if (farOver > 0f) onOverreach("l_hand", farOver)
            return
        }

        if (a.handTargetX != null && a.handTargetY != null && b.handTargetX != null && b.handTargetY != null) {
            val tx = a.handTargetX + (b.handTargetX - a.handTargetX) * easedU
            val ty = a.handTargetY + (b.handTargetY - a.handTargetY) * easedU
            val over = hypot(tx - p2.shoulder.x, ty - p2.shoulder.y) - maxReach
            if (over > 0f) onOverreach("r_hand", over)
        } else if (a.handTargetX != null && a.handTargetY != null && u <= 0.05f) {
            val over = hypot(a.handTargetX - p2.shoulder.x, a.handTargetY - p2.shoulder.y) - maxReach
            if (over > 0f) onOverreach("r_hand", over)
        }

        if (a.farHandTargetX != null && a.farHandTargetY != null && b.farHandTargetX != null && b.farHandTargetY != null) {
            val tx = a.farHandTargetX + (b.farHandTargetX - a.farHandTargetX) * easedU
            val ty = a.farHandTargetY + (b.farHandTargetY - a.farHandTargetY) * easedU
            val over = hypot(tx - p2.farShoulder.x, ty - p2.farShoulder.y) - maxReach
            if (over > 0f) onOverreach("l_hand", over)
        } else if (a.farHandTargetX != null && a.farHandTargetY != null && u <= 0.05f) {
            val over = hypot(a.farHandTargetX - p2.farShoulder.x, a.farHandTargetY - p2.farShoulder.y) - maxReach
            if (over > 0f) onOverreach("l_hand", over)
        }
    }

    private fun fmt(v: Float): String = ((v * 1000f).toInt() / 1000f).toString()
}
