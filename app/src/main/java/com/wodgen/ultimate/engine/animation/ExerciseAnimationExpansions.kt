package com.wodgen.ultimate.engine.animation

/**
 * Pure-Kotlin expansion pack of 14 high-frequency WOD movement animations:
 * - Overhead Presses & Thrusters (5): strict_press_bb, push_press_bb, push_press_db, thruster_bb, db_thruster
 * - Kettlebell & Hinges (4): kb_swing, sdlhp_kb, good_morning_bw, upright_row
 * - Hanging & Floor Core (3): knee_raise, ttb, v_up
 * - Plyometrics (2): box_jump, tuck_jump
 */
internal object ExerciseAnimationExpansions {
    private val sk = ExerciseAnimationArchetypes.defaultSkeleton

    val strictPressBb: ExerciseAnimationSpec = run {
        val rack = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -34f, elbowRelAngle = 150f, footAngle = 0f
        )
        val midPress = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            shoulderAngle = 32f, elbowRelAngle = 64f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            shoulderAngle = 90f, elbowRelAngle = 0f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "strict_press_bb",
            cycleDurationMs = 3000,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.40f),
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
        val rack = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -30f, elbowRelAngle = 152f, footAngle = 0f
        )
        val dip = PoseAngles(
            anchorX = 0f, shinAngle = 75f, thighRelAngle = 30f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -28f, elbowRelAngle = 152f, footAngle = 0f
        )
        val drive = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = 42f, elbowRelAngle = 52f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            shoulderAngle = 90f, elbowRelAngle = 0f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "push_press_bb",
            cycleDurationMs = 2900,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.40f),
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
                Keyframe(0.24f, dip, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.36f, drive, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.46f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.60f, lockout, SegmentEasing.EASE_IN_OUT, feet),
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

    val pushPressDb: ExerciseAnimationSpec = pushPressBb.copy(
        exerciseId = "push_press_db",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z
        ),
        formGuide = FormGuide.NONE,
        lateral = LateralProfile(
            stanceHalfWidth = 0.15f,
            gripHalfWidth = 0.22f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 30f
        )
    )

    val thrusterBb: ExerciseAnimationSpec = run {
        val rackStand = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -16f, elbowRelAngle = 158f, footAngle = 0f
        )
        val squatBottom = PoseAngles(
            anchorX = 0f, shinAngle = 62f, thighRelAngle = 130f,
            lumbarAngle = 63f, thoracicRelAngle = 2f, neckRelAngle = 10f,
            shoulderAngle = -6f, elbowRelAngle = 160f, footAngle = 0f
        )
        val driveLaunch = PoseAngles(
            anchorX = 0f, shinAngle = 84f, thighRelAngle = 24f,
            lumbarAngle = 86f, thoracicRelAngle = 1f, neckRelAngle = 4f,
            shoulderAngle = 38f, elbowRelAngle = 56f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            shoulderAngle = 90f, elbowRelAngle = 0f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "thruster_bb",
            cycleDurationMs = 3400,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.96f, maxY = 2.40f),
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
                Keyframe(0.10f, rackStand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.32f, squatBottom, SegmentEasing.HOLD, feet),
                Keyframe(0.42f, squatBottom, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.56f, driveLaunch, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.68f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.80f, lockout, SegmentEasing.EASE_IN_OUT, feet),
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

    val dbThruster: ExerciseAnimationSpec = thrusterBb.copy(
        exerciseId = "db_thruster",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z
        ),
        lateral = LateralProfile(
            stanceHalfWidth = 0.17f,
            kneeOutZ = 0.045f,
            toeOutZ = 0.035f,
            gripHalfWidth = 0.22f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 30f
        )
    )

    val kbSwing: ExerciseAnimationSpec = run {
        val hike = PoseAngles(
            anchorX = 0f, shinAngle = 82f, thighRelAngle = 56f,
            lumbarAngle = 30f, thoracicRelAngle = 2f, neckRelAngle = 2f,
            shoulderAngle = -112f, elbowRelAngle = 0f, footAngle = 0f
        )
        val snap = PoseAngles(
            anchorX = 0f, shinAngle = 87f, thighRelAngle = 16f,
            lumbarAngle = 76f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -42f, elbowRelAngle = 0f, footAngle = 0f
        )
        val floatTop = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 91f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 6f, elbowRelAngle = 0f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "kb_swing",
            cycleDurationMs = 2300,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Kettlebell(),
            viewport = WorldRect(minX = -0.92f, minY = -0.10f, maxX = 1.06f, maxY = 1.92f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.20f,
                kneeOutZ = 0.04f,
                toeOutZ = 0.03f,
                gripHalfWidth = 0.065f,
                elbowFlareZ = 0.01f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hike, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, hike, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.28f, snap, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.46f, floatTop, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, floatTop, SegmentEasing.EASE_IN, feet),
                Keyframe(0.76f, snap, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.92f, hike, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hike, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.BOTTOM, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.90f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.90f, 1.00f, PhaseKey.BOTTOM, 0.95f, cueIndex = 0)
            )
        )
    }

    val sdlhpKb: ExerciseAnimationSpec = run {
        val sumoBottom = PoseAngles(
            anchorX = 0f, shinAngle = 76f, thighRelAngle = 86f,
            lumbarAngle = 40f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            shoulderAngle = -90f, elbowRelAngle = 0f, footAngle = 0f
        )
        val hipExtend = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -86f, elbowRelAngle = 0f, footAngle = 0f
        )
        val highPull = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -18f, elbowRelAngle = 148f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "sdlhp_kb",
            cycleDurationMs = 2800,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Kettlebell(),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 1.95f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.31f,
                kneeOutZ = 0.08f,
                toeOutZ = 0.07f,
                gripHalfWidth = 0.08f,
                elbowFlareZ = 0.22f,
                defaultYawDeg = 34f
            ),
            keyframes = listOf(
                Keyframe(0.00f, sumoBottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, sumoBottom, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.30f, hipExtend, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.46f, highPull, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, highPull, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.74f, hipExtend, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.88f, sumoBottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, sumoBottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.34f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.34f, 0.58f, PhaseKey.PULL, 0.50f, cueIndex = 2),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val goodMorningBw: ExerciseAnimationSpec = run {
        val tall = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 6f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -105f, elbowRelAngle = -145f, footAngle = 0f
        )
        val mid = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 28f,
            lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -142f, elbowRelAngle = -145f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 85f, thighRelAngle = 48f,
            lumbarAngle = 16f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -178f, elbowRelAngle = -145f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "good_morning_bw",
            cycleDurationMs = 3000,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.92f, maxY = 1.95f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.13f,
                elbowFlareZ = 0.22f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, tall, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, tall, SegmentEasing.EASE_IN, feet),
                Keyframe(0.28f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.44f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, bottom, SegmentEasing.EASE_IN, feet),
                Keyframe(0.74f, mid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, tall, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, tall, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.BOTTOM, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.DRIVE_UP, 0.74f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    val uprightRow: ExerciseAnimationSpec = run {
        val hang = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -86f, elbowRelAngle = 0f, footAngle = 0f
        )
        val topPull = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -20f, elbowRelAngle = 146f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "upright_row",
            cycleDurationMs = 2800,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.195f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.88f, maxY = 1.92f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.21f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hang, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, hang, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.44f, topPull, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, topPull, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.88f, hang, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hang, SegmentEasing.HOLD, feet)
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
            skeleton = sk,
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
        val barAnchor = Vec2(0.06f, 2.38f)
        val archSwing = PoseAngles(
            anchorX = 0.08f, anchorY = 1.83f,
            shinAngle = 104f, thighRelAngle = 0f,
            lumbarAngle = 84f, thoracicRelAngle = 4f, neckRelAngle = 0f,
            footAngle = -30f, armBendDir = -1f
        )
        val midSweep = PoseAngles(
            anchorX = -0.02f, anchorY = 1.85f,
            shinAngle = 176f, thighRelAngle = 4f,
            lumbarAngle = 104f, thoracicRelAngle = -6f, neckRelAngle = -4f,
            footAngle = 20f, armBendDir = -1f
        )
        val barTap = PoseAngles(
            anchorX = -0.09f, anchorY = 1.86f,
            shinAngle = 262f, thighRelAngle = 4f,
            lumbarAngle = 126f, thoracicRelAngle = -14f, neckRelAngle = -6f,
            footAngle = 70f, armBendDir = -1f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "ttb",
            cycleDurationMs = 2700,
            skeleton = sk,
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
                Keyframe(0.12f, archSwing, SegmentEasing.BALLISTIC, grip),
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

    val vUp: ExerciseAnimationSpec = run {
        val hollow = PoseAngles(
            anchorX = 0f, anchorY = 0.085f,
            shinAngle = 4f, thighRelAngle = 8f,
            lumbarAngle = 166f, thoracicRelAngle = 6f, neckRelAngle = -14f,
            shoulderAngle = 176f, elbowRelAngle = 4f, footAngle = -20f
        )
        val pike = PoseAngles(
            anchorX = 0f, anchorY = 0.085f,
            shinAngle = 54f, thighRelAngle = 58f,
            lumbarAngle = 112f, thoracicRelAngle = -14f, neckRelAngle = -8f,
            shoulderAngle = 44f, elbowRelAngle = 6f, footAngle = -10f
        )
        ExerciseAnimationSpec(
            exerciseId = "v_up",
            cycleDurationMs = 2700,
            skeleton = sk,
            anchorMode = AnchorMode.SEATED_HIP_ANCHOR,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.32f, minY = -0.10f, maxX = 1.18f, maxY = 1.24f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.09f,
                kneeOutZ = 0.005f,
                gripHalfWidth = 0.12f,
                elbowFlareZ = 0.01f,
                defaultYawDeg = 24f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hollow, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.14f, hollow, SegmentEasing.BALLISTIC, emptySet()),
                Keyframe(0.44f, pike, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.58f, pike, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.88f, hollow, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, hollow, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.CURL_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.REACH, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val boxJump: ExerciseAnimationSpec = run {
        val box = EquipmentProp.PlyoBox(x = 0.50f, width = 0.50f, height = 0.52f, depth = 0.56f)
        val standFloor = PoseAngles(
            anchorX = -0.32f, anchorY = 0f,
            shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 8f, footAngle = 0f
        )
        val load = PoseAngles(
            anchorX = -0.32f, anchorY = 0f,
            shinAngle = 66f, thighRelAngle = 90f,
            lumbarAngle = 48f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            shoulderAngle = -130f, elbowRelAngle = 14f, footAngle = 0f
        )
        val airPeak = PoseAngles(
            anchorX = 0.06f, anchorY = 0.62f,
            shinAngle = 72f, thighRelAngle = 92f,
            lumbarAngle = 66f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = 32f, elbowRelAngle = 48f, footAngle = -10f
        )
        val landBox = PoseAngles(
            anchorX = 0.48f, anchorY = 0.52f,
            shinAngle = 68f, thighRelAngle = 82f,
            lumbarAngle = 58f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            shoulderAngle = 8f, elbowRelAngle = 16f, footAngle = 0f
        )
        val standBox = PoseAngles(
            anchorX = 0.48f, anchorY = 0.52f,
            shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 8f, footAngle = 0f
        )
        // Clearance hop/step back off the front edge so feet clear box corner (x=0.25, y=0.52) before descending.
        val stepOffClear = PoseAngles(
            anchorX = 0.03f, anchorY = 0.56f,
            shinAngle = 76f, thighRelAngle = 44f,
            lumbarAngle = 74f, thoracicRelAngle = 1f, neckRelAngle = 4f,
            shoulderAngle = -58f, elbowRelAngle = 20f, footAngle = -6f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "box_jump",
            cycleDurationMs = 3400,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = box,
            viewport = WorldRect(minX = -0.98f, minY = -0.10f, maxX = 1.12f, maxY = 2.52f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.15f,
                kneeOutZ = 0.03f,
                gripHalfWidth = 0.21f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 24f
            ),
            keyframes = listOf(
                Keyframe(0.00f, standFloor, SegmentEasing.HOLD, feet),
                Keyframe(0.08f, standFloor, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.20f, load, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.32f, airPeak, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.42f, landBox, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, landBox, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.64f, standBox, SegmentEasing.HOLD, feet),
                Keyframe(0.72f, standBox, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.81f, stepOffClear, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.92f, standFloor, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, standFloor, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.22f, PhaseKey.LOAD, 0.18f, cueIndex = 0),
                PhaseWindow(0.22f, 0.40f, PhaseKey.JUMP, 0.32f, cueIndex = 0),
                PhaseWindow(0.40f, 0.54f, PhaseKey.LAND, 0.44f, cueIndex = 1),
                PhaseWindow(0.54f, 0.74f, PhaseKey.LOCKOUT, 0.66f, cueIndex = 2),
                PhaseWindow(0.74f, 1.00f, PhaseKey.STEP_DOWN, 0.84f, cueIndex = 2)
            )
        )
    }

    val tuckJump: ExerciseAnimationSpec = run {
        val stand = PoseAngles(
            anchorX = 0f, anchorY = 0f,
            shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 8f, footAngle = 0f
        )
        val dip = PoseAngles(
            anchorX = 0f, anchorY = 0f,
            shinAngle = 68f, thighRelAngle = 86f,
            lumbarAngle = 54f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            shoulderAngle = -124f, elbowRelAngle = 14f, footAngle = 0f
        )
        val tuckAir = PoseAngles(
            anchorX = 0f, anchorY = 0.62f,
            shinAngle = 68f, thighRelAngle = 104f,
            lumbarAngle = 76f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            shoulderAngle = -14f, elbowRelAngle = 52f, footAngle = -18f
        )
        val land = PoseAngles(
            anchorX = 0f, anchorY = 0f,
            shinAngle = 68f, thighRelAngle = 82f,
            lumbarAngle = 58f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            shoulderAngle = -20f, elbowRelAngle = 18f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "tuck_jump",
            cycleDurationMs = 2400,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.92f, maxY = 2.24f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.15f,
                kneeOutZ = 0.03f,
                gripHalfWidth = 0.21f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, stand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.24f, dip, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.44f, tuckAir, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.64f, land, SegmentEasing.HOLD, feet),
                Keyframe(0.72f, land, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.90f, stand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, stand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.26f, PhaseKey.LOAD, 0.22f, cueIndex = 0),
                PhaseWindow(0.26f, 0.56f, PhaseKey.JUMP, 0.44f, cueIndex = 1),
                PhaseWindow(0.56f, 0.80f, PhaseKey.LAND, 0.68f, cueIndex = 2),
                PhaseWindow(0.80f, 1.00f, PhaseKey.SET, 0.92f, cueIndex = 0)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        strictPressBb,
        pushPressBb,
        pushPressDb,
        thrusterBb,
        dbThruster,
        kbSwing,
        sdlhpKb,
        goodMorningBw,
        uprightRow,
        kneeRaise,
        toesToBar,
        vUp,
        boxJump,
        tuckJump
    )
}
