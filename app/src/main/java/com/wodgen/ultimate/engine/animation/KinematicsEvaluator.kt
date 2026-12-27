package com.wodgen.ultimate.engine.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure-Kotlin kinematics evaluator.
 * - Interpolates joint angles and optional world-space hand/bar IK targets with per-keyframe easing.
 * - Preserves exact bone lengths from [Skeleton] across both independent near (+Z) and far (-Z) chains.
 * - Solves pinned contacts (rings, floor hands, overhead bar/support, inverted hands, world-space barbells)
 *   via closed-form 2-bone IK with zero per-frame allocations.
 */
object KinematicsEvaluator {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // 3D renderer separates near (+Z) and far (-Z) limbs in true 3D depth; no 2D fake XY offset is needed.
    const val FAR_OFFSET_X = 0f
    const val FAR_OFFSET_Y = 0f

    // Clean exterior rack offsets (meters) resting outside the 0.098m chest depth / 0.034m neck radius.
    const val FRONT_RACK_FWD = 0.114f
    const val FRONT_RACK_UP = 0.058f
    const val BACK_RACK_BACK = 0.114f
    const val BACK_RACK_UP = 0.048f

    /**
     * Computes the exact anterior-deltoid front-rack bar position for a FEET_PINNED_FK pose so cleans,
     * power cleans, clusters, thrusters, presses, and jerks share identical front-delt contact with [BarbellMount.FRONT_RACK].
     */
    fun computeFrontRackTarget(
        pose: PoseAngles,
        sk: Skeleton = Skeleton(),
        fwdOffset: Float = FRONT_RACK_FWD,
        upOffset: Float = FRONT_RACK_UP
    ): Vec2 {
        val shinRad = pose.shinAngle * DEG_TO_RAD
        val thighRad = (pose.shinAngle + pose.thighRelAngle) * DEG_TO_RAD
        val lumbarRad = pose.lumbarAngle * DEG_TO_RAD
        val thoracicRad = (pose.lumbarAngle + pose.thoracicRelAngle) * DEG_TO_RAD
        val ankleX = pose.anchorX
        val ankleY = pose.anchorY + sk.ankleHeight
        val shoulderX = ankleX +
            sk.shin * cos(shinRad) +
            sk.thigh * cos(thighRad) +
            sk.lowerSpine * cos(lumbarRad) +
            sk.upperSpine * cos(thoracicRad)
        val shoulderY = ankleY +
            sk.shin * sin(shinRad) +
            sk.thigh * sin(thighRad) +
            sk.lowerSpine * sin(lumbarRad) +
            sk.upperSpine * sin(thoracicRad)
        val upX = cos(thoracicRad)
        val upY = sin(thoracicRad)
        val fwdX = upY
        val fwdY = -upX
        return Vec2(
            x = shoulderX + fwdX * fwdOffset + upX * upOffset,
            y = shoulderY + fwdY * fwdOffset + upY * upOffset
        )
    }

    /**
     * Convenience wrapper that seats [pose]'s hand IK target directly onto the anterior deltoid shelf
     * with high forward elbows (`armBendDir = -1f`).
     */
    fun withFrontRackContact(
        pose: PoseAngles,
        sk: Skeleton = Skeleton(),
        fwdOffset: Float = FRONT_RACK_FWD,
        upOffset: Float = FRONT_RACK_UP
    ): PoseAngles {
        val target = computeFrontRackTarget(pose, sk, fwdOffset, upOffset)
        return pose.copy(
            handTargetX = target.x,
            handTargetY = target.y,
            armBendDir = -1f
        )
    }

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
        out.invertedFacingForward = (spec.anchorMode == AnchorMode.HANDS_PINNED_INVERTED)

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

        out.bodyRollDeg = lerpAngle(a.bodyRollDeg, b.bodyRollDeg, easedU)
        out.torsoTwistDeg = lerpAngle(a.torsoTwistDeg, b.torsoTwistDeg, easedU)
        out.lateralBendDeg = lerpAngle(a.lateralBendDeg, b.lateralBendDeg, easedU)
        out.legSweepZDeg = lerpAngle(a.legSweepZDeg, b.legSweepZDeg, easedU)
        out.nearHandZOffset = lerp(a.nearHandZOffset, b.nearHandZOffset, easedU)
        out.farHandZOffset = lerp(a.farHandZOffset, b.farHandZOffset, easedU)
        out.lateralAbduction = lerp(a.lateralAbduction, b.lateralAbduction, easedU).coerceIn(0f, 1f)
        out.lateralOffsetZ = lerp(a.lateralOffsetZ, b.lateralOffsetZ, easedU)
        out.ropePhaseDeg = lerp(a.ropePhaseDeg, b.ropePhaseDeg, easedU)
        out.armAbductionDeg = lerp(a.armAbductionDeg, b.armAbductionDeg, easedU)
        out.farFootZOffset = lerp(a.farFootZOffset, b.farFootZOffset, easedU)
        out.dbAxisYawDeg = when {
            a.dbAxisYawDeg != null && b.dbAxisYawDeg != null -> lerpAngle(a.dbAxisYawDeg, b.dbAxisYawDeg, easedU)
            a.dbAxisYawDeg != null -> a.dbAxisYawDeg
            b.dbAxisYawDeg != null -> b.dbAxisYawDeg
            else -> Float.NaN
        }
        out.dbForearmAlign = lerp(a.dbForearmAlign, b.dbForearmAlign, easedU).coerceIn(0f, 1f)
        out.kbPoseModeA = a.kbPoseMode
        out.kbPoseModeB = b.kbPoseMode
        out.kbPoseBlend = easedU

        if (a.propTargetX != null && a.propTargetY != null && b.propTargetX != null && b.propTargetY != null) {
            out.hasPropTarget = true
            out.propTarget.set(
                lerp(a.propTargetX, b.propTargetX, easedU),
                lerp(a.propTargetY, b.propTargetY, easedU)
            )
        } else {
            out.hasPropTarget = false
        }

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
                solveIndependentFarLegFromHip(sk, a, b, easedU, out)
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
                copyNearFootToFar(out)
            }

            AnchorMode.TOE_PIVOT_HANDS_IK -> {
                val toeX = anchorX
                val toeY = 0f
                out.toe.set(toeX, toeY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                val footLen = sk.heelBack + sk.toeForward
                out.heel.set(toeX + footLen * cosF, (toeY + footLen * sinF).coerceAtLeast(0.02f))

                val ankleX = toeX + 0.10f * cosF + 0.05f * sinF
                val ankleY = (toeY + 0.10f * sinF - 0.05f * cosF).coerceAtLeast(0.05f)
                out.ankle.set(ankleX, ankleY)

                solveLegsAndSpineUpward(sk, shinAngle, thighRelAngle, lumbarRad, thoracicRad, neckRad, out)
                solveIndependentFarLegFromHip(sk, a, b, easedU, out)
            }

            AnchorMode.OVERHEAD_BAR_HANG_IK, AnchorMode.OVERHEAD_SUPPORT_IK -> {
                val shoulderX = anchorX
                val shoulderY = anchorY
                out.shoulder.set(shoulderX, shoulderY)
                out.farShoulder.set(shoulderX, shoulderY)

                val midSpineX = shoulderX - sk.upperSpine * cos(thoracicRad)
                val midSpineY = shoulderY - sk.upperSpine * sin(thoracicRad)
                out.midSpine.set(midSpineX, midSpineY)

                val hipX = midSpineX - sk.lowerSpine * cos(lumbarRad)
                val hipY = midSpineY - sk.lowerSpine * sin(lumbarRad)
                out.hip.set(hipX, hipY)
                out.farHip.set(hipX, hipY)

                val thighRad = (shinAngle + thighRelAngle) * DEG_TO_RAD
                val kneeX = hipX - sk.thigh * cos(thighRad)
                val kneeY = hipY - sk.thigh * sin(thighRad)
                out.knee.set(kneeX, kneeY)
                out.farKnee.set(kneeX, kneeY)

                val shinRad = shinAngle * DEG_TO_RAD
                val ankleX = kneeX - sk.shin * cos(shinRad)
                val ankleY = kneeY - sk.shin * sin(shinRad)
                out.ankle.set(ankleX, ankleY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                val soleBaseX = ankleX - sk.ankleHeight * cos(shinRad)
                val soleBaseY = ankleY - sk.ankleHeight * sin(shinRad)
                out.heel.set(soleBaseX - sk.heelBack * cosF, soleBaseY - sk.heelBack * sinF)
                out.toe.set(soleBaseX + sk.toeForward * cosF, soleBaseY + sk.toeForward * sinF)

                solveIndependentFarLegFromHip(sk, a, b, easedU, out)

                val neckTopX = shoulderX + sk.neck * cos(neckRad)
                val neckTopY = shoulderY + sk.neck * sin(neckRad)
                out.neckTop.set(neckTopX, neckTopY)
                out.head.set(
                    neckTopX + sk.headOffset * cos(neckRad),
                    neckTopY + sk.headOffset * sin(neckRad)
                )
            }

            AnchorMode.HANDS_PINNED_INVERTED -> {
                // Shoulder drives vertical depth above pinned floor hands; spine & legs extend upward.
                val shoulderX = anchorX
                val shoulderY = anchorY
                out.shoulder.set(shoulderX, shoulderY)
                out.farShoulder.set(shoulderX, shoulderY)

                val midSpineX = shoulderX + sk.upperSpine * cos(thoracicRad)
                val midSpineY = shoulderY + sk.upperSpine * sin(thoracicRad)
                out.midSpine.set(midSpineX, midSpineY)

                val hipX = midSpineX + sk.lowerSpine * cos(lumbarRad)
                val hipY = midSpineY + sk.lowerSpine * sin(lumbarRad)
                out.hip.set(hipX, hipY)
                out.farHip.set(hipX, hipY)

                val thighRad = (shinAngle + thighRelAngle) * DEG_TO_RAD
                val kneeX = hipX + sk.thigh * cos(thighRad)
                val kneeY = hipY + sk.thigh * sin(thighRad)
                out.knee.set(kneeX, kneeY)
                out.farKnee.set(kneeX, kneeY)

                val shinRad = shinAngle * DEG_TO_RAD
                val ankleX = kneeX + sk.shin * cos(shinRad)
                val ankleY = kneeY + sk.shin * sin(shinRad)
                out.ankle.set(ankleX, ankleY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                val soleBaseX = ankleX + sk.ankleHeight * cos(shinRad)
                val soleBaseY = ankleY + sk.ankleHeight * sin(shinRad)
                out.heel.set(soleBaseX - sk.heelBack * cosF, soleBaseY - sk.heelBack * sinF)
                out.toe.set(soleBaseX + sk.toeForward * cosF, soleBaseY + sk.toeForward * sinF)

                solveIndependentFarLegFromHip(sk, a, b, easedU, out)

                // Head hangs down below shoulders toward the floor along -neckRad.
                val neckTopX = shoulderX - sk.neck * cos(neckRad)
                val neckTopY = shoulderY - sk.neck * sin(neckRad)
                out.neckTop.set(neckTopX, neckTopY)
                out.head.set(
                    neckTopX - sk.headOffset * cos(neckRad),
                    neckTopY - sk.headOffset * sin(neckRad)
                )
            }

            AnchorMode.SEATED_HIP_ANCHOR, AnchorMode.FREE_ROOT_HIP -> {
                val hipX = anchorX
                val hipY = anchorY
                out.hip.set(hipX, hipY)
                out.farHip.set(hipX, hipY)

                val thighRad = thighRelAngle * DEG_TO_RAD
                val kneeX = hipX + sk.thigh * cos(thighRad)
                val kneeY = hipY + sk.thigh * sin(thighRad)
                out.knee.set(kneeX, kneeY)
                out.farKnee.set(kneeX, kneeY)

                val shinRad = shinAngle * DEG_TO_RAD
                val ankleX = kneeX + sk.shin * cos(shinRad)
                val rawAnkleY = kneeY + sk.shin * sin(shinRad)
                val ankleY = if (spec.anchorMode == AnchorMode.SEATED_HIP_ANCHOR) {
                    rawAnkleY.coerceAtLeast(sk.ankleHeight)
                } else {
                    rawAnkleY
                }
                out.ankle.set(ankleX, ankleY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)
                if (spec.anchorMode == AnchorMode.SEATED_HIP_ANCHOR) {
                    out.heel.set(ankleX - sk.heelBack * cosF, (ankleY - sk.ankleHeight - sk.heelBack * sinF).coerceAtLeast(0f))
                    out.toe.set(ankleX + sk.toeForward * cosF, (ankleY - sk.ankleHeight + sk.toeForward * sinF).coerceAtLeast(0f))
                } else {
                    val soleBaseX = ankleX + sk.ankleHeight * cos(shinRad)
                    val soleBaseY = ankleY + sk.ankleHeight * sin(shinRad)
                    out.heel.set(soleBaseX - sk.heelBack * cosF, soleBaseY - sk.heelBack * sinF)
                    out.toe.set(soleBaseX + sk.toeForward * cosF, soleBaseY + sk.toeForward * sinF)
                }

                solveIndependentFarLegFromHip(sk, a, b, easedU, out)
                solveSpineUpward(sk, hipX, hipY, lumbarRad, thoracicRad, neckRad, out)
            }
        }

        // Equipment & arms.
        val prop = spec.prop
        val shoulderX = out.shoulder.x
        val shoulderY = out.shoulder.y
        val nearBendDir = if (easedU < 0.5f) a.armBendDir else b.armBendDir
        val farBendDir = if (easedU < 0.5f) (a.farArmBendDir ?: a.armBendDir) else (b.farArmBendDir ?: b.armBendDir)

        when {
            prop is EquipmentProp.Rings &&
                (spec.anchorMode == AnchorMode.HEEL_PIVOT_RING_IK ||
                    spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK ||
                    spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK) -> {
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
                    sk.upperArm, sk.forearm, nearBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y,
                    gripX, gripY,
                    sk.upperArm, sk.forearm, farBendDir,
                    out.farElbow, out.farHand
                )
            }

            spec.anchorMode == AnchorMode.TOE_PIVOT_HANDS_IK || spec.anchorMode == AnchorMode.HANDS_PINNED_INVERTED -> {
                out.hasRing = false
                val floorHandY = 0.02f
                val nearTx = lerpOptional(a.handTargetX, b.handTargetX, handAnchorX, easedU)
                val nearTy = lerpOptional(a.handTargetY, b.handTargetY, floorHandY, easedU)
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, nearTx, nearTy,
                    sk.upperArm, sk.forearm, nearBendDir,
                    out.nearElbow, out.nearHand
                )
                val farTx = lerpOptional(a.farHandTargetX, b.farHandTargetX, handAnchorX, easedU)
                val farTy = lerpOptional(a.farHandTargetY, b.farHandTargetY, floorHandY, easedU)
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y, farTx, farTy,
                    sk.upperArm, sk.forearm, farBendDir,
                    out.farElbow, out.farHand
                )
            }

            prop is EquipmentProp.PullupBar &&
                (spec.anchorMode == AnchorMode.OVERHEAD_BAR_HANG_IK || spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK) -> {
                out.hasRing = false
                val barX = prop.anchor.x
                val barY = prop.anchor.y
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, barX, barY,
                    sk.upperArm, sk.forearm, nearBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y, barX, barY,
                    sk.upperArm, sk.forearm, farBendDir,
                    out.farElbow, out.farHand
                )
            }

            prop is EquipmentProp.DipBars && spec.anchorMode == AnchorMode.OVERHEAD_SUPPORT_IK -> {
                out.hasRing = false
                val barX = prop.x
                val barY = prop.height
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, barX, barY,
                    sk.upperArm, sk.forearm, nearBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y, barX, barY,
                    sk.upperArm, sk.forearm, farBendDir,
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
                    barX = shoulderX + fwdX * FRONT_RACK_FWD + upX * FRONT_RACK_UP
                    barY = shoulderY + fwdY * FRONT_RACK_FWD + upY * FRONT_RACK_UP
                    rackBendDir = -1f
                } else {
                    val backX = -upY
                    val backY = upX
                    barX = shoulderX + backX * BACK_RACK_BACK + upX * BACK_RACK_UP
                    barY = shoulderY + backY * BACK_RACK_BACK + upY * BACK_RACK_UP
                    rackBendDir = 1f
                }
                out.barbellCenter.set(barX, barY)
                solveTwoBoneIKInto(
                    shoulderX, shoulderY, barX, barY,
                    sk.upperArm, sk.forearm, rackBendDir,
                    out.nearElbow, out.nearHand
                )
                solveTwoBoneIKInto(
                    out.farShoulder.x, out.farShoulder.y, barX, barY,
                    sk.upperArm, sk.forearm, rackBendDir,
                    out.farElbow, out.farHand
                )
            }

            else -> {
                out.hasRing = false
                val hasNearIK = (a.handTargetX != null && a.handTargetY != null) ||
                    (b.handTargetX != null && b.handTargetY != null)
                if (hasNearIK) {
                    val aTx = a.handTargetX ?: fkHandX(shoulderX, sk, a.shoulderAngle, a.elbowRelAngle)
                    val aTy = a.handTargetY ?: fkHandY(shoulderY, sk, a.shoulderAngle, a.elbowRelAngle)
                    val bTx = b.handTargetX ?: fkHandX(shoulderX, sk, b.shoulderAngle, b.elbowRelAngle)
                    val bTy = b.handTargetY ?: fkHandY(shoulderY, sk, b.shoulderAngle, b.elbowRelAngle)
                    val tx = lerp(aTx, bTx, easedU)
                    val ty = lerp(aTy, bTy, easedU)
                    solveTwoBoneIKInto(
                        shoulderX, shoulderY, tx, ty,
                        sk.upperArm, sk.forearm, nearBendDir,
                        out.nearElbow, out.nearHand
                    )
                } else {
                    solveArmFKInto(shoulderX, shoulderY, sk, shoulderAngle, elbowRelAngle, out.nearElbow, out.nearHand)
                }

                val hasExplicitFarIK = (a.farHandTargetX != null && a.farHandTargetY != null) ||
                    (b.farHandTargetX != null && b.farHandTargetY != null)
                val mirrorNearIKToFar = hasNearIK &&
                    a.farShoulderAngle == null && b.farShoulderAngle == null &&
                    a.farElbowRelAngle == null && b.farElbowRelAngle == null

                if (hasExplicitFarIK) {
                    val aTx = a.farHandTargetX ?: fkHandX(out.farShoulder.x, sk, a.farShoulderAngle ?: a.shoulderAngle, a.farElbowRelAngle ?: a.elbowRelAngle)
                    val aTy = a.farHandTargetY ?: fkHandY(out.farShoulder.y, sk, a.farShoulderAngle ?: a.shoulderAngle, a.farElbowRelAngle ?: a.elbowRelAngle)
                    val bTx = b.farHandTargetX ?: fkHandX(out.farShoulder.x, sk, b.farShoulderAngle ?: b.shoulderAngle, b.farElbowRelAngle ?: b.elbowRelAngle)
                    val bTy = b.farHandTargetY ?: fkHandY(out.farShoulder.y, sk, b.farShoulderAngle ?: b.shoulderAngle, b.farElbowRelAngle ?: b.elbowRelAngle)
                    solveTwoBoneIKInto(
                        out.farShoulder.x, out.farShoulder.y,
                        lerp(aTx, bTx, easedU), lerp(aTy, bTy, easedU),
                        sk.upperArm, sk.forearm, farBendDir,
                        out.farElbow, out.farHand
                    )
                } else if (mirrorNearIKToFar) {
                    out.farElbow.set(out.nearElbow.x, out.nearElbow.y)
                    out.farHand.set(out.nearHand.x, out.nearHand.y)
                } else {
                    solveArmFKInto(out.farShoulder.x, out.farShoulder.y, sk, farShoulderAngle, farElbowRelAngle, out.farElbow, out.farHand)
                }
            }
        }

        // Resolve Barbell world center for hand-held barbells (rack mounts already resolved above).
        if (prop is EquipmentProp.Barbell) {
            out.hasBarbell = true
            if (prop.mount == BarbellMount.HANDS) {
                out.barbellCenter.set(
                    (out.nearHand.x + out.farHand.x) * 0.5f,
                    (out.nearHand.y + out.farHand.y) * 0.5f
                )
            }
        } else {
            out.hasBarbell = false
        }
    }

    private fun solveArmFKInto(
        shoulderX: Float,
        shoulderY: Float,
        sk: Skeleton,
        shoulderAngle: Float,
        elbowRelAngle: Float,
        outElbow: MutableVec2,
        outHand: MutableVec2
    ) {
        val upperRad = shoulderAngle * DEG_TO_RAD
        val elbowX = shoulderX + sk.upperArm * cos(upperRad)
        val elbowY = shoulderY + sk.upperArm * sin(upperRad)
        outElbow.set(elbowX, elbowY)

        val foreRad = (shoulderAngle + elbowRelAngle) * DEG_TO_RAD
        outHand.set(
            elbowX + sk.forearm * cos(foreRad),
            elbowY + sk.forearm * sin(foreRad)
        )
    }

    private fun fkHandX(shoulderX: Float, sk: Skeleton, shoulderAngle: Float, elbowRelAngle: Float): Float {
        val u = shoulderAngle * DEG_TO_RAD
        val f = (shoulderAngle + elbowRelAngle) * DEG_TO_RAD
        return shoulderX + sk.upperArm * cos(u) + sk.forearm * cos(f)
    }

    private fun fkHandY(shoulderY: Float, sk: Skeleton, shoulderAngle: Float, elbowRelAngle: Float): Float {
        val u = shoulderAngle * DEG_TO_RAD
        val f = (shoulderAngle + elbowRelAngle) * DEG_TO_RAD
        return shoulderY + sk.upperArm * sin(u) + sk.forearm * sin(f)
    }

    /**
     * Solves independent far leg either via 2-bone leg IK to a pinned far foot ([farAnchorX]/[farAnchorY])
     * or via downward FK angles from pelvis ([farThighRelAngle]/[farShinAngle]), guaranteeing pelvis continuity.
     * Falls back to exact mirror of near leg when no far-leg overrides exist.
     */
    private fun solveIndependentFarLegFromHip(
        sk: Skeleton,
        a: PoseAngles,
        b: PoseAngles,
        easedU: Float,
        out: MutableEvaluatedPose
    ) {
        val hasFarPin = a.farAnchorX != null || b.farAnchorX != null
        val hasFarAngles = a.farThighRelAngle != null || b.farThighRelAngle != null ||
            a.farShinAngle != null || b.farShinAngle != null

        if (hasFarPin) {
            val fx = lerp(a.farAnchorX ?: a.anchorX, b.farAnchorX ?: b.anchorX, easedU)
            val fy = lerp(a.farAnchorY ?: a.anchorY, b.farAnchorY ?: b.anchorY, easedU)
            val legBend = if (easedU < 0.5f) a.farLegBendDir else b.farLegBendDir
            solveTwoBoneIKInto(
                out.farHip.x, out.farHip.y,
                fx, fy + sk.ankleHeight,
                sk.thigh, sk.shin, legBend,
                out.farKnee, out.farAnkle
            )
            val farFootRad = lerpAngle(a.farFootAngle ?: a.footAngle, b.farFootAngle ?: b.footAngle, easedU) * DEG_TO_RAD
            val cosF = cos(farFootRad)
            val sinF = sin(farFootRad)
            val soleY = (out.farAnkle.y - sk.ankleHeight).coerceAtLeast(0f)
            out.farHeel.set(out.farAnkle.x - sk.heelBack * cosF, (soleY - sk.heelBack * sinF).coerceAtLeast(0f))
            out.farToe.set(out.farAnkle.x + sk.toeForward * cosF, (soleY + sk.toeForward * sinF).coerceAtLeast(0f))
            return
        }

        if (hasFarAngles) {
            val defaultThighDown = atan2(out.knee.y - out.hip.y, out.knee.x - out.hip.x) / DEG_TO_RAD
            val defaultShinDown = atan2(out.ankle.y - out.knee.y, out.ankle.x - out.knee.x) / DEG_TO_RAD
            val fThighDeg = lerpAngle(a.farThighRelAngle ?: defaultThighDown, b.farThighRelAngle ?: defaultThighDown, easedU)
            val fShinDeg = lerpAngle(a.farShinAngle ?: defaultShinDown, b.farShinAngle ?: defaultShinDown, easedU)
            val fThighRad = fThighDeg * DEG_TO_RAD
            val fShinRad = fShinDeg * DEG_TO_RAD

            val fkX = out.farHip.x + sk.thigh * cos(fThighRad)
            val fkY = out.farHip.y + sk.thigh * sin(fThighRad)
            out.farKnee.set(fkX, fkY)

            val faX = fkX + sk.shin * cos(fShinRad)
            val faY = fkY + sk.shin * sin(fShinRad)
            out.farAnkle.set(faX, faY)

            val farFootRad = lerpAngle(a.farFootAngle ?: a.footAngle, b.farFootAngle ?: b.footAngle, easedU) * DEG_TO_RAD
            val cosF = cos(farFootRad)
            val sinF = sin(farFootRad)
            val soleBaseX = faX + sk.ankleHeight * cos(fShinRad)
            val soleBaseY = faY + sk.ankleHeight * sin(fShinRad)
            out.farHeel.set(soleBaseX - sk.heelBack * cosF, soleBaseY - sk.heelBack * sinF)
            out.farToe.set(soleBaseX + sk.toeForward * cosF, soleBaseY + sk.toeForward * sinF)
            return
        }

        copyNearFootToFar(out)
    }

    private fun copyNearFootToFar(out: MutableEvaluatedPose) {
        out.farKnee.set(out.knee.x, out.knee.y)
        out.farAnkle.set(out.ankle.x, out.ankle.y)
        out.farHeel.set(out.heel.x, out.heel.y)
        out.farToe.set(out.toe.x, out.toe.y)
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
        out.farKnee.set(kneeX, kneeY)

        val thighRad = (shinAngle + thighRelAngle) * DEG_TO_RAD
        val hipX = kneeX + sk.thigh * cos(thighRad)
        val hipY = kneeY + sk.thigh * sin(thighRad)
        out.hip.set(hipX, hipY)
        out.farHip.set(hipX, hipY)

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
        out.farShoulder.set(shoulderX, shoulderY)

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
     * Reads the active 3D driver-joint coordinate directly into [out] without allocating,
     * preserving lateral Z shifts, body roll, side bends, and unilateral hand paths.
     */
    fun readDriverJoint3DInto(
        target: MotionPathTarget,
        pose3D: MutablePose3D,
        prop: EquipmentProp,
        out: MutableVec3
    ): Boolean {
        return when (target) {
            MotionPathTarget.NONE -> false
            MotionPathTarget.HIP -> {
                out.set(pose3D.hipCenter.x, pose3D.hipCenter.y, pose3D.hipCenter.z)
                true
            }
            MotionPathTarget.CHEST -> {
                out.set(
                    (pose3D.shoulderCenter.x + pose3D.midSpine.x) * 0.5f,
                    (pose3D.shoulderCenter.y + pose3D.midSpine.y) * 0.5f,
                    (pose3D.shoulderCenter.z + pose3D.midSpine.z) * 0.5f
                )
                true
            }
            MotionPathTarget.HAND -> {
                when {
                    pose3D.hasBarbell -> out.set(pose3D.barbellCenter.x, pose3D.barbellCenter.y, pose3D.barbellCenter.z)
                    pose3D.hasPropTarget -> out.set(pose3D.propTarget.x, pose3D.propTarget.y, pose3D.propTarget.z)
                    prop is EquipmentProp.Dumbbell && prop.attachment == HandAttachment.RIGHT_ONLY ->
                        out.set(pose3D.rightHand.x, pose3D.rightHand.y, pose3D.rightHand.z)
                    prop is EquipmentProp.Dumbbell && prop.attachment == HandAttachment.LEFT_ONLY ->
                        out.set(pose3D.leftHand.x, pose3D.leftHand.y, pose3D.leftHand.z)
                    prop is EquipmentProp.Kettlebell && prop.attachment == HandAttachment.RIGHT_ONLY ->
                        out.set(pose3D.rightHand.x, pose3D.rightHand.y, pose3D.rightHand.z)
                    prop is EquipmentProp.Kettlebell && prop.attachment == HandAttachment.LEFT_ONLY ->
                        out.set(pose3D.leftHand.x, pose3D.leftHand.y, pose3D.leftHand.z)
                    else -> out.set(
                        (pose3D.rightHand.x + pose3D.leftHand.x) * 0.5f,
                        (pose3D.rightHand.y + pose3D.leftHand.y) * 0.5f,
                        (pose3D.rightHand.z + pose3D.leftHand.z) * 0.5f
                    )
                }
                true
            }
            MotionPathTarget.FOOT -> {
                out.set(pose3D.rightToe.x, pose3D.rightToe.y, pose3D.rightToe.z)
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
     * Samples 2D and 3D motion-path points plus the peak turnaround index and approach tangent so Canvas
     * can draw a directional chevron at peak transition on paused and reduced-motion frames.
     */
    fun sampleMotionPathData(spec: ExerciseAnimationSpec, sampleCount: Int = 28): MotionPathData {
        if (spec.motionPathTarget == MotionPathTarget.NONE || sampleCount < 2) return MotionPathData()
        val buffer = MutableEvaluatedPose()
        val pose3D = MutablePose3D()
        val joint2D = MutableVec2()
        val joint3D = MutableVec3()
        val points = ArrayList<Vec2>(sampleCount)
        val points3D = ArrayList<Vec3>(sampleCount)
        val canTrackBilateralHand = spec.motionPathTarget == MotionPathTarget.HAND &&
            spec.prop !is EquipmentProp.Barbell &&
            spec.prop !is EquipmentProp.MedBall &&
            (spec.prop !is EquipmentProp.Dumbbell || spec.prop.attachment == HandAttachment.BOTH_HANDS) &&
            (spec.prop !is EquipmentProp.Kettlebell || spec.prop.attachment == HandAttachment.BOTH_HANDS)
        val canTrackBilateralFoot = spec.motionPathTarget == MotionPathTarget.FOOT
        val rightLimb3D = if (canTrackBilateralHand || canTrackBilateralFoot) ArrayList<Vec3>(sampleCount) else null
        val leftLimb3D = if (canTrackBilateralHand || canTrackBilateralFoot) ArrayList<Vec3>(sampleCount) else null
        var hasPropFlight = false

        for (i in 0 until sampleCount) {
            val t = i / sampleCount.toFloat()
            evaluateInto(spec, t, buffer)
            pose3D.liftFrom(buffer, spec.lateral, spec.skeleton)
            if (pose3D.hasPropTarget) hasPropFlight = true
            readDriverJointInto(spec.motionPathTarget, buffer, joint2D)
            readDriverJoint3DInto(spec.motionPathTarget, pose3D, spec.prop, joint3D)
            points.add(joint2D.toVec2())
            points3D.add(joint3D.toVec3())
            if (canTrackBilateralHand) {
                rightLimb3D!!.add(pose3D.rightHand.toVec3())
                leftLimb3D!!.add(pose3D.leftHand.toVec3())
            } else if (canTrackBilateralFoot) {
                rightLimb3D!!.add(pose3D.rightToe.toVec3())
                leftLimb3D!!.add(pose3D.leftToe.toVec3())
            }
        }

        var useBilateral = false
        if (!hasPropFlight && rightLimb3D != null && leftLimb3D != null) {
            var maxAsym = 0f
            var minRz = Float.POSITIVE_INFINITY
            var maxRz = Float.NEGATIVE_INFINITY
            for (i in 0 until sampleCount) {
                val r = rightLimb3D[i]
                val l = leftLimb3D[i]
                val asym = hypot(hypot(r.x - l.x, r.y - l.y), r.z + l.z)
                if (asym > maxAsym) maxAsym = asym
                if (r.z < minRz) minRz = r.z
                if (r.z > maxRz) maxRz = r.z
            }
            val zSweep = maxRz - minRz
            useBilateral = if (canTrackBilateralHand) {
                zSweep > 0.14f || maxAsym > 0.14f
            } else {
                maxAsym > 0.18f
            }
        }

        val finalPrimary3D = if (useBilateral) rightLimb3D!! else points3D
        val finalSecondary3D = if (useBilateral) leftLimb3D!! else emptyList()

        val peakIdx = findPeakExcursionIndex(finalPrimary3D)
        val approachDir3D = computeApproachDir3D(finalPrimary3D, peakIdx)
        val approachDir2D = computeApproachDir2D(points, finalPrimary3D, peakIdx)
        val secondaryPeakIdx = if (useBilateral) findPeakExcursionIndex(finalSecondary3D) else -1
        val secondaryApproachDir3D = if (useBilateral) computeApproachDir3D(finalSecondary3D, secondaryPeakIdx) else Vec3()

        return MotionPathData(
            points = points,
            points3D = finalPrimary3D,
            peakIndex = peakIdx,
            approachDir = approachDir2D,
            approachDir3D = approachDir3D,
            secondaryPoints3D = finalSecondary3D,
            secondaryPeakIndex = secondaryPeakIdx,
            secondaryApproachDir3D = secondaryApproachDir3D,
            isBilateralLimb = useBilateral
        )
    }

    private fun findPeakExcursionIndex(pts: List<Vec3>): Int {
        if (pts.isEmpty()) return -1
        val start = pts.first()
        var peakIdx = 0
        var maxDistSq = -1f
        for (i in 1 until pts.size) {
            val dx = pts[i].x - start.x
            val dy = pts[i].y - start.y
            val dz = pts[i].z - start.z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq > maxDistSq) {
                maxDistSq = dSq
                peakIdx = i
            }
        }
        return peakIdx
    }

    private fun computeApproachDir3D(pts: List<Vec3>, peakIdx: Int): Vec3 {
        if (peakIdx !in pts.indices || pts.size < 2) return Vec3()
        for (back in 1..10) {
            val prevIdx = (peakIdx - back + pts.size) % pts.size
            val dx = pts[peakIdx].x - pts[prevIdx].x
            val dy = pts[peakIdx].y - pts[prevIdx].y
            val dz = pts[peakIdx].z - pts[prevIdx].z
            val len = hypot(hypot(dx, dy), dz)
            if (len > 0.012f || (back >= 4 && len > 0.002f)) {
                return Vec3(dx / len, dy / len, dz / len)
            }
        }
        return Vec3()
    }

    private fun computeApproachDir2D(points: List<Vec2>, points3D: List<Vec3>, peakIdx: Int): Vec2 {
        if (peakIdx !in points.indices) return Vec2()
        for (back in 1..4) {
            val prevIdx = (peakIdx - back + points.size) % points.size
            val dx = points[peakIdx].x - points[prevIdx].x
            val dy = points[peakIdx].y - points[prevIdx].y
            val len = hypot(dx, dy)
            if (len > 0.015f) return Vec2(dx / len, dy / len)
        }
        for (back in 1..10) {
            val prevIdx = (peakIdx - back + points3D.size) % points3D.size
            val dx = points3D[peakIdx].x - points3D[prevIdx].x
            val dy = points3D[peakIdx].y - points3D[prevIdx].y
            val len = hypot(dx, dy)
            if (len > 0.002f) return Vec2(dx / len, dy / len)
            val dz = points3D[peakIdx].z - points3D[prevIdx].z
            val lenZy = hypot(dz, dy)
            if (lenZy > 0.002f) return Vec2(dz / lenZy, dy / lenZy)
        }
        return Vec2()
    }

    /**
     * Resolves the primary inspection time for a given 0-based form cue index.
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
        val minDist = (abs(l1 - l2) * 1.005f).coerceAtLeast(1e-3f)
        val maxDist = (l1 + l2) * 0.9995f
        val d = rawDist.coerceIn(minDist, maxDist)

        val cosAlpha = ((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f)
        val alpha = acos(cosAlpha)
        val baseAngle = atan2(dy, dx)
        val angle1 = baseAngle + bendDir * alpha

        val elbowX = rootX + l1 * cos(angle1)
        val elbowY = rootY + l1 * sin(angle1)
        outElbow.set(elbowX, elbowY)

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
        SegmentEasing.EASE_IN_OUT -> u * u * (3f - 2f * u)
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

    /**
     * Computes a 3D unit vector pointing from the kettlebell handle grip toward the sculpted bell body,
     * smoothly blending between [modeA] and [modeB] by [blend] (0..1) so cleans, presses, and goblet
     * holds transition cleanly between pendulum hang, forearm front-rack pocket, overhead wrist rest,
     * and inverted goblet hold.
     */
    fun computeKettlebellDir3DInto(
        modeA: KettlebellPoseMode,
        modeB: KettlebellPoseMode,
        blend: Float,
        shoulder: MutableVec3,
        elbow: MutableVec3,
        hand: MutableVec3,
        torsoFwd: MutableVec3,
        torsoRight: MutableVec3,
        sideSign: Float,
        outDir: MutableVec3
    ) {
        var ax = 0f; var ay = -1f; var az = 0f
        var bx = 0f; var by = -1f; var bz = 0f

        fun evalSingle(mode: KettlebellPoseMode, isFirst: Boolean) {
            var dx: Float
            var dy: Float
            var dz: Float
            when (mode) {
                KettlebellPoseMode.PENDULUM -> {
                    val rx = hand.x - shoulder.x
                    val ry = hand.y - shoulder.y
                    val rz = hand.z - shoulder.z
                    val aLen = hypot(hypot(rx, ry), rz).coerceAtLeast(1e-3f)
                    val ux = rx / aLen; val uy = ry / aLen; val uz = rz / aLen
                    val rawW = ((rx - 0.08f) / 0.30f).coerceIn(0f, 1f)
                    val w = rawW * rawW * (3f - 2f * rawW)
                    dx = ux * w
                    dy = -1f * (1f - w) + uy * w
                    dz = uz * w
                }
                KettlebellPoseMode.FRONT_RACK -> {
                    // Rests naturally inside the forearm/bicep crook slightly outboard & back toward the anterior delt.
                    val fx = elbow.x - hand.x
                    val fy = elbow.y - hand.y
                    val fz = elbow.z - hand.z
                    val fLen = hypot(hypot(fx, fy), fz).coerceAtLeast(1e-3f)
                    dx = (fx / fLen) * 0.60f - torsoFwd.x * 0.42f + torsoRight.x * (sideSign * 0.32f)
                    dy = (fy / fLen) * 0.60f - torsoFwd.y * 0.42f - 0.25f
                    dz = (fz / fLen) * 0.60f - torsoFwd.z * 0.42f + torsoRight.z * (sideSign * 0.32f)
                }
                KettlebellPoseMode.OVERHEAD -> {
                    // Rests snugly against the posterior forearm/wrist behind the hand in overhead lockout.
                    val fx = elbow.x - hand.x
                    val fy = elbow.y - hand.y
                    val fz = elbow.z - hand.z
                    val fLen = hypot(hypot(fx, fy), fz).coerceAtLeast(1e-3f)
                    dx = (fx / fLen) * 0.70f - torsoFwd.x * 0.52f + torsoRight.x * (sideSign * 0.14f)
                    dy = (fy / fLen) * 0.70f - torsoFwd.y * 0.52f
                    dz = (fz / fLen) * 0.70f - torsoFwd.z * 0.52f + torsoRight.z * (sideSign * 0.14f)
                }
                KettlebellPoseMode.GOBLET -> {
                    // Held by the horns in front of the chest with the heavy bell hanging cleanly down-forward.
                    dx = torsoFwd.x * 0.28f
                    dy = -0.96f
                    dz = torsoFwd.z * 0.28f
                }
            }
            val len = hypot(hypot(dx, dy), dz).coerceAtLeast(1e-4f)
            if (isFirst) {
                ax = dx / len; ay = dy / len; az = dz / len
            } else {
                bx = dx / len; by = dy / len; bz = dz / len
            }
        }

        evalSingle(modeA, true)
        if (modeA == modeB || blend <= 0.001f) {
            outDir.set(ax, ay, az)
            return
        }
        evalSingle(modeB, false)
        val u = blend.coerceIn(0f, 1f)
        val mx = ax + (bx - ax) * u
        val my = ay + (by - ay) * u
        val mz = az + (bz - az) * u
        val mLen = hypot(hypot(mx, my), mz).coerceAtLeast(1e-4f)
        outDir.set(mx / mLen, my / mLen, mz / mLen)
    }

    private fun lerp(a: Float, b: Float, u: Float): Float = a + (b - a) * u

    private fun lerpOptional(a: Float?, b: Float?, fallback: Float, u: Float): Float =
        lerp(a ?: fallback, b ?: fallback, u)

    private fun lerpAngle(a: Float, b: Float, u: Float): Float {
        val diff = ((b - a + 540f) % 360f) - 180f
        return a + diff * u
    }
}
