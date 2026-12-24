package com.wodgen.ultimate.engine.animation

/**
 * Pure-Kotlin biomechanical base archetypes (6 foundational movement patterns).
 * Derived variants in [ExerciseAnimationCatalog] reuse these keyframe rigs via pose/prop overrides.
 */
internal object ExerciseAnimationArchetypes {
    val defaultSkeleton = Skeleton()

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

    val pushup: ExerciseAnimationSpec = run {
        // Rigid plank pivoting from pinned toes (-0.68, 0) to floor-pinned hands (+0.67, 0.02).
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

    val deadlift: ExerciseAnimationSpec = run {
        // Bar starts over midfoot at bumper-plate height (~0.23m) and climbs straight vertically to lockout.
        val floorSetup = PoseAngles(
            anchorX = 0f, shinAngle = 82f, thighRelAngle = 90f,
            lumbarAngle = 28f, thoracicRelAngle = 2f, neckRelAngle = 0f,
            shoulderAngle = -91f, elbowRelAngle = 0f, footAngle = 0f
        )
        val passKnee = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 44f,
            lumbarAngle = 55f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -91f, elbowRelAngle = 0f, footAngle = 0f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 89f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 0f, footAngle = 0f
        )
        val onFloor = setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)
        val lifting = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "dl_bb",
            cycleDurationMs = 3200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.225f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.86f, maxY = 1.92f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.135f,
                kneeOutZ = 0.02f,
                toeOutZ = 0.02f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 20f
            ),
            keyframes = listOf(
                Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(0.16f, floorSetup, SegmentEasing.EASE_IN, onFloor),
                Keyframe(0.30f, passKnee, SegmentEasing.EASE_OUT, lifting),
                Keyframe(0.45f, lockout, SegmentEasing.HOLD, lifting),
                Keyframe(0.60f, lockout, SegmentEasing.EASE_IN, lifting),
                Keyframe(0.75f, passKnee, SegmentEasing.EASE_OUT, lifting),
                Keyframe(0.88f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(1.00f, floorSetup, SegmentEasing.HOLD, onFloor)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.16f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.16f, 0.45f, PhaseKey.DRIVE_UP, 0.30f, cueIndex = 1),
                PhaseWindow(0.45f, 0.60f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.60f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    val pullup: ExerciseAnimationSpec = run {
        val barAnchor = Vec2(0.08f, 2.38f)
        val deadHang = PoseAngles(
            anchorX = 0.04f, anchorY = 1.82f,
            shinAngle = 112f, thighRelAngle = -20f, // slight athletic knee bend behind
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
            anchorX = -0.08f, anchorY = 2.31f, // head.y = 2.52 -> chin clearly clears bar at 2.38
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

    val situp: ExerciseAnimationSpec = run {
        // Hip pinned on floor at (0.04, 0.085) ahead of AbMat (-0.18); feet grounded forward.
        val supine = PoseAngles(
            anchorX = 0.04f, anchorY = 0.085f,
            shinAngle = -36f, thighRelAngle = 34f,
            lumbarAngle = 168f, thoracicRelAngle = 13f, neckRelAngle = -14f,
            shoulderAngle = 186f, elbowRelAngle = 4f, footAngle = 0f
        )
        val curlMid = PoseAngles(
            anchorX = 0.04f, anchorY = 0.085f,
            shinAngle = -36f, thighRelAngle = 34f,
            lumbarAngle = 118f, thoracicRelAngle = -10f, neckRelAngle = -6f,
            shoulderAngle = 24f, elbowRelAngle = 8f, footAngle = 0f
        )
        val reachTop = PoseAngles(
            anchorX = 0.04f, anchorY = 0.085f,
            shinAngle = -36f, thighRelAngle = 34f,
            lumbarAngle = 72f, thoracicRelAngle = -6f, neckRelAngle = 0f,
            shoulderAngle = -20f, elbowRelAngle = 8f, footAngle = 0f
        )
        val floorTouch = setOf(Contact.FEET_FLAT, Contact.HANDS_PINNED)
        val curlContacts = setOf(Contact.FEET_FLAT)
        ExerciseAnimationSpec(
            exerciseId = "situp",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.SEATED_HIP_ANCHOR,
            prop = EquipmentProp.AbMat(x = -0.18f, width = 0.34f, height = 0.075f),
            viewport = WorldRect(minX = -1.24f, minY = -0.10f, maxX = 1.06f, maxY = 1.12f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                kneeOutZ = 0.06f,
                toeOutZ = 0.03f,
                gripHalfWidth = 0.16f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 22f
            ),
            keyframes = listOf(
                Keyframe(0.00f, supine, SegmentEasing.HOLD, floorTouch),
                Keyframe(0.14f, supine, SegmentEasing.EASE_IN, floorTouch),
                Keyframe(0.28f, curlMid, SegmentEasing.EASE_OUT, curlContacts),
                Keyframe(0.44f, reachTop, SegmentEasing.HOLD, curlContacts),
                Keyframe(0.58f, reachTop, SegmentEasing.EASE_IN, curlContacts),
                Keyframe(0.74f, curlMid, SegmentEasing.EASE_OUT, curlContacts),
                Keyframe(0.88f, supine, SegmentEasing.HOLD, floorTouch),
                Keyframe(1.00f, supine, SegmentEasing.HOLD, floorTouch)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.BOTTOM, 0.06f, cueIndex = 1),
                PhaseWindow(0.14f, 0.44f, PhaseKey.CURL_UP, 0.28f, cueIndex = 2),
                PhaseWindow(0.44f, 0.58f, PhaseKey.REACH, 0.50f, cueIndex = 2),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 0),
                PhaseWindow(0.88f, 1.00f, PhaseKey.BOTTOM, 0.94f, cueIndex = 1)
            )
        )
    }
}
