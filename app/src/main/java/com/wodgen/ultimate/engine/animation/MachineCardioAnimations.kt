package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Ergometer & Conditioning Machine animations (4 specs):
 * Rower, Air Bike, SkiErg, and Sled Drag — wired directly to live animated 3D machine linkages.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object MachineCardioAnimations {

    // 1. Rowing Ergometer (Sliding seat + live flywheel chain & handle: Catch -> Leg Drive -> Finish -> Recovery)
    val rower: ExerciseAnimationSpec = run {
        // Rower monorail at y = 0.28m, sliding seat top at y = 0.34m, foot stretchers at x = +0.44m, flywheel hub at (+0.68, 0.58).
        val catchPos = PoseAngles(
            anchorX = 0.14f, anchorY = 0.36f,
            thighRelAngle = 46f, shinAngle = -88f, footAngle = -35f,
            lumbarAngle = 62f, thoracicRelAngle = -4f, neckRelAngle = 4f,
            handTargetX = 0.54f, handTargetY = 0.62f, armBendDir = -1f
        )
        val legDrive = PoseAngles(
            anchorX = -0.22f, anchorY = 0.36f,
            thighRelAngle = 6f, shinAngle = -24f, footAngle = -45f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.36f, handTargetY = 0.68f, armBendDir = -1f
        )
        val finishPull = PoseAngles(
            anchorX = -0.34f, anchorY = 0.36f,
            thighRelAngle = -4f, shinAngle = -14f, footAngle = -48f,
            lumbarAngle = 112f, thoracicRelAngle = 0f, neckRelAngle = -8f,
            handTargetX = -0.24f, handTargetY = 0.72f, armBendDir = -1f
        )
        val armsAway = PoseAngles(
            anchorX = -0.30f, anchorY = 0.36f,
            thighRelAngle = -2f, shinAngle = -16f, footAngle = -45f,
            lumbarAngle = 80f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.32f, handTargetY = 0.66f, armBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "row",
            cycleDurationMs = 2400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.MachineRig(type = MachineType.ROWER, anchorX = 0f),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.12f, maxY = 1.48f),
            teachingFrameT = 0.46f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.14f,
                gripHalfWidth = 0.19f,
                elbowFlareZ = 0.08f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, catchPos, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.08f, catchPos, SegmentEasing.BALLISTIC, emptySet()),
                Keyframe(0.28f, legDrive, SegmentEasing.EASE_OUT, emptySet()),
                Keyframe(0.44f, finishPull, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.52f, finishPull, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.68f, armsAway, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.92f, catchPos, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, catchPos, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.12f, 0.34f, PhaseKey.DRIVE_UP, 0.26f, cueIndex = 1),
                PhaseWindow(0.34f, 0.56f, PhaseKey.PULL, 0.46f, cueIndex = 2),
                PhaseWindow(0.56f, 1.00f, PhaseKey.REACH, 0.78f, cueIndex = 0)
            )
        )
    }

    // 2. Air Bike (Seated on saddle with live contralateral push/pull handles & pedal cranks)
    val airBike: ExerciseAnimationSpec = run {
        // Saddle at x = -0.28, y = 0.89m; bottom bracket at (-0.04, 0.34); fan hub at (+0.44, 0.52).
        val rightDown = PoseAngles(
            anchorX = -0.28f, anchorY = 0.92f,
            thighRelAngle = -56f, shinAngle = -102f, footAngle = 0f,
            farThighRelAngle = -14f, farShinAngle = -96f, farFootAngle = 6f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.16f, handTargetY = 1.24f, armBendDir = -1f,
            farHandTargetX = 0.42f, farHandTargetY = 1.22f, farArmBendDir = -1f
        )
        val midPedalA = PoseAngles(
            anchorX = -0.28f, anchorY = 0.92f,
            thighRelAngle = -34f, shinAngle = -106f, footAngle = 4f,
            farThighRelAngle = -34f, farShinAngle = -88f, farFootAngle = 0f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.29f, handTargetY = 1.24f, armBendDir = -1f,
            farHandTargetX = 0.29f, farHandTargetY = 1.24f, farArmBendDir = -1f
        )
        val leftDown = PoseAngles(
            anchorX = -0.28f, anchorY = 0.92f,
            thighRelAngle = -14f, shinAngle = -96f, footAngle = 6f,
            farThighRelAngle = -56f, farShinAngle = -102f, farFootAngle = 0f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.42f, handTargetY = 1.22f, armBendDir = -1f,
            farHandTargetX = 0.16f, farHandTargetY = 1.24f, farArmBendDir = -1f
        )
        val midPedalB = PoseAngles(
            anchorX = -0.28f, anchorY = 0.92f,
            thighRelAngle = -34f, shinAngle = -88f, footAngle = 0f,
            farThighRelAngle = -34f, farShinAngle = -106f, farFootAngle = 4f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.29f, handTargetY = 1.24f, armBendDir = -1f,
            farHandTargetX = 0.29f, farHandTargetY = 1.24f, farArmBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "bike",
            cycleDurationMs = 950,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.MachineRig(type = MachineType.BIKE, anchorX = 0f),
            viewport = WorldRect(minX = -0.92f, minY = -0.10f, maxX = 0.96f, maxY = 1.92f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.15f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rightDown, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.25f, midPedalA, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.50f, leftDown, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.75f, midPedalB, SegmentEasing.LINEAR, emptySet()),
                Keyframe(1.00f, rightDown, SegmentEasing.LINEAR, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.PUSH, 0.06f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.PULL, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.DRIVE_UP, 0.78f, cueIndex = 2)
            )
        )
    }

    // 3. SkiErg (Tall overhead cable reach -> explosive lat & hip hinge finish past hips)
    val skiErg: ExerciseAnimationSpec = run {
        // SkiErg column at x = +0.52m, overhead pulleys at y = 2.06m; athlete stands at anchorX = -0.14m.
        val tallReach = PoseAngles(
            anchorX = -0.14f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            handTargetX = 0.16f, handTargetY = 1.96f, armBendDir = -1f, footAngle = 0f
        )
        val midCrunch = PoseAngles(
            anchorX = -0.14f, shinAngle = 78f, thighRelAngle = 44f,
            lumbarAngle = 56f, thoracicRelAngle = -4f, neckRelAngle = 4f,
            handTargetX = 0.22f, handTargetY = 1.18f, armBendDir = -1f, footAngle = 0f
        )
        val finishLow = PoseAngles(
            anchorX = -0.14f, shinAngle = 74f, thighRelAngle = 68f,
            lumbarAngle = 36f, thoracicRelAngle = -4f, neckRelAngle = 4f,
            handTargetX = -0.16f, handTargetY = 0.54f, armBendDir = -1f, footAngle = 0f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "ski",
            cycleDurationMs = 1900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.MachineRig(type = MachineType.SKIERG, anchorX = 0f),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.96f, maxY = 2.28f),
            teachingFrameT = 0.46f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                gripHalfWidth = 0.20f,
                elbowFlareZ = 0.05f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, tallReach, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, tallReach, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.28f, midCrunch, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.44f, finishLow, SegmentEasing.HOLD, feet),
                Keyframe(0.54f, finishLow, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.76f, midCrunch, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.92f, tallReach, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, tallReach, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.REACH, 0.05f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.BOTTOM, 0.48f, cueIndex = 2),
                PhaseWindow(0.58f, 1.00f, PhaseKey.DRIVE_UP, 0.78f, cueIndex = 0)
            )
        )
    }

    // 4. Sled Drag (Athletic low backward-lean quad march pulling taut tow straps from 3D Sled)
    val sledDrag: ExerciseAnimationSpec = run {
        // Sled sits at anchorX = -0.58f (front tow edge at x = -0.24f); athlete pulls at x = +0.46f leaning back against straps!
        val stepRight = PoseAngles(
            anchorX = 0.46f, anchorY = 0.90f,
            thighRelAngle = -56f, shinAngle = -104f, footAngle = 0f,
            farThighRelAngle = -114f, farShinAngle = -132f, farFootAngle = 0f,
            lumbarAngle = 62f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = 0.26f, handTargetY = 0.92f, armBendDir = -1f
        )
        val stepMid = PoseAngles(
            anchorX = 0.46f, anchorY = 0.94f,
            thighRelAngle = -86f, shinAngle = -106f, footAngle = 0f,
            farThighRelAngle = -86f, farShinAngle = -106f, farFootAngle = 0f,
            lumbarAngle = 64f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = 0.28f, handTargetY = 0.94f, armBendDir = -1f
        )
        val stepLeft = PoseAngles(
            anchorX = 0.46f, anchorY = 0.90f,
            thighRelAngle = -114f, shinAngle = -132f, footAngle = 0f,
            farThighRelAngle = -56f, farShinAngle = -104f, farFootAngle = 0f,
            lumbarAngle = 62f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = 0.26f, handTargetY = 0.92f, armBendDir = -1f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "sled_drag",
            cycleDurationMs = 1600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.MachineRig(type = MachineType.SLED, anchorX = -0.58f),
            viewport = WorldRect(minX = -1.16f, minY = -0.10f, maxX = 1.12f, maxY = 1.78f),
            teachingFrameT = 0.00f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, stepRight, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.25f, stepMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.50f, stepLeft, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.75f, stepMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(1.00f, stepRight, SegmentEasing.EASE_IN_OUT, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.DRIVE_UP, 0.06f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.PULL, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.DRIVE_UP, 0.78f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        rower,
        airBike,
        skiErg,
        sledDrag
    )
}
