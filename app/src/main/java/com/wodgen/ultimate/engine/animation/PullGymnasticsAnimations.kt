package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Pull & Gymnastics movement family pack (6 specs; ready for muscle-ups, dips, rope climb, L-sit, HSPU, wall walk).
 */
internal object PullGymnasticsAnimations {

    val ringRow: ExerciseAnimationSpec = run {
        val hang = PoseAngles(
            anchorX = 0.65f, shinAngle = 159f, thighRelAngle = 0f,
            lumbarAngle = 159f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = 69f, propSwingAngle = -4f, armBendDir = -1f
        )
        val top = PoseAngles(
            anchorX = 0.65f, shinAngle = 132f, thighRelAngle = 0f,
            lumbarAngle = 132f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = 42f, propSwingAngle = 3f, armBendDir = -1f
        )
        val grip = setOf(Contact.HEELS_PINNED, Contact.RINGS_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "ring_row",
            cycleDurationMs = 3100,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.HEEL_PIVOT_RING_IK,
            prop = EquipmentProp.Rings(
                anchor = Vec2(-0.28f, 2.30f),
                strapLength = 1.19f,
                ringRadius = 0.09f,
                rigBeamY = 2.36f
            ),
            viewport = WorldRect(minX = -1.16f, minY = -0.10f, maxX = 0.98f, maxY = 2.48f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                kneeOutZ = 0.01f,
                toeOutZ = 0.01f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.07f,
                defaultYawDeg = 24f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hang, SegmentEasing.HOLD, grip),
                Keyframe(0.14f, hang, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.43f, top, SegmentEasing.HOLD, grip),
                Keyframe(0.58f, top, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.90f, hang, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, hang, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 2),
                PhaseWindow(0.14f, 0.43f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.43f, 0.58f, PhaseKey.SQUEEZE, 0.49f, cueIndex = 1),
                PhaseWindow(0.58f, 0.90f, PhaseKey.LOWER, 0.74f, cueIndex = 0),
                PhaseWindow(0.90f, 1.00f, PhaseKey.SET, 0.95f, cueIndex = 2)
            )
        )
    }

    val pullup: ExerciseAnimationSpec = run {
        val barAnchor = Vec2(0.08f, 2.38f)
        val deadHang = PoseAngles(
            anchorX = 0.04f, anchorY = 1.82f,
            shinAngle = 112f, thighRelAngle = -20f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = -25f, armBendDir = -1f
        )
        val midPull = PoseAngles(
            anchorX = -0.04f, anchorY = 2.08f,
            shinAngle = 114f, thighRelAngle = -18f,
            lumbarAngle = 94f, thoracicRelAngle = 2f, neckRelAngle = -2f,
            footAngle = -25f, armBendDir = -1f
        )
        val chinOver = PoseAngles(
            anchorX = -0.08f, anchorY = 2.31f, // chin clearly clears bar at 2.38 with front clearance
            shinAngle = 116f, thighRelAngle = -18f,
            lumbarAngle = 96f, thoracicRelAngle = 3f, neckRelAngle = -4f,
            footAngle = -25f, armBendDir = -1f
        )
        val barGrip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "pullup",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_BAR_HANG_IK,
            prop = EquipmentProp.PullupBar(anchor = barAnchor, rigBeamY = 2.45f),
            viewport = WorldRect(minX = -0.78f, minY = 0.05f, maxX = 0.84f, maxY = 2.76f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.CHIN_OVER_BAR,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.09f,
                kneeOutZ = 0.01f,
                toeOutZ = 0.01f,
                gripHalfWidth = 0.32f,
                elbowFlareZ = 0.12f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, deadHang, SegmentEasing.HOLD, barGrip),
                Keyframe(0.14f, deadHang, SegmentEasing.EASE_IN, barGrip),
                Keyframe(0.29f, midPull, SegmentEasing.EASE_OUT, barGrip),
                Keyframe(0.44f, chinOver, SegmentEasing.HOLD, barGrip),
                Keyframe(0.58f, chinOver, SegmentEasing.EASE_IN, barGrip),
                Keyframe(0.74f, midPull, SegmentEasing.EASE_OUT, barGrip),
                Keyframe(0.88f, deadHang, SegmentEasing.HOLD, barGrip),
                Keyframe(1.00f, deadHang, SegmentEasing.HOLD, barGrip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PULL, 0.29f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val strictPullup: ExerciseAnimationSpec = pullup.derive(
        exerciseId = "strict_pullup",
        cycleDurationMs = 3400
    ) { kf ->
        kf.copy(
            pose = kf.pose.copy(
                shinAngle = 94f,
                thighRelAngle = 0f,
                footAngle = -30f
            )
        )
    }

    val chestToBar: ExerciseAnimationSpec = pullup.derive(
        exerciseId = "c2b",
        cycleDurationMs = 2900,
        viewport = WorldRect(minX = -0.78f, minY = 0.05f, maxX = 0.84f, maxY = 2.86f),
        lateral = pullup.lateral.copy(
            gripHalfWidth = 0.38f,
            elbowFlareZ = 0.14f
        )
    ) { kf ->
        val isPeak = kf.pose.anchorY > 2.25f
        kf.copy(
            pose = kf.pose.copy(
                anchorX = if (isPeak) -0.04f else kf.pose.anchorX,
                anchorY = if (isPeak) 2.42f else kf.pose.anchorY,
                lumbarAngle = if (isPeak) 103f else kf.pose.lumbarAngle,
                thoracicRelAngle = if (isPeak) 4f else kf.pose.thoracicRelAngle,
                neckRelAngle = if (isPeak) -6f else kf.pose.neckRelAngle
            )
        )
    }

    val kneeRaise: ExerciseAnimationSpec = run {
        val barAnchor = Vec2(0.06f, 2.38f)
        val hang = PoseAngles(
            anchorX = 0.04f, anchorY = 1.82f,
            shinAngle = 92f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = -20f, armBendDir = -1f
        )
        val tuck = PoseAngles(
            anchorX = -0.05f, anchorY = 1.83f,
            shinAngle = 74f, thighRelAngle = 132f,
            lumbarAngle = 104f, thoracicRelAngle = -8f, neckRelAngle = -4f,
            footAngle = -15f, armBendDir = -1f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "knee_raise",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_BAR_HANG_IK,
            prop = EquipmentProp.PullupBar(anchor = barAnchor, rigBeamY = 2.45f),
            viewport = WorldRect(minX = -0.82f, minY = 0.05f, maxX = 0.96f, maxY = 2.74f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.09f,
                kneeOutZ = 0.02f,
                gripHalfWidth = 0.30f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hang, SegmentEasing.HOLD, grip),
                Keyframe(0.14f, hang, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.44f, tuck, SegmentEasing.HOLD, grip),
                Keyframe(0.58f, tuck, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.88f, hang, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, hang, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val toesToBar: ExerciseAnimationSpec = run {
        // Calibrated peak compression so toes genuinely reach the pull-up bar at (0.06, 2.38).
        val barAnchor = Vec2(0.06f, 2.38f)
        val archSwing = PoseAngles(
            anchorX = 0.08f, anchorY = 1.83f,
            shinAngle = 104f, thighRelAngle = 0f,
            lumbarAngle = 84f, thoracicRelAngle = 4f, neckRelAngle = 0f,
            footAngle = -30f, armBendDir = -1f
        )
        val midSweep = PoseAngles(
            anchorX = -0.04f, anchorY = 1.85f,
            shinAngle = 186f, thighRelAngle = 2f,
            lumbarAngle = 110f, thoracicRelAngle = -6f, neckRelAngle = -4f,
            footAngle = 0f, armBendDir = -1f
        )
        val barTap = PoseAngles(
            anchorX = -0.14f, anchorY = 1.88f,
            shinAngle = 285f, thighRelAngle = 0f,
            lumbarAngle = 136f, thoracicRelAngle = -10f, neckRelAngle = -6f,
            footAngle = -15f, armBendDir = -1f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "ttb",
            cycleDurationMs = 2700,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_BAR_HANG_IK,
            prop = EquipmentProp.PullupBar(anchor = barAnchor, rigBeamY = 2.45f),
            viewport = WorldRect(minX = -0.88f, minY = 0.05f, maxX = 1.24f, maxY = 2.76f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.08f,
                kneeOutZ = 0.01f,
                gripHalfWidth = 0.30f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 24f
            ),
            keyframes = listOf(
                Keyframe(0.00f, archSwing, SegmentEasing.HOLD, grip),
                Keyframe(0.12f, archSwing, SegmentEasing.EASE_IN, grip),
                Keyframe(0.28f, midSweep, SegmentEasing.EASE_OUT, grip),
                Keyframe(0.45f, barTap, SegmentEasing.HOLD, grip),
                Keyframe(0.56f, barTap, SegmentEasing.EASE_IN, grip),
                Keyframe(0.74f, midSweep, SegmentEasing.EASE_OUT, grip),
                Keyframe(0.90f, archSwing, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, archSwing, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.45f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.45f, 0.58f, PhaseKey.REACH, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.90f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.90f, 1.00f, PhaseKey.SET, 0.95f, cueIndex = 0)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        ringRow,
        pullup,
        strictPullup,
        chestToBar,
        kneeRaise,
        toesToBar
    )
}
