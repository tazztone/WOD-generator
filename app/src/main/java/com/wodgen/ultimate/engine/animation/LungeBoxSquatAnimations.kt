package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Lunge, Single-Leg, Wall-Ball, Box-Step, and Cluster animations (10 specs).
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object LungeBoxSquatAnimations {

    private val squatFeet = setOf(Contact.FEET_FLAT)

    // 1. Walking Lunge (Weighted DB)
    val walkingLunge: ExerciseAnimationSpec = run {
        // Near leg steps forward (+X), far leg pinned behind (-X) with trailing knee hovering cleanly above floor.
        val stand = PoseAngles(
            anchorX = 0.04f, shinAngle = 89f, thighRelAngle = 2f,
            farAnchorX = -0.04f, farAnchorY = 0f, farLegBendDir = 1f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -89f, elbowRelAngle = 4f, footAngle = 0f
        )
        val strideIn = PoseAngles(
            anchorX = 0.26f, shinAngle = 86f, thighRelAngle = 46f,
            farAnchorX = -0.26f, farAnchorY = 0f, farLegBendDir = 1f, farFootAngle = -38f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -88f, elbowRelAngle = 4f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0.30f, shinAngle = 86f, thighRelAngle = 92f,
            farAnchorX = -0.35f, farAnchorY = 0f, farLegBendDir = 1f, farFootAngle = -68f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -88f, elbowRelAngle = 4f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "lunge_weighted",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.065f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.95f, minY = -0.10f, maxX = 0.98f, maxY = 1.92f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.14f,
                kneeOutZ = 0.02f,
                gripHalfWidth = 0.27f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.12f, stand, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.28f, strideIn, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN, squatFeet),
                Keyframe(0.72f, strideIn, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.88f, stand, SegmentEasing.HOLD, squatFeet),
                Keyframe(1.00f, stand, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.48f, cueIndex = 1),
                PhaseWindow(0.56f, 0.88f, PhaseKey.DRIVE_UP, 0.72f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    // 2. DB Overhead Lunge
    val ohLungeDb: ExerciseAnimationSpec = walkingLunge.derive(
        exerciseId = "oh_lunge_db",
        cycleDurationMs = 3200,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.064f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.BOTH_HANDS
        ),
        viewport = WorldRect(minX = -0.95f, minY = -0.10f, maxX = 0.98f, maxY = 2.32f),
        motionPathTarget = MotionPathTarget.HIP,
        lateral = walkingLunge.lateral.copy(gripHalfWidth = 0.23f, defaultYawDeg = 30f)
    ) { kf ->
        kf.copy(
            pose = kf.pose.copy(
                lumbarAngle = 90f,
                shoulderAngle = 90f,
                elbowRelAngle = 0f
            )
        )
    }

    // 3. Reverse Lunge (Bodyweight)
    val reverseLunge: ExerciseAnimationSpec = walkingLunge.derive(
        exerciseId = "reverse_lunge",
        cycleDurationMs = 2900,
        prop = EquipmentProp.None,
        lateral = walkingLunge.lateral.copy(gripHalfWidth = 0.20f, defaultYawDeg = 26f)
    ) { kf ->
        val p = kf.pose
        val isDeep = p.thighRelAngle > 60f
        val isMid = p.thighRelAngle in 20f..60f
        kf.copy(
            pose = p.copy(
                anchorX = 0.14f,
                farAnchorX = when {
                    isDeep -> -0.50f
                    isMid -> -0.34f
                    else -> 0.08f
                },
                shoulderAngle = when {
                    isDeep -> -32f
                    isMid -> -55f
                    else -> -84f
                },
                elbowRelAngle = if (isDeep) 95f else if (isMid) 55f else 12f
            )
        )
    }

    // 4. Jumping Lunge (FREE_ROOT_HIP ballistic split switch)
    val jumpingLunge: ExerciseAnimationSpec = run {
        // Right leg forward lunge -> explosive vertical launch switching legs mid-air -> left leg forward lunge -> jump back.
        val rightLunge = PoseAngles(
            anchorX = 0f, anchorY = 0.62f,
            thighRelAngle = -10f, shinAngle = -92f, footAngle = 0f,
            farThighRelAngle = -102f, farShinAngle = -174f, farFootAngle = -42f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -124f, elbowRelAngle = 85f,
            farShoulderAngle = -35f, farElbowRelAngle = 85f
        )
        val launchA = PoseAngles(
            anchorX = 0f, anchorY = 1.20f,
            thighRelAngle = -70f, shinAngle = -114f, footAngle = -14f,
            farThighRelAngle = -104f, farShinAngle = -132f, farFootAngle = -14f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -64f, elbowRelAngle = 80f,
            farShoulderAngle = -108f, farElbowRelAngle = 80f
        )
        val launchB = PoseAngles(
            anchorX = 0f, anchorY = 1.20f,
            thighRelAngle = -104f, shinAngle = -132f, footAngle = -14f,
            farThighRelAngle = -70f, farShinAngle = -114f, farFootAngle = -14f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -108f, elbowRelAngle = 80f,
            farShoulderAngle = -64f, farElbowRelAngle = 80f
        )
        val leftLunge = PoseAngles(
            anchorX = 0f, anchorY = 0.62f,
            thighRelAngle = -102f, shinAngle = -174f, footAngle = -42f,
            farThighRelAngle = -10f, farShinAngle = -92f, farFootAngle = 0f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -35f, elbowRelAngle = 85f,
            farShoulderAngle = -124f, farElbowRelAngle = 85f
        )
        ExerciseAnimationSpec(
            exerciseId = "jumping_lunge",
            cycleDurationMs = 2000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.98f, minY = -0.10f, maxX = 0.98f, maxY = 2.28f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.21f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rightLunge, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.08f, rightLunge, SegmentEasing.EASE_OUT, emptySet()),
                Keyframe(0.25f, launchA, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.42f, leftLunge, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.58f, leftLunge, SegmentEasing.EASE_OUT, emptySet()),
                Keyframe(0.75f, launchB, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.92f, rightLunge, SegmentEasing.HOLD, squatFeet),
                Keyframe(1.00f, rightLunge, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.10f, PhaseKey.LOAD, 0.04f, cueIndex = 0),
                PhaseWindow(0.10f, 0.38f, PhaseKey.JUMP, 0.25f, cueIndex = 1),
                PhaseWindow(0.38f, 0.60f, PhaseKey.LAND, 0.50f, cueIndex = 2),
                PhaseWindow(0.60f, 0.88f, PhaseKey.JUMP, 0.75f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LAND, 0.94f, cueIndex = 2)
            )
        )
    }

    // 5. Pistol Squat (Single-leg full depth with straight extended far leg)
    val pistolSquat: ExerciseAnimationSpec = run {
        val stand = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            farThighRelAngle = -72f, farShinAngle = -76f, farFootAngle = -15f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -76f, elbowRelAngle = 8f, footAngle = 0f
        )
        val mid = PoseAngles(
            anchorX = 0f, shinAngle = 72f, thighRelAngle = 70f,
            farThighRelAngle = -18f, farShinAngle = -16f, farFootAngle = 70f,
            lumbarAngle = 64f, thoracicRelAngle = -4f, neckRelAngle = 6f,
            shoulderAngle = -14f, elbowRelAngle = 4f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 56f, thighRelAngle = 148f,
            farThighRelAngle = -6f, farShinAngle = -4f, farFootAngle = 82f,
            lumbarAngle = 46f, thoracicRelAngle = -8f, neckRelAngle = 10f,
            shoulderAngle = 8f, elbowRelAngle = 2f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "pistol",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.86f, minY = -0.10f, maxX = 1.05f, maxY = 1.92f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.SQUAT_DEPTH_LINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.12f,
                kneeOutZ = 0.02f,
                gripHalfWidth = 0.19f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.14f, stand, SegmentEasing.EASE_IN, squatFeet),
                Keyframe(0.29f, mid, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.43f, bottom, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.57f, bottom, SegmentEasing.EASE_IN, squatFeet),
                Keyframe(0.73f, mid, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.88f, stand, SegmentEasing.HOLD, squatFeet),
                Keyframe(1.00f, stand, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.43f, PhaseKey.DESCEND, 0.29f, cueIndex = 1),
                PhaseWindow(0.43f, 0.57f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.57f, 0.88f, PhaseKey.DRIVE_UP, 0.73f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    // 6. Wall Sit (Isometric 90-degree hold against studio wall with active bracing breath)
    val wallSit: ExerciseAnimationSpec = run {
        // Wall behind athlete at x = -0.56f; back pressed flush against wall, shins vertical, thighs horizontal.
        val holdBase = PoseAngles(
            anchorX = 0.02f, shinAngle = 90f, thighRelAngle = 90f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -72f, elbowRelAngle = 72f, footAngle = 0f
        )
        val holdBrace = PoseAngles(
            anchorX = 0.02f, shinAngle = 88.5f, thighRelAngle = 92.5f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -68f, elbowRelAngle = 74f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "wall_sit",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Wall(x = -0.54f, height = 2.15f, width = 1.00f),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.72f, maxY = 1.75f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.SQUAT_DEPTH_LINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.16f, gripHalfWidth = 0.20f, defaultYawDeg = 30f),
            keyframes = listOf(
                Keyframe(0.00f, holdBase, SegmentEasing.LINEAR, squatFeet),
                Keyframe(0.46f, holdBrace, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.54f, holdBrace, SegmentEasing.LINEAR, squatFeet),
                Keyframe(1.00f, holdBase, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.30f, PhaseKey.SET, 0.15f, cueIndex = 0),
                PhaseWindow(0.30f, 0.72f, PhaseKey.BOTTOM, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.SQUEEZE, 0.86f, cueIndex = 2)
            )
        )
    }

    // 7. Box Step-Up (Clean box-edge clearance + full standing lockout on top)
    val boxStepUp: ExerciseAnimationSpec = run {
        // PlyoBox at x = 0.36, width = 0.52 (x0 = 0.10, x1 = 0.62), height = 0.50m.
        // Athlete lifts knee high with tucked shin behind x0=0.10 before extending foot cleanly over box top.
        val box = EquipmentProp.PlyoBox(x = 0.36f, width = 0.52f, height = 0.50f)
        val hStand = PoseAngles(
            anchorX = -0.34f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 12f
        )
        val hRaise = PoseAngles(
            anchorX = -0.34f, anchorY = 0.95f,
            thighRelAngle = 18f, shinAngle = -135f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -64f, elbowRelAngle = 45f
        )
        val hPlant = PoseAngles(
            anchorX = -0.18f, anchorY = 0.99f,
            thighRelAngle = 10f, shinAngle = -86f, footAngle = 0f,
            farThighRelAngle = -102f, farShinAngle = -102f, farFootAngle = 0f,
            lumbarAngle = 76f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -52f, elbowRelAngle = 55f
        )
        val hDrive = PoseAngles(
            anchorX = 0.06f, anchorY = 1.42f,
            thighRelAngle = -54f, shinAngle = -92f, footAngle = 0f,
            farThighRelAngle = -114f, farShinAngle = -155f, farFootAngle = -45f,
            lumbarAngle = 84f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -70f, elbowRelAngle = 35f
        )
        val hTop = PoseAngles(
            anchorX = 0.34f, anchorY = 1.48f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 12f
        )
        ExerciseAnimationSpec(
            exerciseId = "box_step_up",
            cycleDurationMs = 3100,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = box,
            viewport = WorldRect(minX = -0.86f, minY = -0.10f, maxX = 1.05f, maxY = 2.46f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.15f, gripHalfWidth = 0.21f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, hStand, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.10f, hStand, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.22f, hRaise, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.32f, hPlant, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.42f, hDrive, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.48f, hTop, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.58f, hTop, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.68f, hDrive, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.78f, hPlant, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.86f, hRaise, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.94f, hStand, SegmentEasing.HOLD, squatFeet),
                Keyframe(1.00f, hStand, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.16f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.16f, 0.46f, PhaseKey.DRIVE_UP, 0.34f, cueIndex = 1),
                PhaseWindow(0.46f, 0.60f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 1),
                PhaseWindow(0.60f, 0.90f, PhaseKey.STEP_DOWN, 0.76f, cueIndex = 2),
                PhaseWindow(0.90f, 1.00f, PhaseKey.SET, 0.95f, cueIndex = 0)
            )
        )
    }

    // 8. Box Step-Over (Step onto box, traverse top deck, step down opposite side, and return)
    val boxStepOver: ExerciseAnimationSpec = run {
        // PlyoBox centered at x = 0.0, width = 0.42 (x0 = -0.21, x1 = +0.21), height = 0.44m.
        val leftFloor = PoseAngles(
            anchorX = -0.64f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 12f
        )
        val leftLift = PoseAngles(
            anchorX = -0.60f, anchorY = 0.95f,
            thighRelAngle = 18f, shinAngle = -135f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -68f, elbowRelAngle = 40f
        )
        val leftPlant = PoseAngles(
            anchorX = -0.46f, anchorY = 0.98f,
            thighRelAngle = 8f, shinAngle = -88f, footAngle = 0f,
            farThighRelAngle = -102f, farShinAngle = -102f, farFootAngle = 0f,
            lumbarAngle = 78f, thoracicRelAngle = 0f, neckRelAngle = 3f,
            shoulderAngle = -56f, elbowRelAngle = 48f
        )
        val leftDrive = PoseAngles(
            anchorX = -0.20f, anchorY = 1.38f,
            thighRelAngle = -52f, shinAngle = -92f, footAngle = 0f,
            farThighRelAngle = -114f, farShinAngle = -155f, farFootAngle = -45f,
            lumbarAngle = 84f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -72f, elbowRelAngle = 32f
        )
        val topCenter = PoseAngles(
            anchorX = 0.00f, anchorY = 1.44f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -78f, elbowRelAngle = 24f
        )
        val topEdgeR = PoseAngles(
            anchorX = 0.16f, anchorY = 1.44f,
            thighRelAngle = -52f, shinAngle = -72f, footAngle = 0f,
            farThighRelAngle = -96f, farShinAngle = -100f, farFootAngle = 0f,
            lumbarAngle = 84f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -70f, elbowRelAngle = 32f
        )
        val rightStepOut = PoseAngles(
            anchorX = 0.42f, anchorY = 1.00f,
            thighRelAngle = -68f, shinAngle = -96f, footAngle = 0f,
            farThighRelAngle = -48f, farShinAngle = -168f, farFootAngle = -36f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -64f, elbowRelAngle = 40f
        )
        val rightLiftOff = PoseAngles(
            anchorX = 0.64f, anchorY = 0.96f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -64f, farShinAngle = -168f, farFootAngle = -36f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 1f,
            shoulderAngle = -76f, elbowRelAngle = 24f
        )
        val rightFloor = PoseAngles(
            anchorX = 0.64f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 12f
        )
        ExerciseAnimationSpec(
            exerciseId = "box_step_over",
            cycleDurationMs = 3600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.PlyoBox(x = 0.0f, width = 0.42f, height = 0.44f),
            viewport = WorldRect(minX = -1.12f, minY = -0.10f, maxX = 1.12f, maxY = 2.42f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.15f, gripHalfWidth = 0.21f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, leftFloor, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.03f, leftFloor, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.11f, leftLift, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.17f, leftPlant, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.23f, leftDrive, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.28f, topCenter, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.33f, topEdgeR, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.39f, rightStepOut, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.44f, rightLiftOff, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.50f, rightFloor, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.53f, rightFloor, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.59f, rightLiftOff, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.65f, rightStepOut, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.70f, topEdgeR, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.75f, topCenter, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.80f, leftDrive, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.85f, leftPlant, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.90f, leftLift, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.98f, leftFloor, SegmentEasing.HOLD, squatFeet),
                Keyframe(1.00f, leftFloor, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.14f, 0.34f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.34f, 0.56f, PhaseKey.STEP_DOWN, 0.44f, cueIndex = 2),
                PhaseWindow(0.56f, 0.84f, PhaseKey.DRIVE_UP, 0.76f, cueIndex = 1),
                PhaseWindow(0.84f, 1.00f, PhaseKey.STEP_DOWN, 0.92f, cueIndex = 2)
            )
        )
    }

    // 9. Wall Ball (Deep MedBall squat + ballistic throw to 3D wall target line + smooth catch)
    val wallBall: ExerciseAnimationSpec = run {
        val standHold = PoseAngles(
            anchorX = -0.10f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 89f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.18f, handTargetY = 1.42f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.18f, propTargetY = 1.42f
        )
        val squatBottom = PoseAngles(
            anchorX = -0.10f, shinAngle = 64f, thighRelAngle = 126f,
            lumbarAngle = 66f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.22f, handTargetY = 1.06f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.22f, propTargetY = 1.06f
        )
        val release = PoseAngles(
            anchorX = -0.10f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 10f,
            handTargetX = 0.24f, handTargetY = 1.88f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.30f, propTargetY = 1.96f
        )
        val wallHit = PoseAngles(
            anchorX = -0.10f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.24f, handTargetY = 1.84f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.56f, propTargetY = 2.46f
        )
        val catchDrop = PoseAngles(
            anchorX = -0.10f, shinAngle = 78f, thighRelAngle = 52f,
            lumbarAngle = 76f, thoracicRelAngle = 1f, neckRelAngle = 6f,
            handTargetX = 0.22f, handTargetY = 1.48f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.22f, propTargetY = 1.48f
        )
        ExerciseAnimationSpec(
            exerciseId = "wall_ball",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.MedBall(
                radius = 0.145f,
                wall = EquipmentProp.Wall(x = 0.72f, height = 2.85f, width = 1.10f, targetY = 2.46f)
            ),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.96f, maxY = 2.75f),
            teachingFrameT = 0.36f,
            formGuide = FormGuide.SQUAT_DEPTH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.18f,
                kneeOutZ = 0.045f,
                gripHalfWidth = 0.15f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, standHold, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.10f, standHold, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.32f, squatBottom, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.40f, squatBottom, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.56f, release, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.70f, wallHit, SegmentEasing.EASE_IN, squatFeet),
                Keyframe(0.84f, catchDrop, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.94f, standHold, SegmentEasing.HOLD, squatFeet),
                Keyframe(1.00f, standHold, SegmentEasing.HOLD, squatFeet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.10f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.10f, 0.40f, PhaseKey.BOTTOM, 0.36f, cueIndex = 1),
                PhaseWindow(0.40f, 0.70f, PhaseKey.DRIVE_UP, 0.62f, cueIndex = 2),
                PhaseWindow(0.70f, 0.88f, PhaseKey.LAND, 0.78f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 10. Cluster (Squat Clean from floor with front-delt rack contact -> Thruster overhead lockout)
    val cluster: ExerciseAnimationSpec = run {
        val floorSetup = PoseAngles(
            anchorX = 0f, shinAngle = 78f, thighRelAngle = 98f,
            lumbarAngle = 28f, thoracicRelAngle = 2f, neckRelAngle = 2f,
            handTargetX = 0.115f, handTargetY = 0.240f, armBendDir = -1f, footAngle = 0f
        )
        val extension = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            handTargetX = 0.120f, handTargetY = 1.080f, armBendDir = -1f, footAngle = 0f
        )
        val cleanCatchBottom = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 62f, thighRelAngle = 128f,
                lumbarAngle = 76f, thoracicRelAngle = 2f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val driveMid = PoseAngles(
            anchorX = 0f, shinAngle = 82f, thighRelAngle = 34f,
            lumbarAngle = 88f, thoracicRelAngle = 1f, neckRelAngle = 6f,
            handTargetX = 0.115f, handTargetY = 1.560f, armBendDir = -1f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -2f,
            handTargetX = 0.035f, handTargetY = 2.020f, armBendDir = -1f, footAngle = 0f
        )
        val lowerPass = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 8f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 8f,
            handTargetX = 0.122f, handTargetY = 1.640f, armBendDir = -1f, footAngle = 0f
        )
        val rackReturn = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 86f, thighRelAngle = 16f,
                lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 4f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val passKnee = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 44f,
            lumbarAngle = 54f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.105f, handTargetY = 0.680f, armBendDir = -1f, footAngle = 0f
        )
        val onFloor = setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)
        ExerciseAnimationSpec(
            exerciseId = "cluster",
            cycleDurationMs = 3800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.40f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.165f,
                kneeOutZ = 0.04f,
                gripHalfWidth = 0.26f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(0.09f, floorSetup, SegmentEasing.EASE_IN, squatFeet),
                Keyframe(0.18f, passKnee, SegmentEasing.BALLISTIC, squatFeet),
                Keyframe(0.27f, extension, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.40f, cleanCatchBottom, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.48f, cleanCatchBottom, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.58f, driveMid, SegmentEasing.EASE_OUT, squatFeet),
                Keyframe(0.65f, lockout, SegmentEasing.HOLD, squatFeet),
                Keyframe(0.70f, lockout, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.76f, lowerPass, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.82f, rackReturn, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.91f, passKnee, SegmentEasing.EASE_IN_OUT, squatFeet),
                Keyframe(0.97f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(1.00f, floorSetup, SegmentEasing.HOLD, onFloor)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.34f, PhaseKey.PULL, 0.26f, cueIndex = 0),
                PhaseWindow(0.34f, 0.50f, PhaseKey.BOTTOM, 0.44f, cueIndex = 1),
                PhaseWindow(0.50f, 0.76f, PhaseKey.LOCKOUT, 0.70f, cueIndex = 2),
                PhaseWindow(0.76f, 1.00f, PhaseKey.LOWER, 0.88f, cueIndex = 0)
            )
        )
    }

    // 11. Bulgarian Split Squat (Rear foot laces-down on PlyoBox behind, front foot planted forward)
    val bulgarianSplitSquat: ExerciseAnimationSpec = run {
        val box = EquipmentProp.PlyoBox(x = -0.70f, width = 0.36f, height = 0.42f, depth = 0.52f)
        val top = PoseAngles(
            anchorX = 0.20f, shinAngle = 88f, thighRelAngle = 8f,
            farAnchorX = -0.54f, farAnchorY = 0.50f, farLegBendDir = 1f, farFootAngle = -152f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 14f, footAngle = 0f
        )
        val mid = PoseAngles(
            anchorX = 0.20f, shinAngle = 81f, thighRelAngle = 52f,
            farAnchorX = -0.54f, farAnchorY = 0.44f, farLegBendDir = 1f, farFootAngle = 178f,
            lumbarAngle = 79f, thoracicRelAngle = 1f, neckRelAngle = 2f,
            shoulderAngle = -64f, elbowRelAngle = 36f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0.20f, shinAngle = 74f, thighRelAngle = 96f,
            farAnchorX = -0.54f, farAnchorY = 0.44f, farLegBendDir = 1f, farFootAngle = 172f,
            lumbarAngle = 72f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            shoulderAngle = -44f, elbowRelAngle = 62f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "bulgarian_split_squat",
            cycleDurationMs = 3100,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = box,
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 0.96f, maxY = 1.98f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.14f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, top, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, top, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.28f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN, feet),
                Keyframe(0.72f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.86f, top, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, top, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.DRIVE_UP, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        walkingLunge,
        ohLungeDb,
        reverseLunge,
        bulgarianSplitSquat,
        jumpingLunge,
        pistolSquat,
        wallSit,
        boxStepUp,
        boxStepOver,
        wallBall,
        cluster
    )
}
