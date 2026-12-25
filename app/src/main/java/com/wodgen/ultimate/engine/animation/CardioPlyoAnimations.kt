package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Cardio, Plyometrics & Machine movement family pack (2 specs; ready for jump rope, runs, broad jump,
 * jumping jacks, lateral hops, pogo jumps, rower, bike, SkiErg, sled drag).
 */
internal object CardioPlyoAnimations {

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
            shoulderAngle = -114f, elbowRelAngle = 14f, footAngle = 0f
        )
        val airPeak = PoseAngles(
            anchorX = 0.06f, anchorY = 0.62f,
            shinAngle = 72f, thighRelAngle = 92f,
            lumbarAngle = 66f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = 20f, elbowRelAngle = 44f, footAngle = -10f
        )
        val landBox = PoseAngles(
            anchorX = 0.48f, anchorY = 0.52f,
            shinAngle = 68f, thighRelAngle = 82f,
            lumbarAngle = 58f, thoracicRelAngle = 2f, neckRelAngle = 8f,
            shoulderAngle = -14f, elbowRelAngle = 28f, footAngle = 0f
        )
        val standBox = PoseAngles(
            anchorX = 0.48f, anchorY = 0.52f,
            shinAngle = 88f, thighRelAngle = 4f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 8f, footAngle = 0f
        )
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
            skeleton = defaultSkeleton,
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
                Keyframe(0.06f, standFloor, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.18f, load, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.34f, airPeak, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.42f, landBox, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, landBox, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.64f, standBox, SegmentEasing.HOLD, feet),
                Keyframe(0.72f, standBox, SegmentEasing.EASE_IN_OUT, emptySet()),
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
            skeleton = defaultSkeleton,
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
                Keyframe(0.24f, dip, SegmentEasing.BALLISTIC, emptySet()),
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

    val boxJumpOver: ExerciseAnimationSpec = run {
        // Out-and-back Box Jump-Over for physical loop closure with zero teleport seam.
        val box = EquipmentProp.PlyoBox(x = 0.0f, width = 0.48f, height = 0.50f, depth = 0.56f)
        val loadLeft = PoseAngles(
            anchorX = -0.60f, anchorY = 0f,
            shinAngle = 70f, thighRelAngle = 80f,
            lumbarAngle = 56f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = -88f, elbowRelAngle = 20f, footAngle = 0f
        )
        val airLeftToBox = PoseAngles(
            anchorX = -0.36f, anchorY = 0.68f,
            shinAngle = 74f, thighRelAngle = 84f,
            lumbarAngle = 66f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = -28f, elbowRelAngle = 32f, footAngle = -6f
        )
        val landBoxLow = PoseAngles(
            anchorX = 0.0f, anchorY = 0.50f,
            shinAngle = 70f, thighRelAngle = 78f,
            lumbarAngle = 58f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = -36f, elbowRelAngle = 28f, footAngle = 0f
        )
        val airBoxToRight = PoseAngles(
            anchorX = 0.36f, anchorY = 0.58f,
            shinAngle = 74f, thighRelAngle = 56f,
            lumbarAngle = 70f, thoracicRelAngle = 1f, neckRelAngle = 4f,
            shoulderAngle = -64f, elbowRelAngle = 24f, footAngle = -6f
        )
        val loadRight = PoseAngles(
            anchorX = 0.60f, anchorY = 0f,
            shinAngle = 70f, thighRelAngle = 80f,
            lumbarAngle = 56f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = -88f, elbowRelAngle = 20f, footAngle = 0f
        )
        val airRightToBox = PoseAngles(
            anchorX = 0.36f, anchorY = 0.68f,
            shinAngle = 74f, thighRelAngle = 84f,
            lumbarAngle = 66f, thoracicRelAngle = 2f, neckRelAngle = 6f,
            shoulderAngle = -28f, elbowRelAngle = 32f, footAngle = -6f
        )
        val airBoxToLeft = PoseAngles(
            anchorX = -0.36f, anchorY = 0.58f,
            shinAngle = 74f, thighRelAngle = 56f,
            lumbarAngle = 70f, thoracicRelAngle = 1f, neckRelAngle = 4f,
            shoulderAngle = -64f, elbowRelAngle = 24f, footAngle = -6f
        )
        val feet = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "box_jump_over",
            cycleDurationMs = 4000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = box,
            viewport = WorldRect(minX = -1.10f, minY = -0.10f, maxX = 1.10f, maxY = 2.15f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.15f,
                kneeOutZ = 0.03f,
                gripHalfWidth = 0.21f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 22f
            ),
            keyframes = listOf(
                Keyframe(0.00f, loadLeft, SegmentEasing.HOLD, feet),
                Keyframe(0.03f, loadLeft, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.18f, airLeftToBox, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.24f, landBoxLow, SegmentEasing.HOLD, feet),
                Keyframe(0.28f, landBoxLow, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.38f, airBoxToRight, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.48f, loadRight, SegmentEasing.HOLD, feet),
                Keyframe(0.53f, loadRight, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.68f, airRightToBox, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.74f, landBoxLow, SegmentEasing.HOLD, feet),
                Keyframe(0.78f, landBoxLow, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.88f, airBoxToLeft, SegmentEasing.LINEAR, emptySet()),
                Keyframe(0.98f, loadLeft, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, loadLeft, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.20f, PhaseKey.JUMP, 0.14f, cueIndex = 0),
                PhaseWindow(0.20f, 0.34f, PhaseKey.LAND, 0.25f, cueIndex = 1),
                PhaseWindow(0.34f, 0.54f, PhaseKey.STEP_DOWN, 0.44f, cueIndex = 2),
                PhaseWindow(0.54f, 0.74f, PhaseKey.JUMP, 0.66f, cueIndex = 0),
                PhaseWindow(0.74f, 1.00f, PhaseKey.STEP_DOWN, 0.88f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        boxJump,
        boxJumpOver,
        tuckJump
    )
}
