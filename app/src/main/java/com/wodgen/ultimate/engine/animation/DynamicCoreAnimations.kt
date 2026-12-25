package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton

/**
 * Dynamic, Rotational, Frontal-Plane, Weighted, and Apparatus Core animations (12 specs):
 * Leg Raises, Reverse Crunch, Tuck Crunch, Russian Twist, Windshield Wipers, Dragon Flag,
 * Ab Rollout, Dumbbell Side Bend, Medicine Ball Slam, Farmer's Walk, Turkish Get-Up, GHD Sit-Up.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object DynamicCoreAnimations {

    private val feet = setOf(Contact.FEET_FLAT)

    // 1. Supine Leg Raises (Straight legs raised from floor hover to 90° vertical)
    val legRaise: ExerciseAnimationSpec = run {
        val lowHover = PoseAngles(
            anchorX = 0.04f, anchorY = 0.13f,
            thighRelAngle = 10f, shinAngle = 10f, footAngle = 55f,
            lumbarAngle = 178f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            shoulderAngle = -6f, elbowRelAngle = 4f
        )
        val vertical = lowHover.copy(
            thighRelAngle = 88f, shinAngle = 88f, footAngle = 135f
        )
        ExerciseAnimationSpec(
            exerciseId = "leg_raise",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 1.24f, maxY = 1.25f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.10f, gripHalfWidth = 0.24f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, lowHover, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.12f, lowHover, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.42f, vertical, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.56f, vertical, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.88f, lowHover, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, lowHover, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 2. Reverse Crunch (Supine knees tucked, curling hips off floor toward ribs)
    val reverseCrunch: ExerciseAnimationSpec = run {
        val start = PoseAngles(
            anchorX = 0.06f, anchorY = 0.13f,
            thighRelAngle = 76f, shinAngle = -14f, footAngle = 60f,
            lumbarAngle = 178f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            shoulderAngle = -6f, elbowRelAngle = 4f
        )
        val curled = PoseAngles(
            anchorX = 0.00f, anchorY = 0.28f,
            thighRelAngle = 128f, shinAngle = 36f, footAngle = 78f,
            lumbarAngle = 204f, thoracicRelAngle = -20f, neckRelAngle = -6f,
            shoulderAngle = -8f, elbowRelAngle = 6f
        )
        ExerciseAnimationSpec(
            exerciseId = "reverse_crunch",
            cycleDurationMs = 2600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 1.15f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.11f, gripHalfWidth = 0.24f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, start, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.14f, start, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.42f, curled, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.56f, curled, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.86f, start, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, start, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.CURL_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 3. Tuck Crunch (Hollow open -> tight double knee-to-chest tuck with arms reaching to shins)
    val tuckCrunch: ExerciseAnimationSpec = run {
        val openHollow = PoseAngles(
            anchorX = 0.02f, anchorY = 0.14f,
            thighRelAngle = 14f, shinAngle = 14f, footAngle = 55f,
            lumbarAngle = 166f, thoracicRelAngle = -10f, neckRelAngle = -8f,
            shoulderAngle = 152f, elbowRelAngle = 0f
        )
        val tightTuck = PoseAngles(
            anchorX = 0.02f, anchorY = 0.14f,
            thighRelAngle = 68f, shinAngle = -14f, footAngle = 56f,
            lumbarAngle = 120f, thoracicRelAngle = -20f, neckRelAngle = -12f,
            shoulderAngle = -14f, elbowRelAngle = 12f
        )
        ExerciseAnimationSpec(
            exerciseId = "tuck_crunch",
            cycleDurationMs = 2400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.16f, minY = -0.10f, maxX = 1.08f, maxY = 1.12f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(stanceHalfWidth = 0.11f, gripHalfWidth = 0.19f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, openHollow, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.12f, openHollow, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.42f, tightTuck, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.56f, tightTuck, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.88f, openHollow, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, openHollow, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.CURL_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.88f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 4. Russian Twist (Seated V-sit balance with true 3D torsoTwistDeg ±42° & cross-body hand sweeps)
    val russianTwist: ExerciseAnimationSpec = run {
        val center = PoseAngles(
            anchorX = 0.00f, anchorY = 0.14f,
            thighRelAngle = 46f, shinAngle = -14f, footAngle = 60f,
            lumbarAngle = 128f, thoracicRelAngle = -6f, neckRelAngle = -10f,
            shoulderAngle = -38f, elbowRelAngle = 64f,
            torsoTwistDeg = 0f, nearHandZOffset = 0f, farHandZOffset = 0f
        )
        val twistRight = center.copy(
            torsoTwistDeg = 42f,
            nearHandZOffset = 0.12f,
            farHandZOffset = 0.28f
        )
        val twistLeft = center.copy(
            torsoTwistDeg = -42f,
            nearHandZOffset = -0.28f,
            farHandZOffset = -0.12f
        )
        ExerciseAnimationSpec(
            exerciseId = "russian_twist",
            cycleDurationMs = 2200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.90f, maxY = 1.02f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.10f,
                gripHalfWidth = 0.08f,
                elbowFlareZ = 0.10f,
                defaultYawDeg = 44f
            ),
            keyframes = listOf(
                Keyframe(0.00f, center, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.25f, twistRight, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, center, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.75f, twistLeft, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, center, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.14f, 0.50f, PhaseKey.SQUEEZE, 0.25f, cueIndex = 1),
                PhaseWindow(0.50f, 1.00f, PhaseKey.REACH, 0.75f, cueIndex = 2)
            )
        )
    }

    // 5. Windshield Wipers (Supine vertical legs sweeping ±46° across frontal plane via legSweepZDeg)
    val windshieldWiper: ExerciseAnimationSpec = run {
        val center = PoseAngles(
            anchorX = 0.04f, anchorY = 0.14f,
            thighRelAngle = 90f, shinAngle = 90f, footAngle = 135f,
            lumbarAngle = 179f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            handTargetX = 0.05f, handTargetY = 0.12f, armBendDir = -1f,
            legSweepZDeg = 0f
        )
        val sweepRight = center.copy(legSweepZDeg = 46f)
        val sweepLeft = center.copy(legSweepZDeg = -46f)
        ExerciseAnimationSpec(
            exerciseId = "windshield_wiper",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 1.36f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.07f,
                gripHalfWidth = 0.36f,
                defaultYawDeg = 48f
            ),
            keyframes = listOf(
                Keyframe(0.00f, center, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.25f, sweepRight, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.50f, center, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.75f, sweepLeft, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(1.00f, center, SegmentEasing.EASE_IN_OUT, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.14f, 0.50f, PhaseKey.LOWER, 0.25f, cueIndex = 1),
                PhaseWindow(0.50f, 1.00f, PhaseKey.DRIVE_UP, 0.75f, cueIndex = 2)
            )
        )
    }

    // 6. Dragon Flag (Supine on 3D Bench gripping behind head, lifting rigid body lever)
    val dragonFlag: ExerciseAnimationSpec = run {
        // Bench top at y = 0.44m, x = -0.04m, length = 1.24m (spans -0.66 to +0.58).
        // Shoulders anchored near (-0.42, 0.54); hands grip bench head end at (-0.64, 0.44).
        val topCandlestick = PoseAngles(
            anchorX = -0.26f, anchorY = 1.03f,
            thighRelAngle = 74f, shinAngle = 74f, footAngle = 114f,
            lumbarAngle = -108f, thoracicRelAngle = 0f, neckRelAngle = -55f,
            handTargetX = -0.68f, handTargetY = 0.44f, armBendDir = -1f
        )
        val midLever = PoseAngles(
            anchorX = -0.02f, anchorY = 0.86f,
            thighRelAngle = 38f, shinAngle = 38f, footAngle = 78f,
            lumbarAngle = -142f, thoracicRelAngle = 0f, neckRelAngle = -28f,
            handTargetX = -0.68f, handTargetY = 0.44f, armBendDir = -1f
        )
        val lowHover = PoseAngles(
            anchorX = 0.08f, anchorY = 0.62f,
            thighRelAngle = 10f, shinAngle = 10f, footAngle = 50f,
            lumbarAngle = -170f, thoracicRelAngle = 0f, neckRelAngle = -6f,
            handTargetX = -0.68f, handTargetY = 0.44f, armBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "dragon_flag",
            cycleDurationMs = 3600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Bench(x = -0.08f, length = 1.24f, height = 0.44f, width = 0.32f, hasRack = false),
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 1.28f, maxY = 2.15f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.PLANK_ALIGNMENT,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(stanceHalfWidth = 0.09f, gripHalfWidth = 0.18f, defaultYawDeg = 26f),
            keyframes = listOf(
                Keyframe(0.00f, topCandlestick, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.12f, topCandlestick, SegmentEasing.EASE_IN, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.28f, midLever, SegmentEasing.EASE_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.44f, lowHover, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.56f, lowHover, SegmentEasing.EASE_IN, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.74f, midLever, SegmentEasing.EASE_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.90f, topCandlestick, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED)),
                Keyframe(1.00f, topCandlestick, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED))
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.LOWER, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.58f, PhaseKey.SQUEEZE, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.90f, PhaseKey.DRIVE_UP, 0.74f, cueIndex = 2),
                PhaseWindow(0.90f, 1.00f, PhaseKey.LOCKOUT, 0.95f, cueIndex = 2)
            )
        )
    }

    // 7. Ab Rollout (Kneeling rollout with centered horizontal Dumbbell roller)
    val abRollout: ExerciseAnimationSpec = run {
        val kneelStart = PoseAngles(
            anchorX = -0.42f, anchorY = 0.56f,
            thighRelAngle = -90f, shinAngle = 178f, footAngle = -148f,
            lumbarAngle = 12f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.05f, handTargetY = 0.09f, armBendDir = -1f
        )
        val midRoll = PoseAngles(
            anchorX = -0.15f, anchorY = 0.47f,
            thighRelAngle = -128f, shinAngle = 178f, footAngle = -148f,
            lumbarAngle = 12f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.50f, handTargetY = 0.09f, armBendDir = -1f
        )
        val fullExtend = PoseAngles(
            anchorX = -0.01f, anchorY = 0.285f,
            thighRelAngle = -158f, shinAngle = 178f, footAngle = -148f,
            lumbarAngle = 12f, thoracicRelAngle = 2f, neckRelAngle = -2f,
            handTargetX = 0.88f, handTargetY = 0.09f, armBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "ab_rollout",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.068f,
                handleHalfLen = 0.09f,
                orientation = DumbbellOrientation.LATERAL_Z,
                attachment = HandAttachment.CENTERED_BOTH
            ),
            viewport = WorldRect(minX = -1.14f, minY = -0.10f, maxX = 1.12f, maxY = 1.05f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.13f, gripHalfWidth = 0.09f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, kneelStart, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.12f, kneelStart, SegmentEasing.EASE_IN, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.28f, midRoll, SegmentEasing.EASE_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.42f, fullExtend, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.56f, fullExtend, SegmentEasing.EASE_IN, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.74f, midRoll, SegmentEasing.EASE_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.90f, kneelStart, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED)),
                Keyframe(1.00f, kneelStart, SegmentEasing.HOLD, setOf(Contact.HANDS_PINNED))
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.REACH, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.SQUEEZE, 0.48f, cueIndex = 1),
                PhaseWindow(0.56f, 0.90f, PhaseKey.PULL, 0.74f, cueIndex = 2),
                PhaseWindow(0.90f, 1.00f, PhaseKey.SET, 0.95f, cueIndex = 0)
            )
        )
    }

    // 8. Dumbbell Side Bend (Standing frontal-plane lateralBendDeg with RIGHT_ONLY Dumbbell)
    val sideBendDb: ExerciseAnimationSpec = run {
        val upright = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -90f, elbowRelAngle = 0f,
            farShoulderAngle = -102f, farElbowRelAngle = 28f,
            lateralBendDeg = 0f, footAngle = 0f
        )
        val bendRight = upright.copy(lateralBendDeg = 24f)
        val pullLeft = upright.copy(lateralBendDeg = -10f)
        ExerciseAnimationSpec(
            exerciseId = "side_bend_db",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.064f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.RIGHT_ONLY
            ),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.82f, maxY = 1.92f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 68f
            ),
            keyframes = listOf(
                Keyframe(0.00f, upright, SegmentEasing.HOLD, feet),
                Keyframe(0.10f, upright, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.40f, bendRight, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, bendRight, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.76f, pullLeft, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.92f, upright, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, upright, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.50f, PhaseKey.LOWER, 0.44f, cueIndex = 1),
                PhaseWindow(0.50f, 0.84f, PhaseKey.PULL, 0.72f, cueIndex = 2),
                PhaseWindow(0.84f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    // 9. Medicine Ball Slam (Tall overhead triple extension -> explosive floor slam -> scoop rebound)
    val medballSlam: ExerciseAnimationSpec = run {
        val ready = PoseAngles(
            anchorX = 0f, shinAngle = 84f, thighRelAngle = 22f,
            lumbarAngle = 78f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.36f, handTargetY = 1.12f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.36f, propTargetY = 1.12f
        )
        val liftMid = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 8f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            handTargetX = 0.40f, handTargetY = 1.66f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.40f, propTargetY = 1.66f
        )
        val overheadReach = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -8f,
            handTargetX = 0.17f, handTargetY = 2.00f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.19f, propTargetY = 2.00f
        )
        val slamArc = PoseAngles(
            anchorX = 0f, shinAngle = 86f, thighRelAngle = 16f,
            lumbarAngle = 82f, thoracicRelAngle = 0f, neckRelAngle = -4f,
            handTargetX = 0.44f, handTargetY = 1.64f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.46f, propTargetY = 1.64f
        )
        val slamDrive = PoseAngles(
            anchorX = 0f, shinAngle = 76f, thighRelAngle = 68f,
            lumbarAngle = 46f, thoracicRelAngle = -4f, neckRelAngle = 4f,
            handTargetX = 0.42f, handTargetY = 0.80f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.46f, propTargetY = 0.72f
        )
        val floorImpact = PoseAngles(
            anchorX = 0f, shinAngle = 74f, thighRelAngle = 86f,
            lumbarAngle = 36f, thoracicRelAngle = -2f, neckRelAngle = 4f,
            handTargetX = 0.38f, handTargetY = 0.46f, armBendDir = -1f, footAngle = 0f,
            propTargetX = 0.46f, propTargetY = 0.165f
        )
        ExerciseAnimationSpec(
            exerciseId = "medball_slam",
            cycleDurationMs = 2500,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.MedBall(radius = 0.145f),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.96f, maxY = 2.34f),
            teachingFrameT = 0.34f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.19f,
                kneeOutZ = 0.04f,
                gripHalfWidth = 0.15f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, ready, SegmentEasing.HOLD, feet),
                Keyframe(0.08f, ready, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.18f, liftMid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.30f, overheadReach, SegmentEasing.HOLD, feet),
                Keyframe(0.36f, overheadReach, SegmentEasing.EASE_IN, feet),
                Keyframe(0.43f, slamArc, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.52f, slamDrive, SegmentEasing.EASE_IN, feet),
                Keyframe(0.62f, floorImpact, SegmentEasing.HOLD, feet),
                Keyframe(0.72f, floorImpact, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, ready, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, ready, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.12f, 0.40f, PhaseKey.REACH, 0.34f, cueIndex = 0),
                PhaseWindow(0.40f, 0.68f, PhaseKey.DRIVE_UP, 0.62f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LOAD, 0.72f, cueIndex = 2)
            )
        )
    }

    // 10. Farmer's Walk (Tall braced march carrying heavy dual dumbbells at sides)
    val farmersWalk: ExerciseAnimationSpec = run {
        val rightStride = PoseAngles(
            anchorX = 0f, anchorY = 0.93f,
            thighRelAngle = -72f, shinAngle = -88f, footAngle = 0f,
            farThighRelAngle = -108f, farShinAngle = -124f, farFootAngle = -20f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -90f, elbowRelAngle = 2f
        )
        val midStep = PoseAngles(
            anchorX = 0f, anchorY = 0.96f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -84f, farShinAngle = -106f, farFootAngle = -6f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -90f, elbowRelAngle = 2f
        )
        val leftStride = PoseAngles(
            anchorX = 0f, anchorY = 0.93f,
            thighRelAngle = -108f, shinAngle = -124f, footAngle = -20f,
            farThighRelAngle = -72f, farShinAngle = -88f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -90f, elbowRelAngle = 2f
        )
        ExerciseAnimationSpec(
            exerciseId = "farmers_walk",
            cycleDurationMs = 1500,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.068f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.84f, maxY = 1.92f),
            teachingFrameT = 0.25f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.FOOT,
            lateral = LateralProfile(
                stanceHalfWidth = 0.14f,
                gripHalfWidth = 0.28f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, rightStride, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.25f, midStep, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.50f, leftStride, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.75f, midStep, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(1.00f, rightStride, SegmentEasing.EASE_IN_OUT, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.34f, PhaseKey.SET, 0.12f, cueIndex = 0),
                PhaseWindow(0.34f, 0.68f, PhaseKey.DRIVE_UP, 0.50f, cueIndex = 1),
                PhaseWindow(0.68f, 1.00f, PhaseKey.LOCKOUT, 0.84f, cueIndex = 2)
            )
        )
    }

    // 11. Turkish Get-Up (Single-arm overhead locked DB: supine -> elbow/hand post -> bridge -> sweep -> kneel -> stand -> reverse)
    val turkishGetUp: ExerciseAnimationSpec = run {
        val supinePress = PoseAngles(
            anchorX = 0.04f, anchorY = 0.14f,
            thighRelAngle = 42f, shinAngle = -48f, footAngle = 0f,
            farThighRelAngle = 0f, farShinAngle = 0f, farFootAngle = 70f,
            lumbarAngle = 178f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = -0.48f, handTargetY = 0.72f, armBendDir = -1f,
            farHandTargetX = 0.06f, farHandTargetY = 0.10f, farArmBendDir = -1f
        )
        val handPost = PoseAngles(
            anchorX = 0.04f, anchorY = 0.15f,
            thighRelAngle = 42f, shinAngle = -48f, footAngle = 0f,
            farThighRelAngle = 0f, farShinAngle = 0f, farFootAngle = 70f,
            lumbarAngle = 140f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = -0.36f, handTargetY = 1.04f, armBendDir = -1f,
            farHandTargetX = -0.24f, farHandTargetY = 0.03f, farArmBendDir = -1f
        )
        val hipBridge = PoseAngles(
            anchorX = 0.04f, anchorY = 0.34f,
            thighRelAngle = 22f, shinAngle = -60f, footAngle = 0f,
            farThighRelAngle = -4f, farShinAngle = -4f, farFootAngle = 36f,
            lumbarAngle = 152f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = -0.42f, handTargetY = 1.12f, armBendDir = -1f,
            farHandTargetX = -0.32f, farHandTargetY = 0.03f, farArmBendDir = -1f
        )
        val kneeTuck = PoseAngles(
            anchorX = 0.04f, anchorY = 0.38f,
            thighRelAngle = 16f, shinAngle = -62f, footAngle = 0f,
            farThighRelAngle = 40f, farShinAngle = -96f, farFootAngle = 0f,
            lumbarAngle = 156f, thoracicRelAngle = 0f, neckRelAngle = 5f,
            handTargetX = -0.44f, handTargetY = 1.14f, armBendDir = -1f,
            farHandTargetX = -0.33f, farHandTargetY = 0.03f, farArmBendDir = -1f
        )
        val legSweep = PoseAngles(
            anchorX = 0.04f, anchorY = 0.44f,
            thighRelAngle = 14f, shinAngle = -62f, footAngle = 0f,
            farThighRelAngle = -16f, farShinAngle = -164f, farFootAngle = -36f,
            lumbarAngle = 168f, thoracicRelAngle = 0f, neckRelAngle = 5f,
            handTargetX = -0.44f, handTargetY = 1.10f, armBendDir = -1f,
            farHandTargetX = -0.28f, farHandTargetY = 0.04f, farArmBendDir = -1f
        )
        val halfKneel = PoseAngles(
            anchorX = 0.00f, anchorY = 0.57f,
            thighRelAngle = -2f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -72f, farShinAngle = -178f, farFootAngle = -42f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.00f, handTargetY = 1.61f, armBendDir = -1f,
            farHandTargetX = -0.10f, farHandTargetY = 0.52f, farArmBendDir = -1f
        )
        val lungeStandMid = PoseAngles(
            anchorX = 0.00f, anchorY = 0.905f,
            thighRelAngle = -52f, shinAngle = -92f, footAngle = 0f,
            farThighRelAngle = -102f, farShinAngle = -140f, farFootAngle = -20f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            handTargetX = 0.00f, handTargetY = 1.98f, armBendDir = -1f,
            farHandTargetX = -0.06f, farHandTargetY = 0.86f, farArmBendDir = -1f
        )
        val standTall = PoseAngles(
            anchorX = 0.00f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            farThighRelAngle = -90f, farShinAngle = -90f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.00f, handTargetY = 2.04f, armBendDir = -1f,
            farHandTargetX = -0.04f, farHandTargetY = 0.92f, farArmBendDir = -1f
        )
        val feetAndPostHand = setOf(Contact.FEET_FLAT, Contact.HANDS_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "tgu",
            cycleDurationMs = 5200,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.064f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.LATERAL_Z,
                attachment = HandAttachment.RIGHT_ONLY
            ),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 1.04f, maxY = 2.34f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.04f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, supinePress, SegmentEasing.HOLD, feet),
                Keyframe(0.04f, supinePress, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.11f, handPost, SegmentEasing.EASE_IN_OUT, feetAndPostHand),
                Keyframe(0.18f, hipBridge, SegmentEasing.EASE_IN_OUT, feetAndPostHand),
                Keyframe(0.24f, kneeTuck, SegmentEasing.EASE_IN_OUT, feetAndPostHand),
                Keyframe(0.29f, legSweep, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.36f, halfKneel, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, lungeStandMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.48f, standTall, SegmentEasing.HOLD, feet),
                Keyframe(0.54f, standTall, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.60f, lungeStandMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.66f, halfKneel, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.73f, legSweep, SegmentEasing.EASE_IN_OUT, feetAndPostHand),
                Keyframe(0.78f, kneeTuck, SegmentEasing.EASE_IN_OUT, feetAndPostHand),
                Keyframe(0.84f, hipBridge, SegmentEasing.EASE_IN_OUT, feetAndPostHand),
                Keyframe(0.90f, handPost, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.96f, supinePress, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, supinePress, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.04f, cueIndex = 0),
                PhaseWindow(0.12f, 0.42f, PhaseKey.DRIVE_UP, 0.18f, cueIndex = 1),
                PhaseWindow(0.42f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.58f, 0.90f, PhaseKey.LOWER, 0.66f, cueIndex = 1),
                PhaseWindow(0.90f, 1.00f, PhaseKey.SET, 0.96f, cueIndex = 0)
            )
        )
    }

    // 12. GHD Sit-Up (MachineRig.GHD full hyperextension back to explosive upright touch)
    val ghdSitup: ExerciseAnimationSpec = run {
        // GHD hip pad sits at x = -0.06, y = 0.90m; front footplate rollers at x = +0.56, y = 0.64m (+X facing).
        val uprightTouch = PoseAngles(
            anchorX = -0.18f, anchorY = 0.94f,
            thighRelAngle = -12f, shinAngle = -34f, footAngle = 56f,
            lumbarAngle = 76f, thoracicRelAngle = -10f, neckRelAngle = -4f,
            shoulderAngle = -18f, elbowRelAngle = 10f
        )
        val overheadMid = PoseAngles(
            anchorX = -0.18f, anchorY = 0.94f,
            thighRelAngle = -12f, shinAngle = -34f, footAngle = 56f,
            lumbarAngle = 148f, thoracicRelAngle = -2f, neckRelAngle = -4f,
            shoulderAngle = 115f, elbowRelAngle = 6f
        )
        val deepExtend = PoseAngles(
            anchorX = -0.18f, anchorY = 0.94f,
            thighRelAngle = -14f, shinAngle = -30f, footAngle = 60f,
            lumbarAngle = 204f, thoracicRelAngle = 10f, neckRelAngle = 4f,
            shoulderAngle = 232f, elbowRelAngle = 4f
        )
        ExerciseAnimationSpec(
            exerciseId = "ghd_situp",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.MachineRig(type = MachineType.GHD, anchorX = 0f),
            viewport = WorldRect(minX = -1.38f, minY = -0.10f, maxX = 0.92f, maxY = 2.16f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(stanceHalfWidth = 0.14f, gripHalfWidth = 0.19f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, uprightTouch, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.10f, uprightTouch, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.26f, overheadMid, SegmentEasing.EASE_OUT, emptySet()),
                Keyframe(0.42f, deepExtend, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.54f, deepExtend, SegmentEasing.EASE_IN, emptySet()),
                Keyframe(0.70f, overheadMid, SegmentEasing.EASE_OUT, emptySet()),
                Keyframe(0.86f, uprightTouch, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, uprightTouch, SegmentEasing.HOLD, emptySet())
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.42f, PhaseKey.LOWER, 0.31f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.48f, cueIndex = 1),
                PhaseWindow(0.56f, 0.88f, PhaseKey.CURL_UP, 0.70f, cueIndex = 2),
                PhaseWindow(0.88f, 1.00f, PhaseKey.REACH, 0.94f, cueIndex = 2)
            )
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        legRaise,
        reverseCrunch,
        tuckCrunch,
        russianTwist,
        windshieldWiper,
        dragonFlag,
        abRollout,
        sideBendDb,
        medballSlam,
        farmersWalk,
        turkishGetUp,
        ghdSitup
    )
}
