package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Push, Press, Inverted, Dip, and Burpee animations (9 specs):
 * Push Jerk, Bench Press, HSPU, Handstand Walk, Wall Walk, Ring Dip, Bar Dip, Burpee, Burpee Box Jump-Over.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object PushInvertedAnimations {

    private val feet = setOf(Contact.FEET_FLAT)

    // 1. Barbell Push Jerk (Front-delt rack -> dip -> chin-tuck vertical drive -> punch under -> stand)
    val pushJerkBb: ExerciseAnimationSpec = run {
        val rackStand = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val dip = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 78f, thighRelAngle = 36f,
                lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 2f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val drivePop = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.122f, handTargetY = 1.750f, armBendDir = -1f, footAngle = 0f
        )
        val catchUnder = PoseAngles(
            anchorX = 0f, shinAngle = 76f, thighRelAngle = 48f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.020f, handTargetY = 1.920f, armBendDir = -1f, footAngle = 0f
        )
        val lockoutStand = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -2f,
            handTargetX = 0.025f, handTargetY = 2.020f, armBendDir = -1f, footAngle = 0f
        )
        val lowerPass = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.125f, handTargetY = 1.750f, armBendDir = -1f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "push_jerk_bb",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.90f, maxY = 2.40f),
            teachingFrameT = 0.45f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.155f,
                kneeOutZ = 0.03f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rackStand, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, rackStand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.22f, dip, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.32f, drivePop, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.42f, catchUnder, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, catchUnder, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.64f, lockoutStand, SegmentEasing.HOLD, feet),
                Keyframe(0.74f, lockoutStand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.84f, lowerPass, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.94f, rackStand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, rackStand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.34f, PhaseKey.LOAD, 0.22f, cueIndex = 0),
                PhaseWindow(0.34f, 0.54f, PhaseKey.PUSH, 0.45f, cueIndex = 1),
                PhaseWindow(0.54f, 0.76f, PhaseKey.LOCKOUT, 0.66f, cueIndex = 2),
                PhaseWindow(0.76f, 1.00f, PhaseKey.LOWER, 0.86f, cueIndex = 0)
            )
        )
    }

    // 2. Barbell Bench Press (Supine on 3D Bench + Rack with crisp vertical bar path)
    val benchPress: ExerciseAnimationSpec = run {
        // Bench top at y = 0.44m, supine torso at y = 0.54m, feet planted cleanly on floor (ankle y = 0.11m).
        val lockout = PoseAngles(
            anchorX = 0.08f, anchorY = 0.54f,
            thighRelAngle = 0f, shinAngle = -85f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.42f, handTargetY = 1.09f, armBendDir = -1f
        )
        val touchChest = PoseAngles(
            anchorX = 0.08f, anchorY = 0.54f,
            thighRelAngle = 0f, shinAngle = -85f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.34f, handTargetY = 0.675f, armBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "bench_press",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Barbell(
                plateRadius = 0.215f,
                mount = BarbellMount.HANDS,
                bench = EquipmentProp.Bench(x = -0.10f, length = 1.24f, height = 0.44f, width = 0.32f, hasRack = true)
            ),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 0.96f, maxY = 1.62f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.22f,
                gripHalfWidth = 0.34f,
                elbowFlareZ = 0.16f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, touchChest, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, touchChest, SegmentEasing.BALLISTIC, feet),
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

    // 3. Handstand Push-Up (HSPU against 3D Wall with HANDS_PINNED_INVERTED)
    val hspu: ExerciseAnimationSpec = run {
        val lockout = PoseAngles(
            anchorX = 0.00f, anchorY = 0.57f, handAnchorX = 0.02f,
            shinAngle = 92f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = 1f, footAngle = 0f
        )
        val bottom = PoseAngles(
            anchorX = -0.02f, anchorY = 0.34f, handAnchorX = 0.02f,
            shinAngle = 92f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = 1f, footAngle = 0f
        )
        val hands = setOf(Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "hspu",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.HANDS_PINNED_INVERTED,
            prop = EquipmentProp.Wall(x = -0.26f, height = 2.45f, width = 1.00f),
            viewport = WorldRect(minX = -0.78f, minY = -0.10f, maxX = 0.78f, maxY = 2.38f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.12f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, hands),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, hands),
                Keyframe(0.56f, bottom, SegmentEasing.BALLISTIC, hands),
                Keyframe(0.86f, lockout, SegmentEasing.HOLD, hands),
                Keyframe(1.00f, lockout, SegmentEasing.HOLD, hands)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.70f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.93f, cueIndex = 2)
            )
        )
    }

    // 4. Handstand Walk (Inverted alternating hand steps with slight scissor-leg counterbalance)
    val handstandWalk: ExerciseAnimationSpec = run {
        val stepRightLift = PoseAngles(
            anchorX = 0.00f, anchorY = 0.56f, handAnchorX = 0.00f,
            handTargetX = 0.14f, handTargetY = 0.16f,
            farHandTargetX = -0.10f, farHandTargetY = 0.02f,
            shinAngle = 86f, thighRelAngle = 0f,
            farThighRelAngle = 98f, farShinAngle = 96f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = 1f, farArmBendDir = 1f
        )
        val midBalance = PoseAngles(
            anchorX = 0.03f, anchorY = 0.57f, handAnchorX = 0.03f,
            handTargetX = 0.03f, handTargetY = 0.02f,
            farHandTargetX = 0.03f, farHandTargetY = 0.02f,
            shinAngle = 88f, thighRelAngle = 0f,
            farThighRelAngle = 90f, farShinAngle = 88f,
            lumbarAngle = 87f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = 1f, farArmBendDir = 1f
        )
        val stepLeftLift = PoseAngles(
            anchorX = 0.00f, anchorY = 0.56f, handAnchorX = 0.00f,
            handTargetX = -0.10f, handTargetY = 0.02f,
            farHandTargetX = 0.14f, farHandTargetY = 0.16f,
            shinAngle = 96f, thighRelAngle = 0f,
            farThighRelAngle = 86f, farShinAngle = 84f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = 1f, farArmBendDir = 1f
        )
        val hands = setOf(Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "hswalk",
            cycleDurationMs = 1900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.HANDS_PINNED_INVERTED,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.84f, maxY = 2.38f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.12f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, midBalance, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.25f, stepRightLift, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.50f, midBalance, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.75f, stepLeftLift, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(1.00f, midBalance, SegmentEasing.EASE_IN_OUT, hands)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.18f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.18f, 0.52f, PhaseKey.PUSH, 0.25f, cueIndex = 1),
                PhaseWindow(0.52f, 1.00f, PhaseKey.LOCKOUT, 0.75f, cueIndex = 2)
            )
        )
    }

    // 5. Wall Walk (Push-up start -> walk hands back + feet up wall to chest-to-wall handstand -> walk out)
    val wallWalk: ExerciseAnimationSpec = run {
        // Wall on left at x = -0.82f.
        // Start: prone plank on floor, toes near wall (-0.72), hands at +0.62.
        val plankStart = PoseAngles(
            anchorX = 0.28f, anchorY = 0.44f,
            thighRelAngle = -163f, shinAngle = -163f, footAngle = -75f,
            lumbarAngle = 14f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.76f, handTargetY = 0.02f, armBendDir = -1f
        )
        val climbMid = PoseAngles(
            anchorX = 0.16f, anchorY = 0.82f,
            thighRelAngle = 142f, shinAngle = 142f, footAngle = -140f,
            lumbarAngle = -30f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.50f, handTargetY = 0.02f, armBendDir = -1f
        )
        val wallHandstand = PoseAngles(
            anchorX = -0.48f, anchorY = 1.08f,
            thighRelAngle = 98f, shinAngle = 96f, footAngle = 165f,
            lumbarAngle = -86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.42f, handTargetY = 0.02f, armBendDir = -1f
        )
        val hands = setOf(Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "wall_walk",
            cycleDurationMs = 4200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Wall(x = -0.82f, height = 2.40f, width = 1.00f),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.04f, maxY = 2.32f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.13f, gripHalfWidth = 0.24f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, plankStart, SegmentEasing.HOLD, hands),
                Keyframe(0.10f, plankStart, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.28f, climbMid, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.44f, wallHandstand, SegmentEasing.HOLD, hands),
                Keyframe(0.56f, wallHandstand, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.74f, climbMid, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.90f, plankStart, SegmentEasing.HOLD, hands),
                Keyframe(1.00f, plankStart, SegmentEasing.HOLD, hands)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.58f, 0.90f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.90f, 1.00f, PhaseKey.SET, 0.95f, cueIndex = 0)
            )
        )
    }

    // 6. Ring Dip (OVERHEAD_SUPPORT_IK on Rings: locked support -> deep ring dip -> press to support)
    val ringDip: ExerciseAnimationSpec = run {
        // Rings grip hangs at y = 2.38 - 1.04 - 0.095 = 1.245m.
        // Lockout shoulder at y = 1.79m (dist to grip = 0.545m <= 0.58m); hip = 1.27m; legs tucked slightly behind so feet clear floor cleanly.
        val supportTop = PoseAngles(
            anchorX = 0.00f, anchorY = 1.79f,
            shinAngle = 62f, thighRelAngle = 24f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            propSwingAngle = 0f, armBendDir = -1f, footAngle = -35f
        )
        val dipBottom = PoseAngles(
            anchorX = 0.06f, anchorY = 1.44f,
            shinAngle = 54f, thighRelAngle = 28f,
            lumbarAngle = 74f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            propSwingAngle = -3f, armBendDir = -1f, footAngle = -35f
        )
        val grip = setOf(Contact.RINGS_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "ring_dip",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_SUPPORT_IK,
            prop = EquipmentProp.Rings(anchor = Vec2(0f, 2.38f), strapLength = 1.04f),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.82f, maxY = 2.48f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.25f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, supportTop, SegmentEasing.HOLD, grip),
                Keyframe(0.14f, supportTop, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.42f, dipBottom, SegmentEasing.HOLD, grip),
                Keyframe(0.56f, dipBottom, SegmentEasing.BALLISTIC, grip),
                Keyframe(0.86f, supportTop, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, supportTop, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.70f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.93f, cueIndex = 2)
            )
        )
    }

    // 7. Parallel Bar Dip (OVERHEAD_SUPPORT_IK on 3D DipBars)
    val barDip: ExerciseAnimationSpec = run {
        val supportTop = PoseAngles(
            anchorX = 0.00f, anchorY = 1.80f,
            shinAngle = 64f, thighRelAngle = 22f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            armBendDir = -1f, footAngle = -35f
        )
        val dipBottom = PoseAngles(
            anchorX = 0.06f, anchorY = 1.44f,
            shinAngle = 56f, thighRelAngle = 26f,
            lumbarAngle = 72f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            armBendDir = -1f, footAngle = -35f
        )
        val grip = setOf(Contact.BAR_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "dip_bar",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.OVERHEAD_SUPPORT_IK,
            prop = EquipmentProp.DipBars(x = 0f, height = 1.25f, halfWidth = 0.27f),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.82f, maxY = 2.28f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.27f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, supportTop, SegmentEasing.HOLD, grip),
                Keyframe(0.14f, supportTop, SegmentEasing.EASE_IN_OUT, grip),
                Keyframe(0.42f, dipBottom, SegmentEasing.HOLD, grip),
                Keyframe(0.56f, dipBottom, SegmentEasing.BALLISTIC, grip),
                Keyframe(0.86f, supportTop, SegmentEasing.HOLD, grip),
                Keyframe(1.00f, supportTop, SegmentEasing.HOLD, grip)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.70f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.93f, cueIndex = 2)
            )
        )
    }

    // 8. Burpee (Stand -> squat down -> kick back chest-to-floor -> hop feet in -> jump overhead clap)
    val burpee: ExerciseAnimationSpec = run {
        val stand = PoseAngles(
            anchorX = 0f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.06f, handTargetY = 0.90f, armBendDir = -1f
        )
        val squatHands = PoseAngles(
            anchorX = -0.22f, anchorY = 0.85f,
            thighRelAngle = -54f, shinAngle = -126f, footAngle = 0f,
            lumbarAngle = -33f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.34f, handTargetY = 0.02f, armBendDir = -1f
        )
        val kickBack = PoseAngles(
            anchorX = -0.30f, anchorY = 0.80f,
            thighRelAngle = -142f, shinAngle = -168f, footAngle = -52f,
            lumbarAngle = -30f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.28f, handTargetY = 0.02f, armBendDir = -1f
        )
        val chestFloor = PoseAngles(
            anchorX = -0.34f, anchorY = 0.19f,
            thighRelAngle = -175f, shinAngle = -176f, footAngle = -152f,
            lumbarAngle = 4f, thoracicRelAngle = 4f, neckRelAngle = 6f,
            handTargetX = 0.24f, handTargetY = 0.02f, armBendDir = -1f
        )
        val launchDrive = PoseAngles(
            anchorX = -0.04f, anchorY = 0.94f,
            thighRelAngle = -78f, shinAngle = -96f, footAngle = 0f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.34f, handTargetY = 1.24f, armBendDir = -1f
        )
        val jumpClap = PoseAngles(
            anchorX = 0f, anchorY = 1.22f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = -16f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.06f, handTargetY = 2.14f, armBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "burpee",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.48f, minY = -0.10f, maxX = 0.92f, maxY = 2.42f),
            teachingFrameT = 0.78f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.16f, gripHalfWidth = 0.22f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, feet),
                Keyframe(0.02f, stand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.16f, squatHands, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.24f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.33f, chestFloor, SegmentEasing.HOLD, setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)),
                Keyframe(0.40f, chestFloor, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.49f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.58f, squatHands, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.68f, launchDrive, SegmentEasing.EASE_OUT, emptySet()),
                Keyframe(0.78f, jumpClap, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.89f, launchDrive, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.97f, stand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, stand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.26f, PhaseKey.DESCEND, 0.18f, cueIndex = 0),
                PhaseWindow(0.26f, 0.48f, PhaseKey.BOTTOM, 0.40f, cueIndex = 0),
                PhaseWindow(0.48f, 0.68f, PhaseKey.DRIVE_UP, 0.62f, cueIndex = 1),
                PhaseWindow(0.68f, 0.88f, PhaseKey.JUMP, 0.80f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.LAND, 0.94f, cueIndex = 2)
            )
        )
    }

    // 9. Burpee Box Jump-Over (Burpee facing box -> jump onto box top -> clear step-down and loop)
    val burpeeBoxJumpOver: ExerciseAnimationSpec = run {
        // PlyoBox at x = 0.60f, width = 0.46f (x0 = 0.37, x1 = 0.83), height = 0.46m.
        val faceBox = PoseAngles(
            anchorX = -0.20f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -85f, elbowRelAngle = 10f
        )
        val squatHands = PoseAngles(
            anchorX = -0.32f, anchorY = 0.85f,
            thighRelAngle = -54f, shinAngle = -126f, footAngle = 0f,
            lumbarAngle = -33f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.24f, handTargetY = 0.02f, armBendDir = -1f
        )
        val kickBack = PoseAngles(
            anchorX = -0.40f, anchorY = 0.80f,
            thighRelAngle = -142f, shinAngle = -168f, footAngle = -52f,
            lumbarAngle = -30f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.18f, handTargetY = 0.02f, armBendDir = -1f
        )
        val burpeeFloor = PoseAngles(
            anchorX = -0.44f, anchorY = 0.19f,
            thighRelAngle = -175f, shinAngle = -176f, footAngle = -152f,
            lumbarAngle = 4f, thoracicRelAngle = 4f, neckRelAngle = 6f,
            handTargetX = 0.14f, handTargetY = 0.02f, armBendDir = -1f
        )
        val loadJump = PoseAngles(
            anchorX = -0.26f, anchorY = 0.65f,
            thighRelAngle = -24f, shinAngle = -118f, footAngle = 0f,
            lumbarAngle = 56f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -100f, elbowRelAngle = 20f
        )
        val apexClear = PoseAngles(
            anchorX = 0.24f, anchorY = 1.44f,
            thighRelAngle = -16f, shinAngle = -132f, footAngle = 8f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -40f, elbowRelAngle = 28f
        )
        val landBox = PoseAngles(
            anchorX = 0.42f, anchorY = 1.26f,
            thighRelAngle = -44f, shinAngle = -104f, footAngle = 0f,
            lumbarAngle = 74f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -36f, elbowRelAngle = 22f
        )
        val stepBackApex = PoseAngles(
            anchorX = 0.16f, anchorY = 1.52f,
            thighRelAngle = -24f, shinAngle = -130f, footAngle = 6f,
            lumbarAngle = 78f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -60f, elbowRelAngle = 20f
        )
        ExerciseAnimationSpec(
            exerciseId = "bbjo",
            cycleDurationMs = 3600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.PlyoBox(x = 0.60f, width = 0.46f, height = 0.46f),
            viewport = WorldRect(minX = -1.58f, minY = -0.10f, maxX = 1.18f, maxY = 2.52f),
            teachingFrameT = 0.68f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.16f, gripHalfWidth = 0.22f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, faceBox, SegmentEasing.HOLD, feet),
                Keyframe(0.03f, faceBox, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.12f, squatHands, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.19f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.24f, burpeeFloor, SegmentEasing.HOLD, setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)),
                Keyframe(0.29f, burpeeFloor, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.35f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.43f, squatHands, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.50f, loadJump, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.60f, apexClear, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.675f, landBox, SegmentEasing.HOLD, feet),
                Keyframe(0.75f, landBox, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.85f, stepBackApex, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.94f, faceBox, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, faceBox, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.BOTTOM, 0.28f, cueIndex = 0),
                PhaseWindow(0.34f, 0.50f, PhaseKey.LOAD, 0.47f, cueIndex = 0),
                PhaseWindow(0.50f, 0.64f, PhaseKey.JUMP, 0.58f, cueIndex = 1),
                PhaseWindow(0.64f, 0.78f, PhaseKey.LAND, 0.68f, cueIndex = 2),
                PhaseWindow(0.78f, 1.00f, PhaseKey.STEP_DOWN, 0.88f, cueIndex = 2)
            )
        )
    }

    // 10. Pike Push-Up (Inverted A-frame bodyweight overhead pressing progression toward HSPU)
    val pikePushup: ExerciseAnimationSpec = run {
        // High hips form an A-frame tripod; hands planted at (+0.34, 0.02) and toes anchored behind.
        val top = PoseAngles(
            anchorX = -0.06f, anchorY = 0.91f,
            thighRelAngle = -124f, shinAngle = -124f, footAngle = -34f,
            lumbarAngle = -48f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.34f, handTargetY = 0.02f, armBendDir = -1f
        )
        val bottom = PoseAngles(
            anchorX = -0.01f, anchorY = 0.87f,
            thighRelAngle = -127f, shinAngle = -127f, footAngle = -37f,
            lumbarAngle = -65f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.34f, handTargetY = 0.02f, armBendDir = -1f
        )
        val contacts = setOf(Contact.HANDS_PINNED, Contact.TOES_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "pike_pushup",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.90f, minY = -0.10f, maxX = 0.90f, maxY = 1.40f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.14f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.12f,
                defaultYawDeg = 30f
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
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.71f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.93f, cueIndex = 2)
            )
        )
    }

    // 11. Barbell Split Jerk (Front-delt rack -> dip -> chin-tuck vertical drive -> split catch -> recover)
    val splitJerkBb: ExerciseAnimationSpec = run {
        val rackStand = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val dip = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 78f, thighRelAngle = 36f,
                lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 2f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val drivePop = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.122f, handTargetY = 1.750f, armBendDir = -1f, footAngle = 0f
        )
        val splitCatch = PoseAngles(
            anchorX = 0.34f, shinAngle = 86f, thighRelAngle = 62f,
            farAnchorX = -0.44f, farAnchorY = 0f, farLegBendDir = 1f, farFootAngle = -26f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.025f, handTargetY = 1.800f, armBendDir = -1f, footAngle = 0f
        )
        val lockoutStand = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -2f,
            handTargetX = 0.025f, handTargetY = 2.020f, armBendDir = -1f, footAngle = 0f
        )
        val lowerPass = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 92f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            handTargetX = 0.125f, handTargetY = 1.750f, armBendDir = -1f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "split_jerk_bb",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 2.40f),
            teachingFrameT = 0.45f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = pushJerkBb.lateral.copy(defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rackStand, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, rackStand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.20f, dip, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.30f, drivePop, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.40f, splitCatch, SegmentEasing.HOLD, feet),
                Keyframe(0.52f, splitCatch, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.66f, lockoutStand, SegmentEasing.HOLD, feet),
                Keyframe(0.76f, lockoutStand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, lowerPass, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.95f, rackStand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, rackStand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.10f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.10f, 0.28f, PhaseKey.LOAD, 0.20f, cueIndex = 0),
                PhaseWindow(0.28f, 0.54f, PhaseKey.PUSH, 0.45f, cueIndex = 1),
                PhaseWindow(0.54f, 0.76f, PhaseKey.LOCKOUT, 0.66f, cueIndex = 2),
                PhaseWindow(0.76f, 1.00f, PhaseKey.LOWER, 0.86f, cueIndex = 0)
            )
        )
    }

    // 12. Ring Push-Up (Prone plank pivoting on toes while gripping low gymnastic rings with taut straps)
    val ringPushup: ExerciseAnimationSpec = run {
        val top = PoseAngles(
            anchorX = -0.68f, shinAngle = 27f, thighRelAngle = 0f,
            lumbarAngle = 27f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = 96f, propSwingAngle = 0f, armBendDir = -1f
        )
        val bottom = PoseAngles(
            anchorX = -0.68f, shinAngle = 10f, thighRelAngle = 0f,
            lumbarAngle = 10f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            footAngle = 92f, propSwingAngle = 2f, armBendDir = -1f
        )
        val ringContacts = setOf(Contact.TOES_PINNED, Contact.RINGS_GRIP)
        ExerciseAnimationSpec(
            exerciseId = "ring_pushup",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.TOE_PIVOT_HANDS_IK,
            prop = EquipmentProp.Rings(
                anchor = Vec2(0.64f, 1.26f),
                strapLength = 0.96f,
                ringRadius = 0.09f,
                rigBeamY = 1.30f
            ),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.04f, maxY = 1.44f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.26f,
                elbowFlareZ = 0.12f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, top, SegmentEasing.HOLD, ringContacts),
                Keyframe(0.14f, top, SegmentEasing.EASE_IN_OUT, ringContacts),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, ringContacts),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN_OUT, ringContacts),
                Keyframe(0.86f, top, SegmentEasing.HOLD, ringContacts),
                Keyframe(1.00f, top, SegmentEasing.HOLD, ringContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.71f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.93f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        pushJerkBb,
        splitJerkBb,
        benchPress,
        hspu,
        pikePushup,
        handstandWalk,
        wallWalk,
        ringDip,
        ringPushup,
        barDip,
        burpee,
        burpeeBoxJumpOver
    )
}
