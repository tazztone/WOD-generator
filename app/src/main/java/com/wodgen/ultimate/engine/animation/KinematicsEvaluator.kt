package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure-Kotlin kinematics evaluator.
 * - Interpolates joint angles with per-keyframe easing (no robotic global stops).
 * - Preserves exact bone lengths from [Skeleton] across both near and far limbs.
 * - Solves pinned contacts (rings, floor hands, overhead pull-up bar) via closed-form 2-bone IK.
 */
object KinematicsEvaluator {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Slight visual 2.5D depth offset separating far limbs behind near limbs in side profile.
    const val FAR_OFFSET_X = -0.045f
    const val FAR_OFFSET_Y = 0.018f

    fun evaluate(spec: ExerciseAnimationSpec, rawT: Float): EvaluatedPose {
        val buffer = MutableEvaluatedPose()
        evaluateInto(spec, rawT, buffer)
        return buffer.toImmutable(spec)
    }

    fun evaluateInto(spec: ExerciseAnimationSpec, rawT: Float, out: MutableEvaluatedPose) {
        val t = wrapUnit(rawT)
        out.t = t

        val phaseIdx = resolvePhaseIndex(spec.phases, t)
        out.phaseIndex = phaseIdx
        out.phaseKey = spec.phases[phaseIdx].phaseKey

        val kfs = spec.keyframes
        require(kfs.size >= 2) { "ExerciseAnimationSpec ${spec.exerciseId} needs at least 2 keyframes" }

        var idxA = 0
        for (i in 0 until kfs.size - 1) {
            if (t >= kfs[i].t && t <= kfs[i + 1].t) {
                idxA = i
                break
            }
        }
        val kfA = kfs[idxA]
        val kfB = kfs[idxA + 1]
        out.activeContacts = kfA.contacts

        val span = (kfB.t - kfA.t).coerceAtLeast(1e-5f)
        val localU = ((t - kfA.t) / span).coerceIn(0f, 1f)
        val easedU = applyEasing(localU, kfA.easing)

        val a = kfA.pose
        val b = kfB.pose

        val anchorX = lerp(a.anchorX, b.anchorX, easedU)
        val anchorY = lerp(a.anchorY, b.anchorY, easedU)
        val handAnchorX = lerp(a.handAnchorX, b.handAnchorX, easedU)
        val shinAngle = lerpAngle(a.shinAngle, b.shinAngle, easedU)
        val thighRelAngle = lerpAngle(a.thighRelAngle, b.thighRelAngle, easedU)
        val lumbarAngle = lerpAngle(a.lumbarAngle, b.lumbarAngle, easedU)
        val thoracicRelAngle = lerpAngle(a.thoracicRelAngle, b.thoracicRelAngle, easedU)
        val neckRelAngle = lerpAngle(a.neckRelAngle, b.neckRelAngle, easedU)
        val shoulderAngle = lerpAngle(a.shoulderAngle, b.shoulderAngle, easedU)
        val elbowRelAngle = lerpAngle(a.elbowRelAngle, b.elbowRelAngle, easedU)
        val farShoulderAngle = lerpAngle(
            a.farShoulderAngle ?: a.shoulderAngle,
            b.farShoulderAngle ?: b.shoulderAngle,
            easedU
        )
        val farElbowRelAngle = lerpAngle(
            a.farElbowRelAngle ?: a.elbowRelAngle,
            b.farElbowRelAngle ?: b.elbowRelAngle,
            easedU
        )
        val footAngle = lerpAngle(a.footAngle, b.footAngle, easedU)
        val propSwingAngle = lerpAngle(a.propSwingAngle, b.propSwingAngle, easedU)

        val sk = spec.skeleton
        val lumbarRad = lumbarAngle * DEG_TO_RAD
        val thoracicWorldAngle = lumbarAngle + thoracicRelAngle
        val thoracicRad = thoracicWorldAngle * DEG_TO_RAD
        val neckWorldAngle = thoracicWorldAngle + neckRelAngle
        val neckRad = neckWorldAngle * DEG_TO_RAD

        // Solve lower body + spine according to anchor mode.
        when (spec.anchorMode) {
            AnchorMode.FEET_PINNED_FK -> {
                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                val footY = anchorY

                out.ankle.set(anchorX, footY + sk.ankleHeight)
                out.heel.set(anchorX - sk.heelBack * cosF, footY - sk.heelBack * sinF)
                out.toe.set(anchorX + sk.toeForward * cosF, footY + sk.toeForward * sinF)

                solveLegsAndSpineUpward(sk, shinAngle, thighRelAngle, lumbarRad, thoracicRad, neckRad, out)
            }

            AnchorMode.HEEL_PIVOT_RING_IK -> {
                val heelX = anchorX
                val heelY = 0f
                out.heel.set(heelX, heelY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)

                val ankleDx = sk.heelBack * cosF - sk.ankleHeight * sinF
                val ankleDy = sk.heelBack * sinF + sk.ankleHeight * cosF
                out.ankle.set(heelX + ankleDx, (heelY + ankleDy).coerceAtLeast(0.02f))
                out.toe.set(
                    heelX + (sk.heelBack + sk.toeForward) * cosF,
                    heelY + (sk.heelBack + sk.toeForward) * sinF
                )

                solveLegsAndSpineUpward(sk, shinAngle, thighRelAngle, lumbarRad, thoracicRad, neckRad, out)
            }

            AnchorMode.TOE_PIVOT_HANDS_IK -> {
                // Ball of foot pinned on floor at (anchorX, 0f); heel rises behind along footAngle (~96 deg).
                val toeX = anchorX
                val toeY = 0f
                out.toe.set(toeX, toeY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                val footLen = sk.heelBack + sk.toeForward
                out.heel.set(toeX + footLen * cosF, (toeY + footLen * sinF).coerceAtLeast(0.02f))

                // Ankle sits forward-up from pinned forefoot along instep normal.
                val ankleX = toeX + 0.10f * cosF + 0.05f * sinF
                val ankleY = (toeY + 0.10f * sinF - 0.05f * cosF).coerceAtLeast(0.05f)
                out.ankle.set(ankleX, ankleY)

                solveLegsAndSpineUpward(sk, shinAngle, thighRelAngle, lumbarRad, thoracicRad, neckRad, out)
            }

            AnchorMode.OVERHEAD_BAR_HANG_IK -> {
                // Shoulder drives vertical ascent/descent; torso & legs hang below with exact bone lengths.
                val shoulderX = anchorX
                val shoulderY = anchorY
                out.shoulder.set(shoulderX, shoulderY)
                out.farShoulder.set(shoulderX + FAR_OFFSET_X, shoulderY + FAR_OFFSET_Y)

                val midSpineX = shoulderX - sk.upperSpine * cos(thoracicRad)
                val midSpineY = shoulderY - sk.upperSpine * sin(thoracicRad)
                out.midSpine.set(midSpineX, midSpineY)

                val hipX = midSpineX - sk.lowerSpine * cos(lumbarRad)
                val hipY = midSpineY - sk.lowerSpine * sin(lumbarRad)
                out.hip.set(hipX, hipY)
                out.farHip.set(hipX + FAR_OFFSET_X, hipY + FAR_OFFSET_Y)

                val thighRad = (shinAngle + thighRelAngle) * DEG_TO_RAD
                val kneeX = hipX - sk.thigh * cos(thighRad)
                val kneeY = hipY - sk.thigh * sin(thighRad)
                out.knee.set(kneeX, kneeY)
                out.farKnee.set(kneeX + FAR_OFFSET_X, kneeY + FAR_OFFSET_Y)

                val shinRad = shinAngle * DEG_TO_RAD
                val ankleX = kneeX - sk.shin * cos(shinRad)
                val ankleY = kneeY - sk.shin * sin(shinRad)
                out.ankle.set(ankleX, ankleY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                // Offset sole along shin extension so inverted hangs (toes-to-bar) keep foot aligned with shin.
                val soleBaseX = ankleX - sk.ankleHeight * cos(shinRad)
                val soleBaseY = ankleY - sk.ankleHeight * sin(shinRad)
                out.heel.set(soleBaseX - sk.heelBack * cosF, soleBaseY - sk.heelBack * sinF)
                out.toe.set(soleBaseX + sk.toeForward * cosF, soleBaseY + sk.toeForward * sinF)

                val neckTopX = shoulderX + sk.neck * cos(neckRad)
                val neckTopY = shoulderY + sk.neck * sin(neckRad)
                out.neckTop.set(neckTopX, neckTopY)
                out.head.set(
                    neckTopX + sk.headOffset * cos(neckRad),
                    neckTopY + sk.headOffset * sin(neckRad)
                )
            }

            AnchorMode.SEATED_HIP_ANCHOR -> {
                // Pelvis anchored on floor ahead of AbMat; legs extend forward, spine curls from hip.
                val hipX = anchorX
                val hipY = anchorY
                out.hip.set(hipX, hipY)
                out.farHip.set(hipX + FAR_OFFSET_X, hipY + FAR_OFFSET_Y)

                val thighRad = thighRelAngle * DEG_TO_RAD
                val kneeX = hipX + sk.thigh * cos(thighRad)
                val kneeY = hipY + sk.thigh * sin(thighRad)
                out.knee.set(kneeX, kneeY)
                out.farKnee.set(kneeX + FAR_OFFSET_X, kneeY + FAR_OFFSET_Y)

                val shinRad = shinAngle * DEG_TO_RAD
                val ankleX = kneeX + sk.shin * cos(shinRad)
                val ankleY = (kneeY + sk.shin * sin(shinRad)).coerceAtLeast(sk.ankleHeight)
                out.ankle.set(ankleX, ankleY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                out.heel.set(ankleX - sk.heelBack * cosF, (ankleY - sk.ankleHeight - sk.heelBack * sinF).coerceAtLeast(0f))
                out.toe.set(ankleX + sk.toeForward * cosF, (ankleY - sk.ankleHeight + sk.toeForward * sinF).coerceAtLeast(0f))

                solveSpineUpward(sk, hipX, hipY, lumbarRad, thoracicRad, neckRad, out)
            }
        }

        out.farHeel.set(out.heel.x + FAR_OFFSET_X, out.heel.y + FAR_OFFSET_Y)
        out.farAnkle.set(out.ankle.x + FAR_OFFSET_X, out.ankle.y + FAR_OFFSET_Y)
        out.farToe.set(out.toe.x + FAR_OFFSET_X, out.toe.y + FAR_OFFSET_Y)

        // Equipment & arms.
        val prop = spec.prop
        val shoulderX = out.shoulder.x
        val shoulderY = out.shoulder.y

        when {
            prop is EquipmentProp.Rings && spec.anchorMode == AnchorMode.HEEL_PIVOT_RING_IK -> {
                out.hasRing = true
                out.ringAnchor.copyFrom(prop.anchor)

                val strapWorldRad = (-90f + propSwingAngle) * DEG_TO_RAD
                val dirX = cos(strapWorldRad)
                val dirY = sin(strapWorldRad)

                val strapEndDist = (prop.strapLength - prop.ringRadius).coerceAtLeast(0.05f)
                out.ringStrapEnd.set(
                    prop.anchor.x + strapEndDist * dirX,
                    prop.anchor.y + strapEndDist * dirY
                )
                val ringX = prop.anchor.x + prop.strapLength * dirX
                val ringY = prop.anchor.y + prop.strapLength * dirY
                out.ringCenter.set(ringX, ringY)

                val gripX = ringX + prop.ringRadius * dirX
                val gripY = ringY + prop.ringRadius * dirY
                out.ringGrip.set(gripX, gripY)

                solveTwoBoneIKInto(
                    shoulderX, shoulderY, gripX, gripY,
                    sk.upperArm, sk.forearm, a.armBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y,
                    gripX + FAR_OFFSET_X, gripY + FAR_OFFSET_Y,
                    sk.upperArm, sk.forearm, a.armBendDir,
                    out.farElbow, out.farHand
                )
            }

            spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK -> {
                out.hasRing = false
                val floorHandY = 0.02f
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, handAnchorX, floorHandY,
                    sk.upperArm, sk.forearm, a.armBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y,
                    handAnchorX + FAR_OFFSET_X, floorHandY + FAR_OFFSET_Y,
                    sk.upperArm, sk.forearm, a.armBendDir,
                    out.farElbow, out.farHand
                )
            }

            prop is EquipmentProp.PullupBar && spec.anchorMode == AnchorMode.OVERHEAD_BAR_HANG_IK -> {
                out.hasRing = false
                val barX = prop.anchor.x
                val barY = prop.anchor.y
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, barX, barY,
                    sk.upperArm, sk.forearm, a.armBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y,
                    barX + FAR_OFFSET_X, barY + FAR_OFFSET_Y,
                    sk.upperArm, sk.forearm, a.armBendDir,
                    out.farElbow, out.farHand
                )
            }

            prop is EquipmentProp.Barbell && prop.mount != BarbellMount.HANDS -> {
                out.hasRing = false
                out.hasBarbell = true
                val upX = cos(thoracicRad)
                val upY = sin(thoracicRad)
                val barX: Float
                val barY: Float
                val rackBendDir: Float
                if (prop.mount == BarbellMount.FRONT_RACK) {
                    val fwdX = upY
                    val fwdY = -upX
                    barX = shoulderX + fwdX * 0.028f + upX * 0.070f
                    barY = shoulderY + fwdY * 0.028f + upY * 0.070f
                    rackBendDir = -1f
                } else {
                    val backX = -upY
                    val backY = upX
                    barX = shoulderX + backX * 0.075f + upX * 0.045f
                    barY = shoulderY + backY * 0.075f + upY * 0.045f
                    rackBendDir = 1f
                }
                out.barbellCenter.set(barX, barY)
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, barX, barY,
                    sk.upperArm, sk.forearm, rackBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y,
                    barX + FAR_OFFSET_X, barY + FAR_OFFSET_Y,
                    sk.upperArm, sk.forearm, rackBendDir,
                    out.farElbow, out.farHand
                )
            }

            else -> {
                out.hasRing = false
                val nearUpperRad = shoulderAngle * DEG_TO_RAD
                val nElbowX = shoulderX + sk.upperArm * cos(nearUpperRad)
                val nElbowY = shoulderY + sk.upperArm * sin(nearUpperRad)
                out.nearElbow.set(nElbowX, nElbowY)

                val nearForeRad = (shoulderAngle + elbowRelAngle) * DEG_TO_RAD
                out.nearHand.set(
                    nElbowX + sk.forearm * cos(nearForeRad),
                    nElbowY + sk.forearm * sin(nearForeRad)
                )

                val farShX = out.farShoulder.x
                val farShY = out.farShoulder.y
                val farUpperRad = farShoulderAngle * DEG_TO_RAD
                val fElbowX = farShX + sk.upperArm * cos(farUpperRad)
                val fElbowY = farShY + sk.upperArm * sin(farUpperRad)
                out.farElbow.set(fElbowX, fElbowY)

                val farForeRad = (farShoulderAngle + farElbowRelAngle) * DEG_TO_RAD
                out.farHand.set(
                    fElbowX + sk.forearm * cos(farForeRad),
                    fElbowY + sk.forearm * sin(farForeRad)
                )
            }
        }

        // Resolve Barbell world center for hand-held barbells (rack mounts already resolved above).
        if (prop is EquipmentProp.Barbell) {
            out.hasBarbell = true
            if (prop.mount == BarbellMount.HANDS) {
                out.barbellCenter.set(out.nearHand.x, out.nearHand.y)
            }
        } else {
            out.hasBarbell = false
        }
    }

    private fun solveLegsAndSpineUpward(
        sk: Skeleton,
        shinAngle: Float,
        thighRelAngle: Float,
        lumbarRad: Float,
        thoracicRad: Float,
        neckRad: Float,
        out: MutableEvaluatedPose
    ) {
        val shinRad = shinAngle * DEG_TO_RAD
        val kneeX = out.ankle.x + sk.shin * cos(shinRad)
        val kneeY = out.ankle.y + sk.shin * sin(shinRad)
        out.knee.set(kneeX, kneeY)
        out.farKnee.set(kneeX + FAR_OFFSET_X, kneeY + FAR_OFFSET_Y)

        val thighRad = (shinAngle + thighRelAngle) * DEG_TO_RAD
        val hipX = kneeX + sk.thigh * cos(thighRad)
        val hipY = kneeY + sk.thigh * sin(thighRad)
        out.hip.set(hipX, hipY)
        out.farHip.set(hipX + FAR_OFFSET_X, hipY + FAR_OFFSET_Y)

        solveSpineUpward(sk, hipX, hipY, lumbarRad, thoracicRad, neckRad, out)
    }

    private fun solveSpineUpward(
        sk: Skeleton,
        hipX: Float,
        hipY: Float,
        lumbarRad: Float,
        thoracicRad: Float,
        neckRad: Float,
        out: MutableEvaluatedPose
    ) {
        val midSpineX = hipX + sk.lowerSpine * cos(lumbarRad)
        val midSpineY = hipY + sk.lowerSpine * sin(lumbarRad)
        out.midSpine.set(midSpineX, midSpineY)

        val shoulderX = midSpineX + sk.upperSpine * cos(thoracicRad)
        val shoulderY = midSpineY + sk.upperSpine * sin(thoracicRad)
        out.shoulder.set(shoulderX, shoulderY)
        out.farShoulder.set(shoulderX + FAR_OFFSET_X, shoulderY + FAR_OFFSET_Y)

        val neckTopX = shoulderX + sk.neck * cos(neckRad)
        val neckTopY = shoulderY + sk.neck * sin(neckRad)
        out.neckTop.set(neckTopX, neckTopY)

        out.head.set(
            neckTopX + sk.headOffset * cos(neckRad),
            neckTopY + sk.headOffset * sin(neckRad)
        )
    }

    /**
     * Reads the active driver-joint coordinate for [target] directly into [out] without allocating.
     */
    fun readDriverJointInto(
        target: MotionPathTarget,
        pose: MutableEvaluatedPose,
        out: MutableVec2
    ): Boolean {
        return when (target) {
            MotionPathTarget.NONE -> false
            MotionPathTarget.HIP -> {
                out.set(pose.hip.x, pose.hip.y)
                true
            }
            MotionPathTarget.CHEST -> {
                out.set(
                    (pose.shoulder.x + pose.midSpine.x) * 0.5f,
                    (pose.shoulder.y + pose.midSpine.y) * 0.5f
                )
                true
            }
            MotionPathTarget.HAND -> {
                if (pose.hasBarbell) {
                    out.set(pose.barbellCenter.x, pose.barbellCenter.y)
                } else {
                    out.set(pose.nearHand.x, pose.nearHand.y)
                }
                true
            }
            MotionPathTarget.FOOT -> {
                out.set(pose.toe.x, pose.toe.y)
                true
            }
        }
    }

    /**
     * Pre-samples the spec's primary movement driver joint across [sampleCount] evenly spaced
     * cycle positions so Canvas can render a static faint motion-path arc with zero per-frame eval.
     */
    fun sampleMotionPath(spec: ExerciseAnimationSpec, sampleCount: Int = 28): List<Vec2> =
        sampleMotionPathData(spec, sampleCount).points

    /**
     * Samples motion-path points plus the peak turnaround index and approach tangent so Canvas
     * can draw a directional chevron at peak transition on paused and reduced-motion frames.
     */
    fun sampleMotionPathData(spec: ExerciseAnimationSpec, sampleCount: Int = 28): MotionPathData {
        if (spec.motionPathTarget == MotionPathTarget.NONE || sampleCount < 2) return MotionPathData()
        val buffer = MutableEvaluatedPose()
        val joint = MutableVec2()
        val points = List(sampleCount) { i ->
            val t = i / sampleCount.toFloat()
            evaluateInto(spec, t, buffer)
            readDriverJointInto(spec.motionPathTarget, buffer, joint)
            joint.toVec2()
        }

        // Peak excursion = point farthest from start point (marks reversal: bottom of squat, lockout of DL, top of pull).
        val start = points.first()
        var peakIdx = 0
        var maxDistSq = -1f
        for (i in 1 until points.size) {
            val dx = points[i].x - start.x
            val dy = points[i].y - start.y
            val dSq = dx * dx + dy * dy
            if (dSq > maxDistSq) {
                maxDistSq = dSq
                peakIdx = i
            }
        }

        // Compute normalized direction approaching the peak from 2 samples prior (avoids hold-plateau zero vector).
        var approachDir = Vec2()
        for (back in 1..4) {
            val prevIdx = (peakIdx - back + points.size) % points.size
            val dx = points[peakIdx].x - points[prevIdx].x
            val dy = points[peakIdx].y - points[prevIdx].y
            val len = hypot(dx, dy)
            if (len > 0.015f) {
                approachDir = Vec2(dx / len, dy / len)
                break
            }
        }

        return MotionPathData(points = points, peakIndex = peakIdx, approachDir = approachDir)
    }

    /**
     * Resolves the primary inspection time for a given 0-based form cue index.
     * Picks the last matching PhaseWindow so multi-phase cues (e.g. DESCEND + BOTTOM, PULL + SQUEEZE)
     * land on the peak teaching frame.
     */
    fun inspectTForCue(spec: ExerciseAnimationSpec, cueIndex: Int): Float? =
        spec.phases.lastOrNull { it.cueIndex == cueIndex }?.inspectT

    /**
     * Closed-form 2-bone analytical IK solver preserving exact L1/L2 bone lengths.
     * Clamps only unreachable distances to avoid NaN while maintaining fixed lengths.
     */
    fun solveTwoBoneIKInto(
        rootX: Float,
        rootY: Float,
        targetX: Float,
        targetY: Float,
        l1: Float,
        l2: Float,
        bendDir: Float,
        outElbow: MutableVec2,
        outHand: MutableVec2
    ) {
        val dx = targetX - rootX
        val dy = targetY - rootY
        val rawDist = hypot(dx, dy).coerceAtLeast(1e-5f)
        val minDist = (kotlin.math.abs(l1 - l2) * 1.005f).coerceAtLeast(1e-3f)
        val maxDist = (l1 + l2) * 0.9995f
        val d = rawDist.coerceIn(minDist, maxDist)

        val cosAlpha = ((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f)
        val alpha = acos(cosAlpha)
        val baseAngle = atan2(dy, dx)
        val angle1 = baseAngle + bendDir * alpha

        val elbowX = rootX + l1 * cos(angle1)
        val elbowY = rootY + l1 * sin(angle1)
        outElbow.set(elbowX, elbowY)

        // Compute end-effector along exact L2 toward clamped target so bone length never drifts.
        val clampedTargetX = rootX + (dx / rawDist) * d
        val clampedTargetY = rootY + (dy / rawDist) * d
        val fx = clampedTargetX - elbowX
        val fy = clampedTargetY - elbowY
        val fLen = hypot(fx, fy).coerceAtLeast(1e-5f)
        outHand.set(elbowX + (fx / fLen) * l2, elbowY + (fy / fLen) * l2)
    }

    fun resolvePhaseIndex(phases: List<PhaseWindow>, t: Float): Int {
        val w = wrapUnit(t)
        for (i in phases.indices) {
            val p = phases[i]
            if (w >= p.startT && w < p.endT) return i
        }
        return phases.lastIndex
    }

    /**
     * Steps to the next distinct PhaseKey's inspectT so wraparound duplicate windows
     * (e.g. start/end SET) never cause consecutive identical phase stops.
     */
    fun nextPhaseInspectT(spec: ExerciseAnimationSpec, currentPhaseIndex: Int): Float {
        val currentKey = spec.phases[currentPhaseIndex].phaseKey
        val n = spec.phases.size
        for (step in 1..n) {
            val idx = (currentPhaseIndex + step) % n
            if (spec.phases[idx].phaseKey != currentKey) {
                return spec.phases[idx].inspectT
            }
        }
        return spec.phases[(currentPhaseIndex + 1) % n].inspectT
    }

    fun wrapUnit(rawT: Float): Float {
        val m = rawT % 1f
        return if (m < 0f) m + 1f else m
    }

    private fun applyEasing(u: Float, easing: SegmentEasing): Float = when (easing) {
        SegmentEasing.LINEAR -> u
        SegmentEasing.HOLD -> 0f
        SegmentEasing.EASE_IN -> u * u
        SegmentEasing.EASE_OUT -> 1f - (1f - u) * (1f - u)
        SegmentEasing.EASE_IN_OUT -> {
            if (u < 0.5f) 2f * u * u
            else 1f - (-2f * u + 2f) * (-2f * u + 2f) / 2f
        }
        SegmentEasing.BALLISTIC -> 1f - (1f - u) * (1f - u)
    }

    /**
     * Smooth C1-continuous kettlebell bell direction blending gravity (0, -1) into
     * radial arm-extension pendulum without any mid-swing flip discontinuity.
     */
    fun computeKettlebellDirInto(
        shoulderX: Float,
        shoulderY: Float,
        handX: Float,
        handY: Float,
        outDir: MutableVec2
    ) {
        val ax = handX - shoulderX
        val ay = handY - shoulderY
        val aLen = hypot(ax, ay).coerceAtLeast(1e-3f)
        val rx = ax / aLen
        val ry = ay / aLen
        val rawW = ((ax - 0.08f) / 0.30f).coerceIn(0f, 1f)
        val w = rawW * rawW * (3f - 2f * rawW)
        val bx = rx * w
        val by = -1f * (1f - w) + ry * w
        val bLen = hypot(bx, by).coerceAtLeast(1e-4f)
        outDir.set(bx / bLen, by / bLen)
    }

    private fun lerp(a: Float, b: Float, u: Float): Float = a + (b - a) * u

    private fun lerpAngle(a: Float, b: Float, u: Float): Float {
        val diff = ((b - a + 540f) % 360f) - 180f
        return a + diff * u
    }
}
