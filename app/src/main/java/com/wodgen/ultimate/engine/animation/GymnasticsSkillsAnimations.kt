package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Advanced Pull & Gymnastics Skill animations (5 specs):
 * Bar Muscle-Up, Ring Muscle-Up, Rope Climb, Renegade Row, L-Sit.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object GymnasticsSkillsAnimations {

    // 1. Bar Muscle-Up (OVERHEAD_SUPPORT_IK: hollow hang -> explosive hip-to-bar pull -> turnover -> support lockout)
    val barMuscleUp: ExerciseAnimationSpec = run {
        // PullupBar at (0f, 2.08f). Dead hang shoulder at 1.54f (0.54m below bar); support lockout shoulder at 2.58f (0.50m above bar).
        val kipArch = PoseAngles(
            anchorX = -0.02f, anchorY = 1.54f,
            shinAngle = 98f, thighRelAngle = 6f,
            lumbarAngle = 94f, thoracicRelAngle = 2f, neckRelAngle = 0f,
            armBendDir = -1f, footAngle = -10f
        )
        val explosivePull = PoseAngles(
            anchorX = -0.18f, anchorY = 1.94f,
            shinAngle = 78f, thighRelAngle = 4f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            armBendDir = -1f, footAngle = -10f
        )
        val turnoverDip = PoseAngles(
            anchorX = -0.16f, anchorY = 2.22f,
            shinAngle = 78f, thighRelAngle = 14f,
            lumbarAngle = 70f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            armBendDir = -1f, footAngle = -14f
        )
        val supportLockout = PoseAngles(
            anchorX = -0.04f, anchorY = 2.58f,
            shinAngle = 86f, thighRelAngle = 4f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = -1f, footAngle = -10f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "bmu",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_SUPPORT_IK,
            prop = EquipmentProp.PullupBar(anchor = Vec2(0f, 2.08f), rigBeamY = 2.14f),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.88f, maxY = 3.04f),
            teachingFrameT = 0.56f,
            formGuide = FormGuide.CHIN_OVER_BAR,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.08f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, kipArch, SegmentEasing.HOLD, grip),
                Keyframe(0.08f, kipArch, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.26f, explosivePull, SegmentEasing.EASE_OUT, grip),
                Keyframe(0.40f, turnoverDip, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.54f, supportLockout, SegmentEasing.HOLD, grip),
                Keyframe(0.64f, supportLockout, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.75f, turnoverDip, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.85f, explosivePull, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.96f, kipArch, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, kipArch, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.36f, PhaseKey.PULL, 0.28f, cueIndex = 0),
                PhaseWindow(0.36f, 0.50f, PhaseKey.PUSH, 0.42f, cueIndex = 1),
                PhaseWindow(0.50f, 0.68f, PhaseKey.LOCKOUT, 0.58f, cueIndex = 2),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LOWER, 0.82f, cueIndex = 1)
            )
        )
    }

    // 2. Ring Muscle-Up (OVERHEAD_SUPPORT_IK on Rings)
    val ringMuscleUp: ExerciseAnimationSpec = run {
        // Rings grip hangs at y = 2.98 - 0.86 - 0.095 = 2.025m.
        val hang = PoseAngles(
            anchorX = -0.02f, anchorY = 1.54f,
            shinAngle = 96f, thighRelAngle = 6f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 0f,
            propSwingAngle = 1f, armBendDir = -1f, footAngle = -10f
        )
        val highPull = PoseAngles(
            anchorX = -0.18f, anchorY = 1.94f,
            shinAngle = 78f, thighRelAngle = 4f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            propSwingAngle = -2f, armBendDir = -1f, footAngle = -10f
        )
        val catchDip = PoseAngles(
            anchorX = -0.16f, anchorY = 2.22f,
            shinAngle = 76f, thighRelAngle = 16f,
            lumbarAngle = 72f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            propSwingAngle = -1f, armBendDir = -1f, footAngle = -14f
        )
        val supportTop = PoseAngles(
            anchorX = -0.04f, anchorY = 2.56f,
            shinAngle = 86f, thighRelAngle = 4f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            propSwingAngle = 0f, armBendDir = -1f, footAngle = -10f
        )
        val grip = setOf(Contact.RINGS_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "rmu",
            cycleDurationMs = 3500,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_SUPPORT_IK,
            prop = EquipmentProp.Rings(anchor = Vec2(0f, 2.98f), strapLength = 0.86f),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.88f, maxY = 3.12f),
            teachingFrameT = 0.56f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hang, SegmentEasing.HOLD, grip),
                Keyframe(0.08f, hang, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.26f, highPull, SegmentEasing.EASE_OUT, grip),
                Keyframe(0.40f, catchDip, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.54f, supportTop, SegmentEasing.HOLD, grip),
                Keyframe(0.64f, supportTop, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.75f, catchDip, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.85f, highPull, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.96f, hang, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, hang, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.36f, PhaseKey.PULL, 0.28f, cueIndex = 0),
                PhaseWindow(0.36f, 0.50f, PhaseKey.PUSH, 0.42f, cueIndex = 1),
                PhaseWindow(0.50f, 0.68f, PhaseKey.LOCKOUT, 0.58f, cueIndex = 2),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LOWER, 0.82f, cueIndex = 1)
            )
        )
    }

    // 3. Rope Climb (Vertical ClimbingRope with J-hook knee tuck + alternating hand-over-hand climb)
    val ropeClimb: ExerciseAnimationSpec = run {
        // ClimbingRope at x = 0.12f, topY = 2.66f.
        // Athlete grips rope cleanly along x = 0.12f using independent near/far hand IK!
        val lowHang = PoseAngles(
            anchorX = -0.04f, anchorY = 1.50f,
            shinAngle = 86f, thighRelAngle = 6f, footAngle = 0f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.12f, handTargetY = 2.04f, armBendDir = -1f,
            farHandTargetX = 0.12f, farHandTargetY = 1.88f, farArmBendDir = -1f
        )
        val kneeTuckClamp = PoseAngles(
            anchorX = -0.04f, anchorY = 1.62f,
            shinAngle = 65f, thighRelAngle = 110f,
            lumbarAngle = 82f, thoracicRelAngle = -4f, neckRelAngle = 8f,
            handTargetX = 0.12f, handTargetY = 1.98f, armBendDir = -1f,
            farHandTargetX = 0.12f, farHandTargetY = 1.82f, farArmBendDir = -1f
        )
        val reachHighRight = PoseAngles(
            anchorX = -0.02f, anchorY = 1.98f,
            shinAngle = 86f, thighRelAngle = 8f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = 0.12f, handTargetY = 2.50f, armBendDir = -1f,
            farHandTargetX = 0.12f, farHandTargetY = 2.18f, farArmBendDir = -1f
        )
        val climbPeak = PoseAngles(
            anchorX = -0.02f, anchorY = 2.10f,
            shinAngle = 92f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.12f, handTargetY = 2.52f, armBendDir = -1f,
            farHandTargetX = 0.12f, farHandTargetY = 2.40f, farArmBendDir = -1f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "rope_climb",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_BAR_HANG_IK,
            prop = EquipmentProp.ClimbingRope(x = 0.12f, topY = 2.70f),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.82f, maxY = 2.74f),
            teachingFrameT = 0.30f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.08f,
                gripHalfWidth = 0.06f,
                elbowFlareZ = 0.12f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lowHang, SegmentEasing.HOLD, grip),
                Keyframe(0.10f, lowHang, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.28f, kneeTuckClamp, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.46f, reachHighRight, SegmentEasing.EASE_OUT, grip),
                Keyframe(0.56f, climbPeak, SegmentEasing.HOLD, grip),
                Keyframe(0.68f, climbPeak, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.84f, kneeTuckClamp, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.94f, lowHang, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, lowHang, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.38f, PhaseKey.LOAD, 0.28f, cueIndex = 0),
                PhaseWindow(0.38f, 0.66f, PhaseKey.PULL, 0.56f, cueIndex = 1),
                PhaseWindow(0.66f, 1.00f, PhaseKey.LOWER, 0.84f, cueIndex = 2)
            )
        )
    }

    // 4. Renegade Row (Rigid plank on dual floor dumbbells alternating unilateral rows)
    val renegadeRow: ExerciseAnimationSpec = run {
        // Rigid prone plank with toes pinned at x = -0.78, hands gripping floor DBs at (0.48, 0.085) so DB heads clear floor (0.085 - 0.064 > 0).
        val plankBase = PoseAngles(
            anchorX = -0.78f, handAnchorX = 0.48f,
            shinAngle = 21f, thighRelAngle = 0f,
            lumbarAngle = 21f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.48f, handTargetY = 0.085f, armBendDir = -1f,
            farHandTargetX = 0.48f, farHandTargetY = 0.085f, farArmBendDir = -1f,
            footAngle = 72f
        )
        val rowRight = plankBase.copy(
            handTargetX = 0.18f, handTargetY = 0.44f, armBendDir = -1f,
            torsoTwistDeg = -10f
        )
        val rowLeft = plankBase.copy(
            farHandTargetX = 0.18f, farHandTargetY = 0.44f, farArmBendDir = -1f,
            torsoTwistDeg = 10f
        )
        val contacts = setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "renegade",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.TOE_PIVOT_HANDS_IK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.062f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 0.96f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.24f,
                gripHalfWidth = 0.26f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, plankBase, SegmentEasing.HOLD, contacts),
                Keyframe(0.08f, plankBase, SegmentEasing.EASE_IN_OUT, contacts),
                Keyframe(0.24f, rowRight, SegmentEasing.HOLD, contacts),
                Keyframe(0.34f, rowRight, SegmentEasing.EASE_IN_OUT, contacts),
                Keyframe(0.48f, plankBase, SegmentEasing.HOLD, contacts),
                Keyframe(0.52f, plankBase, SegmentEasing.EASE_IN_OUT, contacts),
                Keyframe(0.66f, rowLeft, SegmentEasing.HOLD, contacts),
                Keyframe(0.76f, rowLeft, SegmentEasing.EASE_IN_OUT, contacts),
                Keyframe(0.92f, plankBase, SegmentEasing.HOLD, contacts),
                Keyframe(1.00f, plankBase, SegmentEasing.HOLD, contacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.42f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.SET, 0.50f, cueIndex = 2),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PULL, 0.72f, cueIndex = 1),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 2)
            )
        )
    }

    // 5. L-Sit (OVERHEAD_SUPPORT_IK on 3D parallettes / low DipBars with straight legs lifted at/above 90°)
    val lSit: ExerciseAnimationSpec = run {
        // Low DipBars / parallettes height = 0.50m; locked shoulders at 1.04m -> hip at 0.52m.
        // Legs extended horizontally forward: in OVERHEAD_SUPPORT_IK, knee = hip - thigh*(cos, sin) -> thighRad = 180 deg!
        // Since thighAngle = shinAngle + thighRelAngle, shinAngle = 180f holds parallel and 186f lifts straight legs +6° above parallel.
        val holdBase = PoseAngles(
            anchorX = 0.00f, anchorY = 1.04f,
            shinAngle = 180f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = -1f, footAngle = 72f
        )
        val holdLift = PoseAngles(
            anchorX = 0.00f, anchorY = 1.07f,
            shinAngle = 186f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = -1f, footAngle = 78f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "l_sit",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_SUPPORT_IK,
            prop = EquipmentProp.DipBars(x = 0f, height = 0.50f, halfWidth = 0.27f),
            viewport = WorldRect(minX = -0.50f, minY = -0.06f, maxX = 1.12f, maxY = 1.56f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.09f,
                gripHalfWidth = 0.27f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, holdBase, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.46f, holdLift, SegmentEasing.HOLD, grip),
                Keyframe(0.54f, holdLift, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(1.00f, holdBase, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.30f, PhaseKey.SET, 0.15f, cueIndex = 0),
                PhaseWindow(0.30f, 0.72f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LOCKOUT, 0.86f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        barMuscleUp,
        ringMuscleUp,
        ropeClimb,
        renegadeRow,
        lSit
    )
}
