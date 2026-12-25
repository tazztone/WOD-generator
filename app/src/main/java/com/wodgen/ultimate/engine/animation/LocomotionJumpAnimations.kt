package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Cardio, Jump Rope, Plyometric, and Crawl Locomotion animations (16 specs):
 * Double Unders, Single Unders, Crossover Jump Rope, Run, High Knees, Butt Kicks, Stair Climb,
 * Shuttle Run, Broad Jump, Pogo Jump, Jumping Jacks, Lateral Hops, Burpee Broad Jump,
 * Inchworm, Bear Crawl, Mountain Climber.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object LocomotionJumpAnimations {

    private val feet = setOf(Contact.FEET_FLAT)

    // 1. Double Unders (Two full 720° rope revolutions per athletic pogo jump)
    val doubleUnders: ExerciseAnimationSpec = run {
        val absorb = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -76f, shinAngle = -104f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -78f, elbowRelAngle = 72f,
            ropePhaseDeg = 0f
        )
        val launch = PoseAngles(
            anchorX = 0f, anchorY = 1.08f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = -20f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -76f, elbowRelAngle = 76f,
            ropePhaseDeg = 180f
        )
        val apex = PoseAngles(
            anchorX = 0f, anchorY = 1.18f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = -24f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -74f, elbowRelAngle = 74f,
            ropePhaseDeg = 360f
        )
        val descend = launch.copy(ropePhaseDeg = 540f)
        val landEnd = absorb.copy(ropePhaseDeg = 720f)
        val takeoffPose = PoseAngles(
            anchorX = 0f, anchorY = 0.996f,
            thighRelAngle = -81.6f, shinAngle = -98.4f, footAngle = -8f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -77.2f, elbowRelAngle = 73.6f,
            ropePhaseDeg = 72f
        )
        val preLandPose = takeoffPose.copy(ropePhaseDeg = 648f)
        ExerciseAnimationSpec(
            exerciseId = "du",
            cycleDurationMs = 950,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.JumpRope(arcRadius = 1.16f, crossover = false),
            viewport = WorldRect(minX = -1.25f, minY = -0.10f, maxX = 1.25f, maxY = 2.38f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.10f,
                gripHalfWidth = 0.30f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, absorb, SegmentEasing.LINEAR, feet),
                Keyframe(0.10f, takeoffPose, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.25f, launch, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.50f, apex, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.75f, descend, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.90f, preLandPose, SegmentEasing.LINEAR, feet),
                Keyframe(1.00f, landEnd, SegmentEasing.LINEAR, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.20f, PhaseKey.LOAD, 0.06f, cueIndex = 0),
                PhaseWindow(0.20f, 0.72f, PhaseKey.JUMP, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LAND, 0.92f, cueIndex = 2)
            )
        )
    }

    // 2. Single Unders (One crisp 360° rope revolution per low pogo hop)
    val singleUnders: ExerciseAnimationSpec = run {
        val absorb = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -76f, shinAngle = -104f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -78f, elbowRelAngle = 70f,
            ropePhaseDeg = 0f
        )
        val apex = PoseAngles(
            anchorX = 0f, anchorY = 1.07f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = -18f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -76f, elbowRelAngle = 72f,
            ropePhaseDeg = 180f
        )
        val landEnd = absorb.copy(ropePhaseDeg = 360f)
        val takeoffPose = PoseAngles(
            anchorX = 0f, anchorY = 0.971f,
            thighRelAngle = -79.4f, shinAngle = -100.6f, footAngle = -4.3f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -77.5f, elbowRelAngle = 70.5f,
            ropePhaseDeg = 43.2f
        )
        val preLandPose = takeoffPose.copy(ropePhaseDeg = 316.8f)
        ExerciseAnimationSpec(
            exerciseId = "su",
            cycleDurationMs = 820,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.JumpRope(arcRadius = 1.14f, crossover = false),
            viewport = WorldRect(minX = -1.24f, minY = -0.10f, maxX = 1.24f, maxY = 2.28f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.10f, gripHalfWidth = 0.30f, defaultYawDeg = 32f),
            keyframes = listOf(
                Keyframe(0.00f, absorb, SegmentEasing.LINEAR, feet),
                Keyframe(0.12f, takeoffPose, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.50f, apex, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.88f, preLandPose, SegmentEasing.LINEAR, feet),
                Keyframe(1.00f, landEnd, SegmentEasing.LINEAR, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.25f, PhaseKey.LOAD, 0.08f, cueIndex = 0),
                PhaseWindow(0.25f, 0.72f, PhaseKey.JUMP, 0.50f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LAND, 0.90f, cueIndex = 2)
            )
        )
    }

    // 3. Crossover Jump Rope (Alternating open hop and crossed-arm 3D hop via near/farHandZOffset)
    val jumpropeCrossover: ExerciseAnimationSpec = run {
        val openLand = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -76f, shinAngle = -104f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -78f, elbowRelAngle = 72f,
            nearHandZOffset = 0f, farHandZOffset = 0f,
            ropePhaseDeg = 0f
        )
        val openApex = openLand.copy(
            anchorY = 1.09f, thighRelAngle = -90f, shinAngle = -90f, footAngle = -20f,
            ropePhaseDeg = 180f
        )
        val crossLand = openLand.copy(
            nearHandZOffset = -0.34f, farHandZOffset = 0.34f,
            ropePhaseDeg = 360f
        )
        val crossApex = openApex.copy(
            nearHandZOffset = -0.38f, farHandZOffset = 0.38f,
            ropePhaseDeg = 540f
        )
        val endLand = openLand.copy(ropePhaseDeg = 720f)
        val openTakeoff = openLand.copy(
            anchorY = 0.976f, thighRelAngle = -79.4f, shinAngle = -100.6f, footAngle = -4.8f,
            ropePhaseDeg = 43.2f
        )
        val openPreLand = openTakeoff.copy(
            nearHandZOffset = -0.258f, farHandZOffset = 0.258f,
            ropePhaseDeg = 316.8f
        )
        val crossTakeoff = openTakeoff.copy(
            nearHandZOffset = -0.350f, farHandZOffset = 0.350f,
            ropePhaseDeg = 403.2f
        )
        val crossPreLand = openTakeoff.copy(
            nearHandZOffset = -0.091f, farHandZOffset = 0.091f,
            ropePhaseDeg = 676.8f
        )
        ExerciseAnimationSpec(
            exerciseId = "jumprope_crossover",
            cycleDurationMs = 1500,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.JumpRope(arcRadius = 1.14f, crossover = true),
            viewport = WorldRect(minX = -1.24f, minY = -0.10f, maxX = 1.24f, maxY = 2.30f),
            teachingFrameT = 0.75f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.10f,
                gripHalfWidth = 0.30f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 56f
            ),
            keyframes = listOf(
                Keyframe(0.00f, openLand, SegmentEasing.LINEAR, feet),
                Keyframe(0.06f, openTakeoff, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.25f, openApex, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.44f, openPreLand, SegmentEasing.LINEAR, feet),
                Keyframe(0.50f, crossLand, SegmentEasing.LINEAR, feet),
                Keyframe(0.56f, crossTakeoff, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.75f, crossApex, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.94f, crossPreLand, SegmentEasing.LINEAR, feet),
                Keyframe(1.00f, endLand, SegmentEasing.LINEAR, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.JUMP, 0.25f, cueIndex = 0),
                PhaseWindow(0.34f, 0.80f, PhaseKey.REACH, 0.75f, cueIndex = 1),
                PhaseWindow(0.80f, 1.00f, PhaseKey.LAND, 0.95f, cueIndex = 2)
            )
        )
    }

    // 4. Run (Cyclic athletic running stride with contralateral arm pump and flight phase)
    val runGait: ExerciseAnimationSpec = run {
        val rightDrive = PoseAngles(
            anchorX = 0f, anchorY = 1.02f,
            thighRelAngle = -34f, shinAngle = -114f, footAngle = 10f,
            farThighRelAngle = -124f, farShinAngle = -168f, farFootAngle = -40f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -132f, elbowRelAngle = 86f,
            farShoulderAngle = -44f, farElbowRelAngle = 92f
        )
        val rightContact = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -78f, shinAngle = -96f, footAngle = 0f,
            farThighRelAngle = -98f, farShinAngle = -152f, farFootAngle = -24f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -88f, elbowRelAngle = 90f,
            farShoulderAngle = -88f, farElbowRelAngle = 90f
        )
        val leftDrive = PoseAngles(
            anchorX = 0f, anchorY = 1.02f,
            thighRelAngle = -124f, shinAngle = -168f, footAngle = -40f,
            farThighRelAngle = -34f, farShinAngle = -114f, farFootAngle = 10f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -44f, elbowRelAngle = 92f,
            farShoulderAngle = -132f, farElbowRelAngle = 86f
        )
        val leftContact = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -98f, shinAngle = -152f, footAngle = -24f,
            farThighRelAngle = -78f, farShinAngle = -96f, farFootAngle = 0f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -88f, elbowRelAngle = 90f,
            farShoulderAngle = -88f, farElbowRelAngle = 90f
        )
        ExerciseAnimationSpec(
            exerciseId = "run",
            cycleDurationMs = 900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 1.98f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.12f, gripHalfWidth = 0.21f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, rightDrive, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.22f, rightContact, SegmentEasing.HOLD, feet),
                Keyframe(0.29f, rightContact, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, leftDrive, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.72f, leftContact, SegmentEasing.HOLD, feet),
                Keyframe(0.79f, leftContact, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, rightDrive, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.DRIVE_UP, 0.10f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.PUSH, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LAND, 0.76f, cueIndex = 2)
            )
        )
    }

    // 5. High Knees (Rapid upright sprint driving alternating knees above hip height)
    val highKnees: ExerciseAnimationSpec = run {
        val rightHigh = PoseAngles(
            anchorX = 0f, anchorY = 0.98f,
            thighRelAngle = 14f, shinAngle = -96f, footAngle = 10f,
            farThighRelAngle = -90f, farShinAngle = -92f, farFootAngle = -14f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -126f, elbowRelAngle = 92f,
            farShoulderAngle = -42f, farElbowRelAngle = 94f
        )
        val midSwitch = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -72f, shinAngle = -102f, footAngle = 0f,
            farThighRelAngle = -72f, farShinAngle = -102f, farFootAngle = 0f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -86f, elbowRelAngle = 90f,
            farShoulderAngle = -86f, farElbowRelAngle = 90f
        )
        val leftHigh = PoseAngles(
            anchorX = 0f, anchorY = 0.98f,
            thighRelAngle = -90f, shinAngle = -92f, footAngle = -14f,
            farThighRelAngle = 14f, farShinAngle = -96f, farFootAngle = 10f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -42f, elbowRelAngle = 94f,
            farShoulderAngle = -126f, farElbowRelAngle = 92f
        )
        ExerciseAnimationSpec(
            exerciseId = "high_knees",
            cycleDurationMs = 820,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.92f, maxY = 1.98f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.13f, gripHalfWidth = 0.21f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rightHigh, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.25f, midSwitch, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, leftHigh, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.75f, midSwitch, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, rightHigh, SegmentEasing.EASE_IN_OUT, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.DRIVE_UP, 0.05f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.DRIVE_UP, 0.505f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LAND, 0.80f, cueIndex = 2)
            )
        )
    }

    // 6. Butt Kicks (Upright cadence snapping alternating heels tightly up to glutes)
    val buttKicks: ExerciseAnimationSpec = run {
        val rightKick = PoseAngles(
            anchorX = 0f, anchorY = 0.97f,
            thighRelAngle = -96f, shinAngle = 150f, footAngle = -135f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -118f, elbowRelAngle = 88f,
            farShoulderAngle = -56f, farElbowRelAngle = 88f
        )
        val midHop = PoseAngles(
            anchorX = 0f, anchorY = 0.96f,
            thighRelAngle = -84f, shinAngle = -114f, footAngle = 0f,
            farThighRelAngle = -84f, farShinAngle = -114f, farFootAngle = 0f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -88f, elbowRelAngle = 86f,
            farShoulderAngle = -88f, farElbowRelAngle = 86f
        )
        val leftKick = PoseAngles(
            anchorX = 0f, anchorY = 0.97f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -96f, farShinAngle = 150f, farFootAngle = -135f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -56f, elbowRelAngle = 88f,
            farShoulderAngle = -118f, farElbowRelAngle = 88f
        )
        ExerciseAnimationSpec(
            exerciseId = "butt_kicks",
            cycleDurationMs = 840,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.84f, maxY = 1.96f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.13f, gripHalfWidth = 0.21f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rightKick, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.25f, midHop, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, leftKick, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.75f, midHop, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, rightKick, SegmentEasing.EASE_IN_OUT, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.PULL, 0.05f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.PULL, 0.505f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LAND, 0.80f, cueIndex = 2)
            )
        )
    }

    // 7. Stair Climb (Alternating athletic climbing march with deliberate knee drive and torso lean)
    val stairClimb: ExerciseAnimationSpec = run {
        val rightClimb = PoseAngles(
            anchorX = 0f, anchorY = 0.98f,
            thighRelAngle = -8f, shinAngle = -92f, footAngle = 0f,
            farThighRelAngle = -98f, farShinAngle = -102f, farFootAngle = 0f,
            lumbarAngle = 78f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -124f, elbowRelAngle = 82f,
            farShoulderAngle = -42f, farElbowRelAngle = 82f
        )
        val midShift = PoseAngles(
            anchorX = 0f, anchorY = 1.02f,
            thighRelAngle = -68f, shinAngle = -92f, footAngle = 0f,
            farThighRelAngle = -72f, farShinAngle = -98f, farFootAngle = 0f,
            lumbarAngle = 80f, thoracicRelAngle = 0f, neckRelAngle = 3f,
            shoulderAngle = -84f, elbowRelAngle = 80f,
            farShoulderAngle = -84f, farElbowRelAngle = 80f
        )
        val leftClimb = PoseAngles(
            anchorX = 0f, anchorY = 0.98f,
            thighRelAngle = -98f, shinAngle = -102f, footAngle = 0f,
            farThighRelAngle = -8f, farShinAngle = -92f, farFootAngle = 0f,
            lumbarAngle = 78f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -42f, elbowRelAngle = 82f,
            farShoulderAngle = -124f, farElbowRelAngle = 82f
        )
        ExerciseAnimationSpec(
            exerciseId = "stair_climb",
            cycleDurationMs = 1250,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.86f, minY = -0.10f, maxX = 0.92f, maxY = 2.00f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.21f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rightClimb, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.25f, midShift, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.50f, leftClimb, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.75f, midShift, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(1.00f, rightClimb, SegmentEasing.EASE_IN_OUT, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.DRIVE_UP, 0.05f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.DRIVE_UP, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LOCKOUT, 0.78f, cueIndex = 2)
            )
        )
    }

    // 8. Shuttle Run (Sprint acceleration -> low floor touch plant -> explosive turnaround sprint)
    val shuttleRun: ExerciseAnimationSpec = run {
        val startSprint = PoseAngles(
            anchorX = -0.46f, anchorY = 0.96f,
            thighRelAngle = -42f, shinAngle = -114f, footAngle = 6f,
            farThighRelAngle = -122f, farShinAngle = -152f, farFootAngle = -28f,
            lumbarAngle = 74f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            shoulderAngle = -128f, elbowRelAngle = 86f,
            farShoulderAngle = -42f, farElbowRelAngle = 88f
        )
        val strideMid = PoseAngles(
            anchorX = 0.02f, anchorY = 1.00f,
            thighRelAngle = -118f, shinAngle = -152f, footAngle = -24f,
            farThighRelAngle = -40f, farShinAngle = -112f, farFootAngle = 8f,
            lumbarAngle = 76f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -44f, elbowRelAngle = 88f,
            farShoulderAngle = -128f, farElbowRelAngle = 86f
        )
        val brakeMid = PoseAngles(
            anchorX = 0.20f, anchorY = 0.84f,
            thighRelAngle = -68f, shinAngle = -138f, footAngle = 0f,
            farThighRelAngle = -76f, farShinAngle = -140f, farFootAngle = 0f,
            lumbarAngle = 32f, thoracicRelAngle = 0f, neckRelAngle = 10f,
            shoulderAngle = -88f, elbowRelAngle = 58f,
            farShoulderAngle = -130f, farElbowRelAngle = 58f
        )
        val lineTouch = PoseAngles(
            anchorX = 0.36f, anchorY = 0.605f,
            thighRelAngle = -30f, shinAngle = -134f, footAngle = 0f,
            farThighRelAngle = -108f, farShinAngle = -170f, farFootAngle = -35f,
            lumbarAngle = -2f, thoracicRelAngle = 0f, neckRelAngle = 12f,
            handTargetX = 0.84f, handTargetY = 0.02f, armBendDir = -1f,
            farShoulderAngle = -132f, farElbowRelAngle = 30f
        )
        val midRise = PoseAngles(
            anchorX = 0.16f, anchorY = 0.84f,
            thighRelAngle = -46f, shinAngle = -110f, footAngle = 0f,
            farThighRelAngle = -112f, farShinAngle = -154f, farFootAngle = -10f,
            lumbarAngle = 36f, thoracicRelAngle = 0f, neckRelAngle = 8f,
            shoulderAngle = -110f, elbowRelAngle = 76f,
            farShoulderAngle = -94f, farElbowRelAngle = 55f
        )
        val driveBack = PoseAngles(
            anchorX = -0.04f, anchorY = 0.93f,
            thighRelAngle = -68f, shinAngle = -96f, footAngle = 0f,
            farThighRelAngle = -112f, farShinAngle = -140f, farFootAngle = -20f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -110f, elbowRelAngle = 80f,
            farShoulderAngle = -56f, farElbowRelAngle = 80f
        )
        ExerciseAnimationSpec(
            exerciseId = "shuttle_run",
            cycleDurationMs = 2400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.06f, minY = -0.10f, maxX = 1.06f, maxY = 1.98f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.21f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, startSprint, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.24f, strideMid, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.35f, brakeMid, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.46f, lineTouch, SegmentEasing.HOLD, setOf(Contact.FEET_FLAT, Contact.HANDS_PINNED)),
                Keyframe(0.54f, lineTouch, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.65f, midRise, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.76f, driveBack, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.84f, driveBack, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, startSprint, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.36f, PhaseKey.DRIVE_UP, 0.22f, cueIndex = 0),
                PhaseWindow(0.36f, 0.58f, PhaseKey.BOTTOM, 0.48f, cueIndex = 1),
                PhaseWindow(0.58f, 1.00f, PhaseKey.PUSH, 0.78f, cueIndex = 2)
            )
        )
    }

    // 9. Broad Jump (Deep arm-swing load -> explosive forward flight -> soft absorbed landing -> reset)
    val broadJump: ExerciseAnimationSpec = run {
        val standStart = PoseAngles(
            anchorX = -0.44f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 10f
        )
        val loadMid = PoseAngles(
            anchorX = -0.48f, anchorY = 0.88f,
            thighRelAngle = -58f, shinAngle = -107f, footAngle = 0f,
            lumbarAngle = 67f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -116f, elbowRelAngle = 9f
        )
        val deepLoad = PoseAngles(
            anchorX = -0.52f, anchorY = 0.63f,
            thighRelAngle = -26f, shinAngle = -124f, footAngle = 0f,
            lumbarAngle = 44f, thoracicRelAngle = 0f, neckRelAngle = 8f,
            shoulderAngle = -148f, elbowRelAngle = 8f
        )
        val flightApex = PoseAngles(
            anchorX = 0.04f, anchorY = 1.24f,
            thighRelAngle = -34f, shinAngle = -124f, footAngle = 8f,
            lumbarAngle = 68f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = 14f, elbowRelAngle = 12f
        )
        val softLand = PoseAngles(
            anchorX = 0.44f, anchorY = 0.63f,
            thighRelAngle = -26f, shinAngle = -124f, footAngle = 0f,
            lumbarAngle = 56f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            shoulderAngle = -12f, elbowRelAngle = 14f
        )
        val standReset = PoseAngles(
            anchorX = 0.00f, anchorY = 0.88f,
            thighRelAngle = -58f, shinAngle = -107f, footAngle = 0f,
            lumbarAngle = 73f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -68f, elbowRelAngle = 12f
        )
        ExerciseAnimationSpec(
            exerciseId = "broad_jump",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.10f, minY = -0.10f, maxX = 1.10f, maxY = 2.24f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.16f, gripHalfWidth = 0.21f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, standStart, SegmentEasing.HOLD, feet),
                Keyframe(0.08f, standStart, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.16f, loadMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.24f, deepLoad, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.44f, flightApex, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.60f, softLand, SegmentEasing.HOLD, feet),
                Keyframe(0.68f, softLand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.81f, standReset, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.94f, standStart, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, standStart, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.28f, PhaseKey.LOAD, 0.22f, cueIndex = 0),
                PhaseWindow(0.28f, 0.54f, PhaseKey.JUMP, 0.44f, cueIndex = 1),
                PhaseWindow(0.54f, 0.72f, PhaseKey.LAND, 0.62f, cueIndex = 2),
                PhaseWindow(0.72f, 1.00f, PhaseKey.SET, 0.86f, cueIndex = 0)
            )
        )
    }

    // 10. Pogo Jump (Stiff-leg elastic ankle rebound jumps)
    val pogoJump: ExerciseAnimationSpec = run {
        val contact = PoseAngles(
            anchorX = 0f, anchorY = 0.94f,
            thighRelAngle = -76f, shinAngle = -104f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -78f, elbowRelAngle = 82f
        )
        val apex = PoseAngles(
            anchorX = 0f, anchorY = 1.24f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 14f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -56f, elbowRelAngle = 86f
        )
        ExerciseAnimationSpec(
            exerciseId = "pogo_jump",
            cycleDurationMs = 900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.78f, minY = -0.10f, maxX = 0.78f, maxY = 2.24f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.11f, gripHalfWidth = 0.21f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, contact, SegmentEasing.HOLD, feet),
                Keyframe(0.08f, contact, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, apex, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.92f, contact, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, contact, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.25f, PhaseKey.LOAD, 0.06f, cueIndex = 0),
                PhaseWindow(0.25f, 0.75f, PhaseKey.JUMP, 0.50f, cueIndex = 1),
                PhaseWindow(0.75f, 1.00f, PhaseKey.LAND, 0.94f, cueIndex = 2)
            )
        )
    }

    // 11. Jumping Jacks (3D frontal-plane lateralAbduction 0 -> 1 with overhead arm sweep)
    val jumpingJack: ExerciseAnimationSpec = run {
        val narrow = PoseAngles(
            anchorX = 0f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -90f, elbowRelAngle = 4f,
            lateralAbduction = 0f
        )
        val hopOut = PoseAngles(
            anchorX = 0f, anchorY = 1.06f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = -14f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 18f, elbowRelAngle = 20f,
            lateralAbduction = 0.75f
        )
        val wideOpen = PoseAngles(
            anchorX = 0f, anchorY = 0.93f,
            thighRelAngle = -86f, shinAngle = -94f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 82f, elbowRelAngle = 22f,
            lateralAbduction = 1f
        )
        ExerciseAnimationSpec(
            exerciseId = "jumping_jack",
            cycleDurationMs = 1200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.84f, maxY = 2.28f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.11f,
                gripHalfWidth = 0.16f,
                defaultYawDeg = 68f
            ),
            keyframes = listOf(
                Keyframe(0.00f, narrow, SegmentEasing.HOLD, feet),
                Keyframe(0.06f, narrow, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.26f, hopOut, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.46f, wideOpen, SegmentEasing.HOLD, feet),
                Keyframe(0.54f, wideOpen, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.74f, hopOut, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.94f, narrow, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, narrow, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.25f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.25f, 0.70f, PhaseKey.JUMP, 0.50f, cueIndex = 1),
                PhaseWindow(0.70f, 1.00f, PhaseKey.LAND, 0.96f, cueIndex = 2)
            )
        )
    }

    // 12. Lateral Hops (True 3D Z-axis side-to-side plyometric rebounds via lateralOffsetZ)
    val lateralHop: ExerciseAnimationSpec = run {
        val leftLand = PoseAngles(
            anchorX = 0f, anchorY = 0.88f,
            thighRelAngle = -64f, shinAngle = -114f, footAngle = 0f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -68f, elbowRelAngle = 72f,
            lateralOffsetZ = -0.32f
        )
        val apexCenter = PoseAngles(
            anchorX = 0f, anchorY = 1.18f,
            thighRelAngle = -78f, shinAngle = -112f, footAngle = -14f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -46f, elbowRelAngle = 78f,
            lateralOffsetZ = 0f
        )
        val rightLand = leftLand.copy(lateralOffsetZ = 0.32f)
        ExerciseAnimationSpec(
            exerciseId = "lateral_hop",
            cycleDurationMs = 1400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.86f, minY = -0.10f, maxX = 0.86f, maxY = 2.18f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.12f,
                gripHalfWidth = 0.21f,
                defaultYawDeg = 66f
            ),
            keyframes = listOf(
                Keyframe(0.00f, leftLand, SegmentEasing.HOLD, feet),
                Keyframe(0.06f, leftLand, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.25f, apexCenter, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.45f, rightLand, SegmentEasing.HOLD, feet),
                Keyframe(0.55f, rightLand, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.75f, apexCenter, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.94f, leftLand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, leftLand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.20f, PhaseKey.LOAD, 0.04f, cueIndex = 0),
                PhaseWindow(0.20f, 0.45f, PhaseKey.JUMP, 0.25f, cueIndex = 1),
                PhaseWindow(0.45f, 0.70f, PhaseKey.LAND, 0.50f, cueIndex = 2),
                PhaseWindow(0.70f, 1.00f, PhaseKey.JUMP, 0.75f, cueIndex = 1)
            )
        )
    }

    // 13. Burpee Broad Jump (Burpee chest-to-floor -> hop feet under -> explosive forward broad jump -> reset)
    val burpeeBroadJump: ExerciseAnimationSpec = run {
        val standBack = PoseAngles(
            anchorX = -0.44f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 10f
        )
        val squatHands = PoseAngles(
            anchorX = -0.56f, anchorY = 0.85f,
            thighRelAngle = -54f, shinAngle = -126f, footAngle = 0f,
            lumbarAngle = -33f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.00f, handTargetY = 0.02f, armBendDir = -1f
        )
        val kickBack = PoseAngles(
            anchorX = -0.64f, anchorY = 0.80f,
            thighRelAngle = -142f, shinAngle = -168f, footAngle = -52f,
            lumbarAngle = -30f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = -0.06f, handTargetY = 0.02f, armBendDir = -1f
        )
        val proneFloor = PoseAngles(
            anchorX = -0.68f, anchorY = 0.19f,
            thighRelAngle = -175f, shinAngle = -176f, footAngle = -152f,
            lumbarAngle = 4f, thoracicRelAngle = 4f, neckRelAngle = 6f,
            handTargetX = -0.10f, handTargetY = 0.02f, armBendDir = -1f
        )
        val loadBroad = PoseAngles(
            anchorX = -0.48f, anchorY = 0.63f,
            thighRelAngle = -26f, shinAngle = -124f, footAngle = 0f,
            lumbarAngle = 44f, thoracicRelAngle = 0f, neckRelAngle = 8f,
            shoulderAngle = -108f, elbowRelAngle = 14f
        )
        val jumpApex = PoseAngles(
            anchorX = 0.04f, anchorY = 1.24f,
            thighRelAngle = -34f, shinAngle = -124f, footAngle = 8f,
            lumbarAngle = 68f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = 12f, elbowRelAngle = 12f
        )
        val landFront = PoseAngles(
            anchorX = 0.44f, anchorY = 0.63f,
            thighRelAngle = -26f, shinAngle = -124f, footAngle = 0f,
            lumbarAngle = 58f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            shoulderAngle = -18f, elbowRelAngle = 14f
        )
        val resetMid = PoseAngles(
            anchorX = 0.00f, anchorY = 0.88f,
            thighRelAngle = -58f, shinAngle = -107f, footAngle = 0f,
            lumbarAngle = 73f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            shoulderAngle = -68f, elbowRelAngle = 12f
        )
        ExerciseAnimationSpec(
            exerciseId = "burpee_broad_jump",
            cycleDurationMs = 3600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.78f, minY = -0.10f, maxX = 1.12f, maxY = 2.24f),
            teachingFrameT = 0.69f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.16f, gripHalfWidth = 0.22f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, standBack, SegmentEasing.HOLD, feet),
                Keyframe(0.03f, standBack, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.12f, squatHands, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.20f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.25f, proneFloor, SegmentEasing.HOLD, setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)),
                Keyframe(0.30f, proneFloor, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.36f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.44f, squatHands, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.52f, loadBroad, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.69f, jumpApex, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.78f, landFront, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.87f, resetMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.95f, standBack, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, standBack, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.BOTTOM, 0.27f, cueIndex = 0),
                PhaseWindow(0.34f, 0.56f, PhaseKey.LOAD, 0.50f, cueIndex = 1),
                PhaseWindow(0.56f, 0.74f, PhaseKey.JUMP, 0.69f, cueIndex = 1),
                PhaseWindow(0.74f, 1.00f, PhaseKey.LAND, 0.79f, cueIndex = 2)
            )
        )
    }

    // 14. Inchworm (Stand -> straight-leg pike hands to floor -> walk out to high plank -> walk back to stand)
    val inchworm: ExerciseAnimationSpec = run {
        val stand = PoseAngles(
            anchorX = -0.58f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.50f, handTargetY = 0.97f, armBendDir = -1f
        )
        val hingeMid = PoseAngles(
            anchorX = -0.58f, anchorY = 0.95f,
            thighRelAngle = -91f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 25f, thoracicRelAngle = -5f, neckRelAngle = -3f,
            handTargetX = -0.22f, handTargetY = 0.72f, armBendDir = -1f
        )
        val pikeFloor = PoseAngles(
            anchorX = -0.58f, anchorY = 0.95f,
            thighRelAngle = -92f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = -48f, thoracicRelAngle = -12f, neckRelAngle = -6f,
            handTargetX = -0.18f, handTargetY = 0.02f, armBendDir = -1f
        )
        val walkMid = PoseAngles(
            anchorX = -0.36f, anchorY = 0.89f,
            thighRelAngle = -118f, shinAngle = -124f, footAngle = 0f,
            lumbarAngle = -34f, thoracicRelAngle = -4f, neckRelAngle = 0f,
            handTargetX = 0.14f, handTargetY = 0.02f, armBendDir = -1f
        )
        val fullPlank = PoseAngles(
            anchorX = 0.02f, anchorY = 0.44f,
            thighRelAngle = -154f, shinAngle = -160f, footAngle = -16f,
            lumbarAngle = 12f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.50f, handTargetY = 0.02f, armBendDir = -1f
        )
        val handsFeet = setOf(Contact.FEET_FLAT, Contact.HANDS_PINNED)
        val toesHands = setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "inchworm",
            cycleDurationMs = 3800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.04f, maxY = 1.92f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.22f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, feet),
                Keyframe(0.07f, stand, SegmentEasing.EASE_IN, feet),
                Keyframe(0.12f, hingeMid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.24f, pikeFloor, SegmentEasing.EASE_IN_OUT, handsFeet),
                Keyframe(0.35f, walkMid, SegmentEasing.EASE_IN_OUT, toesHands),
                Keyframe(0.46f, fullPlank, SegmentEasing.HOLD, toesHands),
                Keyframe(0.56f, fullPlank, SegmentEasing.EASE_IN_OUT, toesHands),
                Keyframe(0.66f, walkMid, SegmentEasing.EASE_IN_OUT, handsFeet),
                Keyframe(0.76f, pikeFloor, SegmentEasing.EASE_IN, feet),
                Keyframe(0.89f, hingeMid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.95f, stand, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, stand, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.REACH, 0.34f, cueIndex = 1),
                PhaseWindow(0.44f, 0.60f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.60f, 1.00f, PhaseKey.DRIVE_UP, 0.82f, cueIndex = 2)
            )
        )
    }

    // 15. Bear Crawl (Hovering-knee flat-back crawl with contralateral alternating hand & foot strides)
    val bearCrawl: ExerciseAnimationSpec = run {
        val strideA = PoseAngles(
            anchorX = -0.22f, anchorY = 0.57f,
            thighRelAngle = -74f, shinAngle = -176f, footAngle = -152f,
            farThighRelAngle = -110f, farShinAngle = -176f, farFootAngle = -152f,
            lumbarAngle = 0f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.22f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.42f, farHandTargetY = 0.08f, farArmBendDir = -1f
        )
        val strideMid = PoseAngles(
            anchorX = -0.22f, anchorY = 0.57f,
            thighRelAngle = -92f, shinAngle = -178f, footAngle = -152f,
            farThighRelAngle = -92f, farShinAngle = -178f, farFootAngle = -152f,
            lumbarAngle = 0f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.32f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.32f, farHandTargetY = 0.02f, farArmBendDir = -1f
        )
        val strideB = PoseAngles(
            anchorX = -0.22f, anchorY = 0.57f,
            thighRelAngle = -110f, shinAngle = -176f, footAngle = -152f,
            farThighRelAngle = -74f, farShinAngle = -176f, farFootAngle = -152f,
            lumbarAngle = 0f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.42f, handTargetY = 0.08f, armBendDir = -1f,
            farHandTargetX = 0.22f, farHandTargetY = 0.02f, farArmBendDir = -1f
        )
        val crawlContacts = setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "bear_crawl",
            cycleDurationMs = 1600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.06f, minY = -0.10f, maxX = 0.96f, maxY = 1.02f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.16f, gripHalfWidth = 0.22f, defaultYawDeg = 30f),
            keyframes = listOf(
                Keyframe(0.00f, strideA, SegmentEasing.EASE_IN_OUT, crawlContacts),
                Keyframe(0.25f, strideMid, SegmentEasing.EASE_IN_OUT, crawlContacts),
                Keyframe(0.50f, strideB, SegmentEasing.EASE_IN_OUT, crawlContacts),
                Keyframe(0.75f, strideMid, SegmentEasing.EASE_IN_OUT, crawlContacts),
                Keyframe(1.00f, strideA, SegmentEasing.EASE_IN_OUT, crawlContacts)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.DRIVE_UP, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.REACH, 0.78f, cueIndex = 2)
            )
        )
    }

    // 16. Mountain Climber (High plank rapidly driving alternating knees toward chest)
    val mountainClimber: ExerciseAnimationSpec = run {
        val rightDrive = PoseAngles(
            anchorX = -0.16f, anchorY = 0.53f,
            thighRelAngle = -22f, shinAngle = -164f, footAngle = -144f,
            farThighRelAngle = -158f, farShinAngle = -162f, farFootAngle = -142f,
            lumbarAngle = 4f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.34f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.34f, farHandTargetY = 0.02f, farArmBendDir = -1f
        )
        val midSwitch = PoseAngles(
            anchorX = -0.16f, anchorY = 0.56f,
            thighRelAngle = -96f, shinAngle = -178f, footAngle = -156f,
            farThighRelAngle = -96f, farShinAngle = -178f, farFootAngle = -156f,
            lumbarAngle = 0f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.34f, handTargetY = 0.02f, armBendDir = -1f,
            farHandTargetX = 0.34f, farHandTargetY = 0.02f, farArmBendDir = -1f
        )
        val leftDrive = rightDrive.copy(
            thighRelAngle = -158f, shinAngle = -162f, footAngle = -142f,
            farThighRelAngle = -22f, farShinAngle = -164f, farFootAngle = -144f
        )
        val hands = setOf(Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "mtn_climber",
            cycleDurationMs = 1100,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.28f, minY = -0.10f, maxX = 0.96f, maxY = 0.96f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.22f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, rightDrive, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.25f, midSwitch, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.50f, leftDrive, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(0.75f, midSwitch, SegmentEasing.EASE_IN_OUT, hands),
                Keyframe(1.00f, rightDrive, SegmentEasing.EASE_IN_OUT, hands)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.DRIVE_UP, 0.05f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.DRIVE_UP, 0.505f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.SQUEEZE, 0.80f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        doubleUnders,
        singleUnders,
        jumpropeCrossover,
        runGait,
        highKnees,
        buttKicks,
        stairClimb,
        shuttleRun,
        broadJump,
        pogoJump,
        jumpingJack,
        lateralHop,
        burpeeBroadJump,
        inchworm,
        bearCrawl,
        mountainClimber
    )
}
