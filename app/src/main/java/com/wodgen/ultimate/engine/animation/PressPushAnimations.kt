package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Push, Overhead Press & Thruster movement family pack (6 specs; ready for push jerk, bench press, HSPU, dips, burpees).
 * Overhead barbell/dumbbell presses use world-space Hand/Bar IK with chin-clear vertical paths and zero face/chest collisions.
 */
internal object PressPushAnimations {

    val pushup: ExerciseAnimationSpec = run {
        val top = PoseAngles(
            anchorX = -0.68f, handAnchorX = 0.67f,
            shinAngle = 19.5f, thighRelAngle = 0f,
            lumbarAngle = 19.5f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = 96f, armBendDir = -1f
        )
        val bottom = PoseAngles(
            anchorX = -0.68f, handAnchorX = 0.67f,
            shinAngle = 2.5f, thighRelAngle = 0f,
            lumbarAngle = 2.5f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = 92f, armBendDir = -1f
        )
        val contacts = setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "pushup",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.TOE_PIVOT_HANDS_IK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.98f, minY = -0.10f, maxX = 1.24f, maxY = 1.02f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.095f,
                kneeOutZ = 0.005f,
                toeOutZ = 0.005f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.14f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, top, SegmentEasing.HOLD, contacts),
                Keyframe(0.14f, top, SegmentEasing.EASE_IN_OUT, contacts),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, contacts),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN_OUT, contacts),
                Keyframe(0.86f, top, SegmentEasing.HOLD, contacts),
                Keyframe(1.00f, top, SegmentEasing.HOLD, contacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.48f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.71f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.93f, cueIndex = 2)
            )
        )
    }

    val strictPressBb: ExerciseAnimationSpec = run {
        // World-space Bar IK: exact anterior-deltoid shelf -> chin-tuck vertical clear -> stacked overhead lockout.
        val rack = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val midPress = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.118f, handTargetY = 1.790f, armBendDir = -1f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            handTargetX = 0.035f, handTargetY = 2.040f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "strict_press_bb",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.42f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.05f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rack, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, rack, SegmentEasing.EASE_IN, feet),
                Keyframe(0.28f, midPress, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.44f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, lockout, SegmentEasing.EASE_IN, feet),
                Keyframe(0.74f, midPress, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, rack, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, rack, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PUSH, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val pushPressBb: ExerciseAnimationSpec = run {
        val rack = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val dip = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 75f, thighRelAngle = 30f,
                lumbarAngle = 89f, thoracicRelAngle = 0f, neckRelAngle = 2f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val drive = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.118f, handTargetY = 1.790f, armBendDir = -1f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            handTargetX = 0.035f, handTargetY = 2.040f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "push_press_bb",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.42f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.15f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.05f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rack, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, rack, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.24f, dip, SegmentEasing.EASE_IN, feet),
                Keyframe(0.36f, drive, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.46f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.60f, lockout, SegmentEasing.EASE_IN, feet),
                Keyframe(0.73f, drive, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.86f, rack, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, rack, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.10f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.10f, 0.28f, PhaseKey.LOAD, 0.22f, cueIndex = 0),
                PhaseWindow(0.28f, 0.46f, PhaseKey.PUSH, 0.36f, cueIndex = 1),
                PhaseWindow(0.46f, 0.60f, PhaseKey.LOCKOUT, 0.52f, cueIndex = 2),
                PhaseWindow(0.60f, 0.86f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val pushPressDb: ExerciseAnimationSpec = pushPressBb.derive(
        exerciseId = "push_press_db",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.BOTH_HANDS
        ),
        formGuide = FormGuide.LOCKOUT_STACK,
        lateral = LateralProfile(
            stanceHalfWidth = 0.15f,
            gripHalfWidth = 0.235f,
            elbowFlareZ = 0.05f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val hy = kf.pose.handTargetY ?: 1.5f
        val yaw = when {
            hy > 1.92f -> 80f
            hy > 1.65f -> 64f
            else -> 44f
        }
        kf.copy(pose = kf.pose.copy(dbAxisYawDeg = yaw))
    }

    val thrusterBb: ExerciseAnimationSpec = run {
        // World-space Bar IK keeps bar seated on anterior deltoids through full squat and vertical past chin to lockout.
        val rackStand = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val squatMid = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 74f, thighRelAngle = 64f,
                lumbarAngle = 76f, thoracicRelAngle = 1f, neckRelAngle = 5f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val squatBottom = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 62f, thighRelAngle = 130f,
                lumbarAngle = 66f, thoracicRelAngle = 2f, neckRelAngle = 8f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val driveLaunch = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.118f, handTargetY = 1.790f, armBendDir = -1f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            handTargetX = 0.035f, handTargetY = 2.040f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "thruster_bb",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.96f, maxY = 2.42f),
            teachingFrameT = 0.36f,
            formGuide = FormGuide.SQUAT_DEPTH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.17f,
                kneeOutZ = 0.045f,
                toeOutZ = 0.035f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rackStand, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, rackStand, SegmentEasing.EASE_IN, feet),
                Keyframe(0.21f, squatMid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.32f, squatBottom, SegmentEasing.HOLD, feet),
                Keyframe(0.42f, squatBottom, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.50f, squatMid, SegmentEasing.LINEAR, feet),
                Keyframe(0.58f, driveLaunch, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.68f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.78f, lockout, SegmentEasing.EASE_IN, feet),
                Keyframe(0.86f, driveLaunch, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.94f, rackStand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, rackStand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.10f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.10f, 0.32f, PhaseKey.DESCEND, 0.22f, cueIndex = 0),
                PhaseWindow(0.32f, 0.42f, PhaseKey.BOTTOM, 0.36f, cueIndex = 0),
                PhaseWindow(0.42f, 0.68f, PhaseKey.DRIVE_UP, 0.56f, cueIndex = 1),
                PhaseWindow(0.68f, 0.80f, PhaseKey.LOCKOUT, 0.74f, cueIndex = 2),
                PhaseWindow(0.80f, 1.00f, PhaseKey.LOWER, 0.90f, cueIndex = 0)
            )
        )
    }

    val dbThruster: ExerciseAnimationSpec = thrusterBb.derive(
        exerciseId = "db_thruster",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.BOTH_HANDS
        ),
        lateral = LateralProfile(
            stanceHalfWidth = 0.17f,
            kneeOutZ = 0.045f,
            toeOutZ = 0.035f,
            gripHalfWidth = 0.235f,
            elbowFlareZ = 0.05f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val hy = kf.pose.handTargetY ?: 1.5f
        val yaw = when {
            hy > 1.92f -> 80f
            hy > 1.65f -> 64f
            else -> 42f
        }
        kf.copy(pose = kf.pose.copy(dbAxisYawDeg = yaw))
    }

    val kbPress: ExerciseAnimationSpec = strictPressBb.derive(
        exerciseId = "kb_press",
        cycleDurationMs = 2800,
        prop = EquipmentProp.Kettlebell(
            bodyRadius = 0.086f,
            handleHeight = 0.082f,
            attachment = HandAttachment.RIGHT_ONLY
        ),
        formGuide = FormGuide.LOCKOUT_STACK,
        lateral = LateralProfile(
            stanceHalfWidth = 0.155f,
            gripHalfWidth = 0.22f,
            elbowFlareZ = 0.05f,
            defaultYawDeg = 30f
        )
    ) { kf ->
        val hy = kf.pose.handTargetY ?: 1.5f
        val mode = if (hy > 1.72f) KettlebellPoseMode.OVERHEAD else KettlebellPoseMode.FRONT_RACK
        kf.copy(
            pose = kf.pose.copy(
                farShoulderAngle = -94f,
                farElbowRelAngle = 12f,
                kbPoseMode = mode
            )
        )
    }.copy(
        phases = listOf(
            PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
            PhaseWindow(0.14f, 0.44f, PhaseKey.PUSH, 0.28f, cueIndex = 1),
            PhaseWindow(0.44f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 1),
            PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
            PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
        )
    )

    val dbFloorPress: ExerciseAnimationSpec = run {
        // Supine floor press: hip pinned on floor (matching situp bent-knee angles), natural 58-deg angled grip.
        val lockout = PoseAngles(
            anchorX = 0.04f, anchorY = 0.09f,
            shinAngle = -36f, thighRelAngle = 34f, footAngle = 0f,
            lumbarAngle = 178f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.44f, handTargetY = 0.64f, armBendDir = -1f,
            dbAxisYawDeg = 60f
        )
        val bottom = PoseAngles(
            anchorX = 0.04f, anchorY = 0.09f,
            shinAngle = -36f, thighRelAngle = 34f, footAngle = 0f,
            lumbarAngle = 178f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.38f, handTargetY = 0.34f, armBendDir = -1f,
            dbAxisYawDeg = 54f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "db_floor_press",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.SEATED_HIP_ANCHOR,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.066f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.LATERAL_Z,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 0.96f, maxY = 1.02f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.17f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.10f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.84f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, lockout, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.84f, PhaseKey.PUSH, 0.70f, cueIndex = 2),
                PhaseWindow(0.84f, 1.00f, PhaseKey.LOCKOUT, 0.92f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        pushup,
        strictPressBb,
        pushPressBb,
        pushPressDb,
        kbPress,
        dbFloorPress,
        thrusterBb,
        dbThruster
    )
}
