package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Squat & Lunge movement family pack (currently 7 specs; ready for lunges, pistols, wall sit, step-ups, wall ball).
 */
internal object SquatAnimations {

    val airSquat: ExerciseAnimationSpec = run {
        val stand = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 10f, footAngle = 0f
        )
        val midDown = PoseAngles(
            anchorX = 0f, shinAngle = 74f, thighRelAngle = 64f,
            lumbarAngle = 72f, thoracicRelAngle = 1f, neckRelAngle = 6f,
            shoulderAngle = -28f, elbowRelAngle = 10f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 62f, thighRelAngle = 130f, // hip crease below knee
            lumbarAngle = 56f, thoracicRelAngle = 2f, neckRelAngle = 12f,
            shoulderAngle = 6f, elbowRelAngle = 6f, footAngle = 0f
        )
        val midUp = PoseAngles(
            anchorX = 0f, shinAngle = 75f, thighRelAngle = 60f,
            lumbarAngle = 73f, thoracicRelAngle = 1f, neckRelAngle = 6f,
            shoulderAngle = -30f, elbowRelAngle = 10f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "air_squat",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.92f, maxY = 1.92f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.SQUAT_DEPTH_LINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.17f,
                kneeOutZ = 0.045f,
                toeOutZ = 0.035f,
                gripHalfWidth = 0.21f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, stand, SegmentEasing.EASE_IN, feet),
                Keyframe(0.28f, midDown, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN, feet),
                Keyframe(0.72f, midUp, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, stand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, stand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.48f, cueIndex = 1),
                PhaseWindow(0.56f, 0.88f, PhaseKey.DRIVE_UP, 0.72f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    val backSquat: ExerciseAnimationSpec = airSquat.derive(
        exerciseId = "bs_bb",
        cycleDurationMs = 3300,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.BACK_RACK),
        viewport = WorldRect(minX = -0.90f, minY = -0.10f, maxX = 0.92f, maxY = 2.02f),
        motionPathTarget = MotionPathTarget.HAND,
        lateral = airSquat.lateral.copy(
            gripHalfWidth = 0.35f,
            elbowFlareZ = 0.14f,
            defaultYawDeg = 28f
        )
    ) { kf ->
        val p = kf.pose
        val torso = p.lumbarAngle + p.thoracicRelAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = if (p.lumbarAngle < 80f) p.lumbarAngle + 3f else 87f,
                shoulderAngle = torso - 205f,
                elbowRelAngle = -162f
            )
        )
    }

    val frontSquat: ExerciseAnimationSpec = airSquat.derive(
        exerciseId = "fs_bb",
        cycleDurationMs = 3300,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.FRONT_RACK),
        viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.96f, maxY = 2.02f),
        motionPathTarget = MotionPathTarget.HAND,
        lateral = airSquat.lateral.copy(
            gripHalfWidth = 0.24f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 28f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 9f else p.lumbarAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = 0f,
                elbowRelAngle = 166f
            )
        )
    }

    val overheadSquat: ExerciseAnimationSpec = airSquat.derive(
        exerciseId = "ohs_bb",
        cycleDurationMs = 3400,
        prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
        viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.96f, maxY = 2.42f),
        motionPathTarget = MotionPathTarget.HAND,
        lateral = airSquat.lateral.copy(
            gripHalfWidth = 0.39f,
            elbowFlareZ = 0.20f,
            defaultYawDeg = 32f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 10f else p.lumbarAngle
        val uprightPose = p.copy(lumbarAngle = uprightLumbar, armBendDir = -1f)
        // Lock barbell strictly vertical over midfoot (x = 0.035m) with exact arm-reach height.
        val targetX = 0.035f
        val rackRef = KinematicsEvaluator.computeFrontRackTarget(uprightPose, defaultSkeleton, fwdOffset = 0f, upOffset = 0f)
        val dx = targetX - rackRef.x
        val maxReach = (defaultSkeleton.upperArm + defaultSkeleton.forearm) * 0.965f
        val dy = kotlin.math.sqrt((maxReach * maxReach - dx * dx).coerceAtLeast(0.04f))
        kf.copy(
            pose = uprightPose.copy(
                handTargetX = targetX,
                handTargetY = rackRef.y + dy
            )
        )
    }

    val gobletSquat: ExerciseAnimationSpec = airSquat.derive(
        exerciseId = "goblet",
        cycleDurationMs = 3100,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.VERTICAL_GOBLET,
            attachment = HandAttachment.CENTERED_BOTH
        ),
        lateral = airSquat.lateral.copy(
            gripHalfWidth = 0.075f,
            elbowFlareZ = 0.02f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 7f else p.lumbarAngle
        val torso = uprightLumbar + p.thoracicRelAngle
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = torso - 160f,
                elbowRelAngle = 140f
            )
        )
    }

    val dbFrontSquat: ExerciseAnimationSpec = airSquat.derive(
        exerciseId = "fs_db",
        cycleDurationMs = 3200,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.065f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.INLINE_X,
            attachment = HandAttachment.BOTH_HANDS
        ),
        lateral = airSquat.lateral.copy(
            gripHalfWidth = 0.235f,
            elbowFlareZ = 0.05f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 8f else p.lumbarAngle
        val seated = KinematicsEvaluator.withFrontRackContact(
            p.copy(
                lumbarAngle = uprightLumbar,
                armBendDir = -1f,
                dbAxisYawDeg = 22f,
                dbForearmAlign = 0.42f
            ),
            defaultSkeleton,
            fwdOffset = 0.105f,
            upOffset = 0.048f
        )
        kf.copy(pose = seated)
    }

    val sumoSquat: ExerciseAnimationSpec = airSquat.derive(
        exerciseId = "sumo_squat",
        cycleDurationMs = 3000,
        lateral = LateralProfile(
            stanceHalfWidth = 0.31f,
            kneeOutZ = 0.085f,
            toeOutZ = 0.075f,
            gripHalfWidth = 0.21f,
            elbowFlareZ = 0.03f,
            defaultYawDeg = 34f
        )
    ) { kf ->
        val p = kf.pose
        val uprightLumbar = if (p.lumbarAngle < 80f) p.lumbarAngle + 8f else p.lumbarAngle
        val armAngle = when {
            p.lumbarAngle < 65f -> 10f
            p.lumbarAngle < 80f -> -24f
            else -> p.shoulderAngle
        }
        kf.copy(
            pose = p.copy(
                lumbarAngle = uprightLumbar,
                shoulderAngle = armAngle
            )
        )
    }

    val kbGobletSquat: ExerciseAnimationSpec = gobletSquat.derive(
        exerciseId = "kb_goblet",
        prop = EquipmentProp.Kettlebell(
            bodyRadius = 0.088f,
            handleHeight = 0.085f,
            attachment = HandAttachment.CENTERED_BOTH
        )
    ) { kf ->
        kf.copy(pose = kf.pose.copy(kbPoseMode = KettlebellPoseMode.GOBLET))
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        airSquat,
        backSquat,
        frontSquat,
        overheadSquat,
        gobletSquat,
        kbGobletSquat,
        dbFrontSquat,
        sumoSquat
    )
}
