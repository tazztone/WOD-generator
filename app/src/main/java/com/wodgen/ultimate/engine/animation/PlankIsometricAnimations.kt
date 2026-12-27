package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Isometric Plank, Anti-Rotation, Hollow/Arch, and Contralateral Core animations (11 specs):
 * Plank Hold, Side Plank, Copenhagen Plank, Plank Shoulder Taps, Plank with Reach,
 * Hollow Rock, Superman, Dead Bug, Bird Dog, Flutter Kicks, Bicycle Crunch.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object PlankIsometricAnimations {

    private val plankContacts = setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)

    // 1. Forearm Plank Hold (Elbows stacked directly under shoulders, rigid line with subtle pelvic-tuck brace)
    val plankHold: ExerciseAnimationSpec = run {
        val base = PoseAngles(
            anchorX = -0.78f, handAnchorX = 0.89f,
            shinAngle = 11f, thighRelAngle = 0f,
            lumbarAngle = 11f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.89f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.89f, farHandTargetY = 0.02f, farArmBendDir = -1f,
            footAngle = 82f
        )
        val braced = base.copy(
            shinAngle = 12.5f,
            lumbarAngle = 9.5f
        )
        ExerciseAnimationSpec(
            exerciseId = "plank",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.TOE_PIVOT_HANDS_IK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.88f, minY = -0.06f, maxX = 0.98f, maxY = 0.88f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.14f,
                gripHalfWidth = 0.21f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, base, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.46f, braced, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.54f, braced, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(1.00f, base, SegmentEasing.HOLD, plankContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.30f, PhaseKey.SET, 0.15f, cueIndex = 0),
                PhaseWindow(0.30f, 0.72f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LOCKOUT, 0.86f, cueIndex = 2)
            )
        )
    }

    // 2. Side Plank (True 90° 3D bodyRollDeg around diagonal spine axis with grounded feet, forearm stacked under shoulder & top arm on hip)
    val sidePlank: ExerciseAnimationSpec = run {
        // Under spine-axis bodyRollDeg = -90f, the 15.5° diagonal line grounds the bottom foot near y = 0.02m,
        // stacks the bottom elbow directly under the bottom shoulder on the floor, and rests the top arm on the hip.
        val holdLow = PoseAngles(
            anchorX = -0.04f, anchorY = 0.34f,
            thighRelAngle = -164.5f, shinAngle = -164.5f, footAngle = -74.5f,
            lumbarAngle = 15.5f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -162f, elbowRelAngle = 8f,
            farShoulderAngle = -90f, farElbowRelAngle = 0f,
            bodyRollDeg = -90f,
            nearHandZOffset = -0.08f
        )
        val holdHigh = holdLow.copy(
            anchorY = 0.365f,
            thighRelAngle = -163.5f,
            shinAngle = -163.5f,
            footAngle = -73.5f
        )
        ExerciseAnimationSpec(
            exerciseId = "side_plank",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.16f, minY = -0.08f, maxX = 0.92f, maxY = 1.02f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.06f,
                gripHalfWidth = 0.20f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 22f
            ),
            keyframes = listOf(
                Keyframe(0.00f, holdLow, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.46f, holdHigh, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.54f, holdHigh, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(1.00f, holdLow, SegmentEasing.HOLD, plankContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.30f, PhaseKey.SET, 0.15f, cueIndex = 0),
                PhaseWindow(0.30f, 0.72f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LOCKOUT, 0.86f, cueIndex = 2)
            )
        )
    }

    // 3. Copenhagen Plank (90° 3D Side Plank with TOP leg elevated on Bench pad & bottom leg hovering underneath)
    val copenhagenPlank: ExerciseAnimationSpec = run {
        // Bench pad at x = -0.82f, height = 0.54f (pad underside y ≈ 0.475f); top (right) leg rests on top (~0.58m), bottom (left) leg hovers cleanly underneath (~0.30m).
        val holdBase = PoseAngles(
            anchorX = 0.04f, anchorY = 0.45f,
            thighRelAngle = 180f, shinAngle = 180f, footAngle = -90f,
            farThighRelAngle = 178f, farShinAngle = 166f, farFootAngle = -104f,
            lumbarAngle = 0f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -175f, elbowRelAngle = 8f,
            farShoulderAngle = -90f, farElbowRelAngle = 0f,
            bodyRollDeg = -90f,
            nearHandZOffset = -0.09f
        )
        val holdDrive = holdBase.copy(
            anchorY = 0.465f
        )
        ExerciseAnimationSpec(
            exerciseId = "copenhagen_plank",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Bench(x = -0.82f, length = 0.48f, height = 0.54f, width = 0.36f, hasRack = false),
            viewport = WorldRect(minX = -1.16f, minY = -0.08f, maxX = 0.96f, maxY = 1.06f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.13f,
                gripHalfWidth = 0.20f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, holdBase, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.46f, holdDrive, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.54f, holdDrive, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(1.00f, holdBase, SegmentEasing.HOLD, plankContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.30f, PhaseKey.SET, 0.15f, cueIndex = 0),
                PhaseWindow(0.30f, 0.72f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LOCKOUT, 0.86f, cueIndex = 2)
            )
        )
    }

    // 4. Plank Shoulder Taps (High plank crossing each hand across midline to opposite shoulder via near/farHandZOffset)
    val plankShoulderTap: ExerciseAnimationSpec = run {
        val base = PoseAngles(
            anchorX = -0.78f, handAnchorX = 0.46f,
            shinAngle = 20f, thighRelAngle = 0f,
            lumbarAngle = 20f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.46f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.46f, farHandTargetY = 0.02f, farArmBendDir = -1f,
            footAngle = 72f
        )
        val tapRightToLeft = base.copy(
            handTargetX = 0.44f, handTargetY = 0.50f, armBendDir = -1f,
            nearHandZOffset = -0.34f,
            torsoTwistDeg = -6f
        )
        val tapLeftToRight = base.copy(
            farHandTargetX = 0.44f, farHandTargetY = 0.50f, farArmBendDir = -1f,
            farHandZOffset = 0.34f,
            torsoTwistDeg = 6f
        )
        ExerciseAnimationSpec(
            exerciseId = "plank_shoulder_tap",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.TOE_PIVOT_HANDS_IK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.08f, maxX = 0.96f, maxY = 0.94f),
            teachingFrameT = 0.26f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.24f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.05f,
                defaultYawDeg = 34f
            ),
            keyframes = listOf(
                Keyframe(0.00f, base, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.08f, base, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.24f, tapRightToLeft, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.32f, tapRightToLeft, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.50f, base, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.68f, tapLeftToRight, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.76f, tapLeftToRight, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.92f, base, SegmentEasing.HOLD, plankContacts),
                Keyframe(1.00f, base, SegmentEasing.HOLD, plankContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.44f, PhaseKey.REACH, 0.26f, cueIndex = 1),
                PhaseWindow(0.44f, 0.56f, PhaseKey.SET, 0.50f, cueIndex = 2),
                PhaseWindow(0.56f, 0.88f, PhaseKey.REACH, 0.72f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 2)
            )
        )
    }

    // 5. Plank with Reach (High plank alternating full straight-arm forward extensions in line with the ear)
    val plankReach: ExerciseAnimationSpec = run {
        val base = PoseAngles(
            anchorX = -0.78f, handAnchorX = 0.46f,
            shinAngle = 20f, thighRelAngle = 0f,
            lumbarAngle = 20f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.46f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.46f, farHandTargetY = 0.02f, farArmBendDir = -1f,
            footAngle = 72f
        )
        val hoverRight = base.copy(
            handTargetX = 0.47f, handTargetY = 0.12f, armBendDir = -1f
        )
        val reachRight = base.copy(
            handTargetX = 1.12f, handTargetY = 0.73f, armBendDir = -1f
        )
        val hoverLeft = base.copy(
            farHandTargetX = 0.47f, farHandTargetY = 0.12f, farArmBendDir = -1f
        )
        val reachLeft = base.copy(
            farHandTargetX = 1.12f, farHandTargetY = 0.73f, farArmBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "plank_reach",
            cycleDurationMs = 3200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.TOE_PIVOT_HANDS_IK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.08f, maxX = 1.24f, maxY = 1.02f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.23f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, base, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.06f, base, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.11f, hoverRight, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.24f, reachRight, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.30f, reachRight, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.44f, hoverRight, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.49f, base, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.53f, base, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.58f, hoverLeft, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.71f, reachLeft, SegmentEasing.HOLD, plankContacts),
                Keyframe(0.77f, reachLeft, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.91f, hoverLeft, SegmentEasing.EASE_IN_OUT, plankContacts),
                Keyframe(0.96f, base, SegmentEasing.HOLD, plankContacts),
                Keyframe(1.00f, base, SegmentEasing.HOLD, plankContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.44f, PhaseKey.REACH, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.56f, PhaseKey.SET, 0.50f, cueIndex = 2),
                PhaseWindow(0.56f, 0.88f, PhaseKey.REACH, 0.72f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 2)
            )
        )
    }

    // 6. Hollow Rock (Supine rigid banana dish rocking smoothly back & forth)
    val hollowRock: ExerciseAnimationSpec = run {
        // Supine hollow: torso left (-X), legs right (+X), arms overhead left (-X).
        val rockBack = PoseAngles(
            anchorX = 0.04f, anchorY = 0.16f,
            thighRelAngle = 32f, shinAngle = 32f, footAngle = 72f,
            lumbarAngle = 176f, thoracicRelAngle = -14f, neckRelAngle = -10f,
            shoulderAngle = 158f, elbowRelAngle = 0f
        )
        val rockForward = PoseAngles(
            anchorX = -0.04f, anchorY = 0.11f,
            thighRelAngle = 10f, shinAngle = 10f, footAngle = 50f,
            lumbarAngle = 152f, thoracicRelAngle = -16f, neckRelAngle = -10f,
            shoulderAngle = 136f, elbowRelAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "hollow_rock",
            cycleDurationMs = 1800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.22f, minY = -0.10f, maxX = 1.08f, maxY = 1.05f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.09f, gripHalfWidth = 0.16f, defaultYawDeg = 24f),
            keyframes = listOf(
                Keyframe(0.00f, rockBack, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, rockForward, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, rockBack, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.SET, 0.14f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LOCKOUT, 0.84f, cueIndex = 2)
            )
        )
    }

    // 7. Superman (Prone full-body arch lifting arms and straight legs off floor simultaneously)
    val superman: ExerciseAnimationSpec = run {
        val restProne = PoseAngles(
            anchorX = -0.04f, anchorY = 0.14f,
            thighRelAngle = 179f, shinAngle = 179f, footAngle = -145f,
            lumbarAngle = 3f, thoracicRelAngle = 2f, neckRelAngle = 0f,
            shoulderAngle = 2f, elbowRelAngle = 0f
        )
        val fullArch = PoseAngles(
            anchorX = -0.04f, anchorY = 0.14f,
            thighRelAngle = 160f, shinAngle = 158f, footAngle = -165f,
            lumbarAngle = 24f, thoracicRelAngle = 12f, neckRelAngle = 2f,
            shoulderAngle = 38f, elbowRelAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "superman",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.12f, minY = -0.06f, maxX = 1.14f, maxY = 0.94f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.12f, gripHalfWidth = 0.18f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, restProne, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.14f, restProne, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.42f, fullArch, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.58f, fullArch, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.86f, restProne, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, restProne, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 8. Dead Bug (Supine 90/90 tabletop alternating opposite arm & leg extensions)
    val deadBug: ExerciseAnimationSpec = run {
        // Supine on floor: hips at (0.08, 0.13), torso horizontal left (-X), knees bent 90/90 above hips.
        val tabletop = PoseAngles(
            anchorX = 0.08f, anchorY = 0.13f,
            thighRelAngle = 90f, shinAngle = 0f, footAngle = 78f,
            farThighRelAngle = 90f, farShinAngle = 0f, farFootAngle = 78f,
            lumbarAngle = 179f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            shoulderAngle = 90f, elbowRelAngle = 0f,
            farShoulderAngle = 90f, farElbowRelAngle = 0f
        )
        val extendRightArmLeftLeg = tabletop.copy(
            shoulderAngle = 172f, elbowRelAngle = 0f,
            farThighRelAngle = 12f, farShinAngle = 10f, farFootAngle = 75f
        )
        val extendLeftArmRightLeg = tabletop.copy(
            farShoulderAngle = 172f, farElbowRelAngle = 0f,
            thighRelAngle = 12f, shinAngle = 10f, footAngle = 75f
        )
        ExerciseAnimationSpec(
            exerciseId = "dead_bug",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.16f, minY = -0.10f, maxX = 1.16f, maxY = 1.18f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.20f, defaultYawDeg = 32f),
            keyframes = listOf(
                Keyframe(0.00f, tabletop, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.08f, tabletop, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.24f, extendRightArmLeftLeg, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.34f, extendRightArmLeftLeg, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, tabletop, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.68f, extendLeftArmRightLeg, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.78f, extendLeftArmRightLeg, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.92f, tabletop, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, tabletop, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.44f, PhaseKey.REACH, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.56f, PhaseKey.SET, 0.50f, cueIndex = 2),
                PhaseWindow(0.56f, 0.88f, PhaseKey.REACH, 0.72f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 2)
            )
        )
    }

    // 9. Bird Dog (Quadruped hands-and-knees alternating contralateral arm/leg extension)
    val birdDog: ExerciseAnimationSpec = run {
        // Quadruped: hips at (-0.20, 0.54), knees straight down at (-0.20, 0.10), shins back along floor to (-0.63, 0.10).
        // Shoulders at (+0.32, 0.54), hands planted straight down at (+0.32, 0.02) via IK!
        val quadruped = PoseAngles(
            anchorX = -0.20f, anchorY = 0.56f,
            thighRelAngle = -90f, shinAngle = 180f, footAngle = -140f,
            farThighRelAngle = -90f, farShinAngle = 180f, farFootAngle = -140f,
            lumbarAngle = 0f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.32f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.32f, farHandTargetY = 0.02f, farArmBendDir = -1f
        )
        val extendRightArmLeftLeg = quadruped.copy(
            handTargetX = 0.88f, handTargetY = 0.58f, armBendDir = -1f,
            farThighRelAngle = 178f, farShinAngle = 178f, farFootAngle = -140f
        )
        val extendLeftArmRightLeg = quadruped.copy(
            farHandTargetX = 0.88f, farHandTargetY = 0.58f, farArmBendDir = -1f,
            thighRelAngle = 178f, shinAngle = 178f, footAngle = -140f
        )
        val hands = setOf(Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "bird_dog",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.20f, minY = -0.10f, maxX = 1.08f, maxY = 1.15f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.20f, defaultYawDeg = 32f),
            keyframes = listOf(
                Keyframe(0.00f, quadruped, SegmentEasing.HOLD, hands),
                Keyframe(0.08f, quadruped, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.24f, extendRightArmLeftLeg, SegmentEasing.HOLD, hands),
                Keyframe(0.34f, extendRightArmLeftLeg, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.50f, quadruped, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.68f, extendLeftArmRightLeg, SegmentEasing.HOLD, hands),
                Keyframe(0.78f, extendLeftArmRightLeg, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.92f, quadruped, SegmentEasing.HOLD, hands),
                Keyframe(1.00f, quadruped, SegmentEasing.HOLD, hands)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.44f, PhaseKey.REACH, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.56f, PhaseKey.SET, 0.50f, cueIndex = 2),
                PhaseWindow(0.56f, 0.88f, PhaseKey.REACH, 0.72f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 2)
            )
        )
    }

    // 10. Flutter Kicks (Supine hollow with crisp alternating straight-leg scissor kicks)
    val flutterKick: ExerciseAnimationSpec = run {
        val rightUp = PoseAngles(
            anchorX = 0.04f, anchorY = 0.13f,
            thighRelAngle = 42f, shinAngle = 42f, footAngle = 82f,
            farThighRelAngle = 8f, farShinAngle = 8f, farFootAngle = 48f,
            lumbarAngle = 172f, thoracicRelAngle = -14f, neckRelAngle = -12f,
            shoulderAngle = -8f, elbowRelAngle = 6f
        )
        val leftUp = rightUp.copy(
            thighRelAngle = 8f, shinAngle = 8f, footAngle = 48f,
            farThighRelAngle = 42f, farShinAngle = 42f, farFootAngle = 82f
        )
        ExerciseAnimationSpec(
            exerciseId = "flutter_kick",
            cycleDurationMs = 1200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.84f, minY = -0.06f, maxX = 1.16f, maxY = 1.04f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.12f, gripHalfWidth = 0.22f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rightUp, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, leftUp, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, rightUp, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.SET, 0.15f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.DRIVE_UP, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.SQUEEZE, 0.84f, cueIndex = 2)
            )
        )
    }

    // 11. Bicycle Crunch (Supine alternating pedaling legs + 3D torsoTwistDeg rotation)
    val bicycleCrunch: ExerciseAnimationSpec = run {
        val rightKneeIn = PoseAngles(
            anchorX = 0.06f, anchorY = 0.14f,
            thighRelAngle = 112f, shinAngle = 14f, footAngle = 72f,
            farThighRelAngle = 14f, farShinAngle = 12f, farFootAngle = 55f,
            lumbarAngle = 154f, thoracicRelAngle = -20f, neckRelAngle = -14f,
            shoulderAngle = 48f, elbowRelAngle = 120f,
            torsoTwistDeg = -28f
        )
        val leftKneeIn = rightKneeIn.copy(
            thighRelAngle = 14f, shinAngle = 12f, footAngle = 55f,
            farThighRelAngle = 112f, farShinAngle = 14f, farFootAngle = 72f,
            torsoTwistDeg = 28f
        )
        ExerciseAnimationSpec(
            exerciseId = "bicycle_crunch",
            cycleDurationMs = 1800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 1.24f, maxY = 1.12f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.13f,
                gripHalfWidth = 0.14f,
                elbowFlareZ = 0.22f,
                defaultYawDeg = 36f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rightKneeIn, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, leftKneeIn, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, rightKneeIn, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.CURL_UP, 0.16f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.CURL_UP, 0.84f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        plankHold,
        sidePlank,
        copenhagenPlank,
        plankShoulderTap,
        plankReach,
        hollowRock,
        superman,
        deadBug,
        birdDog,
        flutterKick,
        bicycleCrunch
    )
}
