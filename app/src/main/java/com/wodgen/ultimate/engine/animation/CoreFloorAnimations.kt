package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Core & Floor movement family pack (3 specs; ready for planks, hollow rock, superman, dead bug, bird dog,
 * leg raises, dragon flag, Russian twist, ab rollout, glute bridge, GHD situp).
 */
internal object CoreFloorAnimations {

    val situp: ExerciseAnimationSpec = run {
        // Hip pinned on floor at (0.04, 0.085) ahead of AbMat (-0.18); feet grounded forward.
        val supine = PoseAngles(
            anchorX = 0.04f, anchorY = 0.085f,
            shinAngle = -36f, thighRelAngle = 34f,
            lumbarAngle = 168f, thoracicRelAngle = 10f, neckRelAngle = -14f,
            shoulderAngle = 183f, elbowRelAngle = 4f, footAngle = 0f
        )
        val curlMid = PoseAngles(
            anchorX = 0.04f, anchorY = 0.085f,
            shinAngle = -36f, thighRelAngle = 34f,
            lumbarAngle = 120f, thoracicRelAngle = 2f, neckRelAngle = -7f,
            shoulderAngle = 82f, elbowRelAngle = 8f, footAngle = 0f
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
            viewport = WorldRect(minX = -1.24f, minY = -0.10f, maxX = 1.06f, maxY = 1.24f),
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
                Keyframe(0.14f, supine, SegmentEasing.EASE_IN, curlContacts),
                Keyframe(0.29f, curlMid, SegmentEasing.EASE_OUT, curlContacts),
                Keyframe(0.44f, reachTop, SegmentEasing.HOLD, curlContacts),
                Keyframe(0.58f, reachTop, SegmentEasing.EASE_IN, curlContacts),
                Keyframe(0.73f, curlMid, SegmentEasing.EASE_OUT, curlContacts),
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

    val weightedSitup: ExerciseAnimationSpec = situp.derive(
        exerciseId = "weighted_situp",
        cycleDurationMs = 3100,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.065f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.CENTERED_BOTH
        ),
        viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.06f, maxY = 1.12f),
        lateral = situp.lateral.copy(gripHalfWidth = 0.08f, defaultYawDeg = 26f),
        phases = listOf(
            PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
            PhaseWindow(0.14f, 0.44f, PhaseKey.CURL_UP, 0.28f, cueIndex = 1),
            PhaseWindow(0.44f, 0.58f, PhaseKey.REACH, 0.50f, cueIndex = 1),
            PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 2),
            PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
        )
    ) { kf ->
        val p = kf.pose
        val torso = p.lumbarAngle + p.thoracicRelAngle
        kf.copy(
            pose = p.copy(
                shoulderAngle = torso - 150f,
                elbowRelAngle = 136f
            ),
            contacts = setOf(Contact.FEET_FLAT)
        )
    }

    val vUp: ExerciseAnimationSpec = run {
        // Hollow hold cleanly clears floor (head, hands, heels > 0); pike meets toes cleanly.
        val hollow = PoseAngles(
            anchorX = 0f, anchorY = 0.095f,
            shinAngle = 6f, thighRelAngle = 10f,
            lumbarAngle = 164f, thoracicRelAngle = 4f, neckRelAngle = -14f,
            shoulderAngle = 172f, elbowRelAngle = 4f, footAngle = -16f
        )
        val pike = PoseAngles(
            anchorX = 0f, anchorY = 0.095f,
            shinAngle = 58f, thighRelAngle = 62f,
            lumbarAngle = 106f, thoracicRelAngle = -12f, neckRelAngle = -8f,
            shoulderAngle = 46f, elbowRelAngle = 4f, footAngle = -10f
        )
        ExerciseAnimationSpec(
            exerciseId = "v_up",
            cycleDurationMs = 2700,
            skeleton = defaultSkeleton,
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

    val all: List<ExerciseAnimationSpec> = listOf(
        situp,
        weightedSitup,
        vUp
    )
}
