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
 * - Solves pinned ring contacts via closed-form 2-bone IK to the ring bottom rim.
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

        // Solve lower body + ankle/heel/toe split according to anchor mode.
        when (spec.anchorMode) {
            AnchorMode.FEET_PINNED_FK -> {
                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)

                // Flat foot pinned to y = 0 with ankle elevated at skeleton.ankleHeight.
                out.ankle.set(anchorX, sk.ankleHeight)
                out.heel.set(anchorX - sk.heelBack * cosF, -sk.heelBack * sinF)
                out.toe.set(anchorX + sk.toeForward * cosF, sk.toeForward * sinF)
            }

            AnchorMode.HEEL_PIVOT_RING_IK -> {
                // Heel rests pinned on floor at (anchorX, 0f).
                val heelX = anchorX
                val heelY = 0f
                out.heel.set(heelX, heelY)

                val footRad = footAngle * DEG_TO_RAD
                val cosF = cos(footRad)
                val sinF = sin(footRad)

                // Ankle sits along the ankleHeight + heelBack diagonal above the pinned heel.
                val ankleDx = sk.heelBack * cosF - sk.ankleHeight * sinF
                val ankleDy = sk.heelBack * sinF + sk.ankleHeight * cosF
                out.ankle.set(heelX + ankleDx, (heelY + ankleDy).coerceAtLeast(0.02f))
                out.toe.set(
                    heelX + (sk.heelBack + sk.toeForward) * cosF,
                    heelY + (sk.heelBack + sk.toeForward) * sinF
                )
            }
        }

        out.farHeel.set(out.heel.x + FAR_OFFSET_X, out.heel.y + FAR_OFFSET_Y)
        out.farAnkle.set(out.ankle.x + FAR_OFFSET_X, out.ankle.y + FAR_OFFSET_Y)
        out.farToe.set(out.toe.x + FAR_OFFSET_X, out.toe.y + FAR_OFFSET_Y)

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

        // Multi-segment spine: hip -> midSpine -> shoulder -> neckTop -> head.
        val lumbarRad = lumbarAngle * DEG_TO_RAD
        val midSpineX = hipX + sk.lowerSpine * cos(lumbarRad)
        val midSpineY = hipY + sk.lowerSpine * sin(lumbarRad)
        out.midSpine.set(midSpineX, midSpineY)

        val thoracicWorldAngle = lumbarAngle + thoracicRelAngle
        val thoracicRad = thoracicWorldAngle * DEG_TO_RAD
        val shoulderX = midSpineX + sk.upperSpine * cos(thoracicRad)
        val shoulderY = midSpineY + sk.upperSpine * sin(thoracicRad)
        out.shoulder.set(shoulderX, shoulderY)
        out.farShoulder.set(shoulderX + FAR_OFFSET_X, shoulderY + FAR_OFFSET_Y)

        val neckWorldAngle = thoracicWorldAngle + neckRelAngle
        val neckRad = neckWorldAngle * DEG_TO_RAD
        val neckTopX = shoulderX + sk.neck * cos(neckRad)
        val neckTopY = shoulderY + sk.neck * sin(neckRad)
        out.neckTop.set(neckTopX, neckTopY)

        val headX = neckTopX + sk.headOffset * cos(neckRad)
        val headY = neckTopY + sk.headOffset * sin(neckRad)
        out.head.set(headX, headY)

        // Equipment & arms.
        val prop = spec.prop
        if (prop is EquipmentProp.Rings && spec.anchorMode == AnchorMode.HEEL_PIVOT_RING_IK) {
            out.hasRing = true
            out.ringAnchor.copyFrom(prop.anchor)

            // Constant-length taut strap from overhead anchor (0 deg = straight down -90).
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

            // Athlete grips the bottom rim of the ring along the taut strap axis.
            val gripX = ringX + prop.ringRadius * dirX
            val gripY = ringY + prop.ringRadius * dirY
            out.ringGrip.set(gripX, gripY)

            solveTwoBoneIKInto(
                rootX = shoulderX,
                rootY = shoulderY,
                targetX = gripX,
                targetY = gripY,
                l1 = sk.upperArm,
                l2 = sk.forearm,
                bendDir = a.armBendDir,
                outElbow = out.nearElbow,
                outHand = out.nearHand
            )
            solveTwoBoneIKInto(
                rootX = out.farShoulder.x,
                rootY = out.farShoulder.y,
                targetX = gripX + FAR_OFFSET_X,
                targetY = gripY + FAR_OFFSET_Y,
                l1 = sk.upperArm,
                l2 = sk.forearm,
                bendDir = a.armBendDir,
                outElbow = out.farElbow,
                outHand = out.farHand
            )
        } else {
            out.hasRing = false

            // Pure FK arms from shoulder / farShoulder.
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

    /**
     * Pre-samples the spec's primary movement driver joint across [sampleCount] evenly spaced
     * cycle positions so Canvas can render a static faint motion-path arc with zero per-frame eval.
     */
    fun sampleMotionPath(spec: ExerciseAnimationSpec, sampleCount: Int = 28): List<Vec2> {
        if (spec.motionPathTarget == MotionPathTarget.NONE || sampleCount < 2) return emptyList()
        val buffer = MutableEvaluatedPose()
        return List(sampleCount) { i ->
            val t = i / sampleCount.toFloat()
            evaluateInto(spec, t, buffer)
            when (spec.motionPathTarget) {
                MotionPathTarget.HIP -> buffer.hip.toVec2()
                MotionPathTarget.CHEST -> Vec2(
                    (buffer.shoulder.x + buffer.midSpine.x) * 0.5f,
                    (buffer.shoulder.y + buffer.midSpine.y) * 0.5f
                )
                MotionPathTarget.NONE -> Vec2()
            }
        }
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

    private fun lerp(a: Float, b: Float, u: Float): Float = a + (b - a) * u

    private fun lerpAngle(a: Float, b: Float, u: Float): Float {
        val diff = ((b - a + 540f) % 360f) - 180f
        return a + diff * u
    }
}
