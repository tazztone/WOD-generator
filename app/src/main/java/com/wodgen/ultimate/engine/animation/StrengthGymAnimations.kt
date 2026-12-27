package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Strength Gym movement family pack (14 specs):
 * DB Bench Press, Incline DB Press, Arnold Press, DB Lateral Raise, Overhead DB Tricep Extension,
 * Skull Crusher, Chin-Up, Barbell Curl, DB Bicep Curl, DB Hammer Curl, DB Rear Delt Fly,
 * Barbell Shrug, Barbell Hip Thrust, Standing Calf Raise.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object StrengthGymAnimations {

    private val feet = setOf(Contact.FEET_FLAT)

    // 1. Dumbbell Bench Press (Supine on 3D Bench with natural 60° angled hex-dumbbell press)
    val dbBenchPress: ExerciseAnimationSpec = PushInvertedAnimations.benchPress.derive(
        exerciseId = "db_bench_press",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.BOTH_HANDS,
            bench = EquipmentProp.Bench(x = -0.10f, length = 1.24f, height = 0.44f, width = 0.32f, hasRack = false)
        ),
        formGuide = FormGuide.NONE,
        lateral = LateralProfile(
            stanceHalfWidth = 0.22f,
            gripHalfWidth = 0.31f,
            elbowFlareZ = 0.14f,
            defaultYawDeg = 32f
        )
    ) { kf ->
        val isBottom = (kf.pose.handTargetY ?: 1f) < 0.85f
        kf.copy(pose = kf.pose.copy(dbAxisYawDeg = if (isBottom) 58f else 66f))
    }

    // 2. Incline Dumbbell Press (52-deg inclined backrest bench with natural angled hex dumbbells)
    val inclineDbPress: ExerciseAnimationSpec = run {
        // Seated on bench (y = 0.54m), torso inclined at 128 deg (52 deg backrest) -> shoulder at (-0.18, 0.95).
        val lockout = PoseAngles(
            anchorX = 0.14f, anchorY = 0.54f,
            thighRelAngle = 0f, shinAngle = -85f, footAngle = 0f,
            lumbarAngle = 128f, thoracicRelAngle = 0f, neckRelAngle = -8f,
            handTargetX = -0.14f, handTargetY = 1.49f, armBendDir = -1f,
            dbAxisYawDeg = 66f
        )
        val bottom = PoseAngles(
            anchorX = 0.14f, anchorY = 0.54f,
            thighRelAngle = 0f, shinAngle = -85f, footAngle = 0f,
            lumbarAngle = 128f, thoracicRelAngle = 0f, neckRelAngle = -8f,
            handTargetX = 0.04f, handTargetY = 1.00f, armBendDir = -1f,
            dbAxisYawDeg = 58f
        )
        ExerciseAnimationSpec(
            exerciseId = "incline_db_press",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.068f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.LATERAL_Z,
                attachment = HandAttachment.BOTH_HANDS,
                bench = EquipmentProp.Bench(
                    x = 0.11f,
                    length = 0.96f,
                    height = 0.44f,
                    width = 0.32f,
                    hasRack = false,
                    inclineDeg = 52f
                )
            ),
            viewport = WorldRect(minX = -1.00f, minY = -0.10f, maxX = 0.98f, maxY = 1.78f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.22f,
                gripHalfWidth = 0.29f,
                elbowFlareZ = 0.12f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN_OUT, feet),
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

    // 3. Arnold Press (3-phase rotational dumbbell overhead press: palms-in front -> open neutral -> pronated lockout)
    val arnoldPress: ExerciseAnimationSpec = run {
        val startSupinated = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.20f, handTargetY = 1.48f, armBendDir = -1f, footAngle = 0f,
            nearHandZOffset = -0.05f, farHandZOffset = 0.05f,
            dbAxisYawDeg = 90f
        )
        val openRotate = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 91f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.10f, handTargetY = 1.56f, armBendDir = -1f, footAngle = 0f,
            nearHandZOffset = 0.10f, farHandZOffset = -0.10f,
            dbAxisYawDeg = 22f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = -2f,
            handTargetX = 0.035f, handTargetY = 2.025f, armBendDir = -1f, footAngle = 0f,
            nearHandZOffset = 0f, farHandZOffset = 0f,
            dbAxisYawDeg = 88f
        )
        ExerciseAnimationSpec(
            exerciseId = "arnold_press",
            cycleDurationMs = 3100,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.066f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.LATERAL_Z,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.90f, maxY = 2.38f),
            teachingFrameT = 0.28f,
            formGuide = FormGuide.LOCKOUT_STACK,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.155f,
                gripHalfWidth = 0.25f,
                elbowFlareZ = 0.08f,
                defaultYawDeg = 44f
            ),
            keyframes = listOf(
                Keyframe(0.00f, startSupinated, SegmentEasing.HOLD, feet),
                Keyframe(0.12f, startSupinated, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.28f, openRotate, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.46f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, lockout, SegmentEasing.EASE_IN, feet),
                Keyframe(0.74f, openRotate, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, startSupinated, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, startSupinated, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PUSH, 0.28f, cueIndex = 1),
                PhaseWindow(0.44f, 0.60f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 2),
                PhaseWindow(0.60f, 0.88f, PhaseKey.LOWER, 0.74f, cueIndex = 1),
                PhaseWindow(0.88f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 4. Dumbbell Lateral Raise (True 3D frontal/scapular-plane abduction to shoulder height)
    val dbLateralRaise: ExerciseAnimationSpec = run {
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -88f, elbowRelAngle = 12f, footAngle = 0f,
            armAbductionDeg = 4f
        )
        val top = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 14f, footAngle = 0f,
            armAbductionDeg = 82f
        )
        ExerciseAnimationSpec(
            exerciseId = "db_lateral_raise",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.062f,
                handleHalfLen = 0.052f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 1.95f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.255f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 64f
            ),
            keyframes = listOf(
                Keyframe(0.00f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, top, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, top, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, bottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.SQUEEZE, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 5. Overhead Dumbbell Tricep Extension (Vertical upper arms, full stretch behind head)
    val dbTricepExt: ExerciseAnimationSpec = run {
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 86f, elbowRelAngle = 10f, footAngle = 0f,
            dbForearmAlign = 0.85f
        )
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 84f, elbowRelAngle = 114f, footAngle = 0f,
            dbForearmAlign = 0.85f
        )
        ExerciseAnimationSpec(
            exerciseId = "db_tricep_ext",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.070f,
                handleHalfLen = 0.056f,
                orientation = DumbbellOrientation.VERTICAL_GOBLET,
                attachment = HandAttachment.CENTERED_BOTH
            ),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.84f, maxY = 2.38f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.08f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, lockout, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    // 6. Barbell Skull Crusher (Supine on 3D Bench, strict elbow hinge clearing forehead)
    val skullCrusher: ExerciseAnimationSpec = run {
        val lockout = PoseAngles(
            anchorX = 0.08f, anchorY = 0.54f,
            thighRelAngle = 0f, shinAngle = -85f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 92f, elbowRelAngle = 8f
        )
        val bottom = PoseAngles(
            anchorX = 0.08f, anchorY = 0.54f,
            thighRelAngle = 0f, shinAngle = -85f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = 100f, elbowRelAngle = 108f
        )
        ExerciseAnimationSpec(
            exerciseId = "skull_crusher",
            cycleDurationMs = 3000,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Barbell(
                plateRadius = 0.145f,
                plateThickness = 0.030f,
                mount = BarbellMount.HANDS,
                bench = EquipmentProp.Bench(x = -0.10f, length = 1.24f, height = 0.44f, width = 0.32f, hasRack = false)
            ),
            viewport = WorldRect(minX = -1.08f, minY = -0.10f, maxX = 0.96f, maxY = 1.56f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.22f,
                gripHalfWidth = 0.20f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, lockout, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DESCEND, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.BOTTOM, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.PUSH, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.LOCKOUT, 0.94f, cueIndex = 2)
            )
        )
    }

    // 7. Chin-Up (Narrow supinated strict pull-up with elbows tracking forward in front of ribs)
    val chinup: ExerciseAnimationSpec = PullGymnasticsAnimations.strictPullup.derive(
        exerciseId = "chinup",
        cycleDurationMs = 3200,
        lateral = PullGymnasticsAnimations.strictPullup.lateral.copy(
            gripHalfWidth = 0.175f,
            elbowFlareZ = 0.00f,
            defaultYawDeg = 32f
        )
    ) { kf ->
        val isPulling = kf.pose.anchorY > 2.00f
        kf.copy(
            pose = kf.pose.copy(
                anchorX = if (isPulling) kf.pose.anchorX - 0.03f else kf.pose.anchorX,
                lumbarAngle = if (isPulling) 98f else 90f,
                shinAngle = 92f,
                thighRelAngle = if (isPulling) 10f else 0f
            )
        )
    }

    // 8. Barbell Bicep Curl (Pinned elbows at torso, full curl arc without torso swing)
    val bbBicepCurl: ExerciseAnimationSpec = run {
        val hang = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -86f, elbowRelAngle = 14f, footAngle = 0f
        )
        val peak = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -78f, elbowRelAngle = 124f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "bb_bicep_curl",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.155f, plateThickness = 0.030f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.88f, maxY = 1.95f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.22f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hang, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, hang, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, peak, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, peak, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, hang, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hang, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.SQUEEZE, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 9. Dumbbell Bicep Curl
    val dbBicepCurl: ExerciseAnimationSpec = bbBicepCurl.copy(
        exerciseId = "db_bicep_curl",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.064f,
            handleHalfLen = 0.052f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.BOTH_HANDS
        ),
        lateral = bbBicepCurl.lateral.copy(gripHalfWidth = 0.24f, defaultYawDeg = 30f)
    )

    // 10. Dumbbell Hammer Curl (Neutral grip INLINE_X dumbbells pitched perpendicular to curling forearm)
    val dbHammerCurl: ExerciseAnimationSpec = bbBicepCurl.derive(
        exerciseId = "db_hammer_curl",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.064f,
            handleHalfLen = 0.052f,
            orientation = DumbbellOrientation.INLINE_X,
            attachment = HandAttachment.BOTH_HANDS
        ),
        lateral = bbBicepCurl.lateral.copy(gripHalfWidth = 0.235f, defaultYawDeg = 30f)
    ) { kf ->
        kf.copy(pose = kf.pose.copy(dbForearmAlign = 0.85f))
    }

    // 11. Bent-Over Dumbbell Rear Delt Fly (Hinged torso, true 3D frontal-plane reverse fly sweep)
    val dbRearDeltFly: ExerciseAnimationSpec = run {
        val hingeBottom = PoseAngles(
            anchorX = 0f, shinAngle = 85f, thighRelAngle = 62f,
            lumbarAngle = 24f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -88f, elbowRelAngle = 16f, footAngle = 0f,
            armAbductionDeg = 6f
        )
        val flyTop = PoseAngles(
            anchorX = 0f, shinAngle = 85f, thighRelAngle = 62f,
            lumbarAngle = 24f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            shoulderAngle = -86f, elbowRelAngle = 18f, footAngle = 0f,
            armAbductionDeg = 82f
        )
        ExerciseAnimationSpec(
            exerciseId = "db_rear_delt_fly",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.060f,
                handleHalfLen = 0.050f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 1.60f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.15f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 56f
            ),
            keyframes = listOf(
                Keyframe(0.00f, hingeBottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, hingeBottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, flyTop, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, flyTop, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, hingeBottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, hingeBottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.56f, PhaseKey.SQUEEZE, 0.49f, cueIndex = 1),
                PhaseWindow(0.56f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 12. Barbell Shrug (Tall posture, straight vertical trap elevation)
    val bbShrug: ExerciseAnimationSpec = run {
        val bottom = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.125f, handTargetY = 0.905f, armBendDir = -1f, footAngle = 0f
        )
        val top = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 2f, neckRelAngle = -4f,
            handTargetX = 0.125f, handTargetY = 0.980f, armBendDir = -1f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "bb_shrug",
            cycleDurationMs = 2600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.82f, minY = -0.10f, maxX = 0.88f, maxY = 1.92f),
            teachingFrameT = 0.49f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.145f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, top, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, top, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, bottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.58f, PhaseKey.SQUEEZE, 0.49f, cueIndex = 1),
                PhaseWindow(0.58f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 13. Barbell Hip Thrust (Upper back pivots on bench while barbell rides across hip crease)
    val bbHipThrust: ExerciseAnimationSpec = run {
        // Bottom hip at (~0.08, 0.22); hands hold barbell over front of hip crease with plate bottom >= 0.07m.
        val bottom = PoseAngles(
            anchorX = 0.50f, anchorY = 0f,
            shinAngle = 104f, thighRelAngle = 114f, footAngle = 0f,
            lumbarAngle = 144f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.11f, handTargetY = 0.375f, armBendDir = -1f
        )
        val lockout = PoseAngles(
            anchorX = 0.50f, anchorY = 0f,
            shinAngle = 92f, thighRelAngle = 88f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = -10f,
            handTargetX = 0.06f, handTargetY = 0.640f, armBendDir = -1f
        )
        ExerciseAnimationSpec(
            exerciseId = "bb_hip_thrust",
            cycleDurationMs = 2900,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(
                plateRadius = 0.195f,
                mount = BarbellMount.HANDS,
                bench = EquipmentProp.Bench(x = -0.64f, length = 0.48f, height = 0.42f, width = 0.44f, hasRack = false)
            ),
            viewport = WorldRect(minX = -1.04f, minY = -0.10f, maxX = 0.96f, maxY = 1.15f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NEUTRAL_SPINE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                kneeOutZ = 0.04f,
                gripHalfWidth = 0.26f,
                elbowFlareZ = 0.05f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, bottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, bottom, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.42f, PhaseKey.DRIVE_UP, 0.28f, cueIndex = 1),
                PhaseWindow(0.42f, 0.58f, PhaseKey.LOCKOUT, 0.50f, cueIndex = 1),
                PhaseWindow(0.58f, 0.86f, PhaseKey.LOWER, 0.72f, cueIndex = 2),
                PhaseWindow(0.86f, 1.00f, PhaseKey.SET, 0.94f, cueIndex = 0)
            )
        )
    }

    // 14. Standing Calf Raise (Controlled rise onto balls of feet and slow heel descent)
    val standingCalfRaise: ExerciseAnimationSpec = run {
        val bottom = PoseAngles(
            anchorX = 0f, anchorY = 0f,
            shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -85f, elbowRelAngle = 14f, footAngle = 0f
        )
        val top = PoseAngles(
            anchorX = 0f, anchorY = 0.082f,
            shinAngle = 89f, thighRelAngle = 2f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -84f, elbowRelAngle = 14f, footAngle = -28f
        )
        val toes = setOf(Contact.TOES_PINNED)
        ExerciseAnimationSpec(
            exerciseId = "standing_calf_raise",
            cycleDurationMs = 2600,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.80f, minY = -0.10f, maxX = 0.84f, maxY = 2.02f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(
                stanceHalfWidth = 0.135f,
                gripHalfWidth = 0.21f,
                elbowFlareZ = 0.02f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, bottom, SegmentEasing.EASE_IN_OUT, toes),
                Keyframe(0.42f, top, SegmentEasing.HOLD, toes),
                Keyframe(0.58f, top, SegmentEasing.EASE_IN_OUT, toes),
                Keyframe(0.86f, bottom, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, bottom, SegmentEasing.HOLD, feet)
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

    // 15. Dumbbell Hip Thrust (Bench-supported glute bridge with single heavy dumbbell seated on hip crease)
    val dbHipThrust: ExerciseAnimationSpec = bbHipThrust.derive(
        exerciseId = "db_hip_thrust",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.068f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.LATERAL_Z,
            attachment = HandAttachment.CENTERED_BOTH,
            bench = EquipmentProp.Bench(x = -0.64f, length = 0.48f, height = 0.42f, width = 0.44f, hasRack = false)
        ),
        formGuide = FormGuide.NEUTRAL_SPINE,
        lateral = bbHipThrust.lateral.copy(gripHalfWidth = 0.11f, defaultYawDeg = 30f)
    ) { kf ->
        val p = kf.pose
        val isLockout = p.lumbarAngle > 165f
        kf.copy(
            pose = p.copy(
                handTargetX = if (isLockout) 0.08f else 0.12f,
                handTargetY = if (isLockout) 0.642f else 0.375f
            )
        )
    }

    // 16. Dumbbell Romanian Deadlift (Controlled hip hinge tracking dumbbells close down thighs)
    val dbRdl: ExerciseAnimationSpec = HingeRowAnimations.rdlBb.copy(
        exerciseId = "db_rdl",
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.066f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.INLINE_X,
            attachment = HandAttachment.BOTH_HANDS
        ),
        formGuide = FormGuide.NEUTRAL_SPINE,
        lateral = HingeRowAnimations.rdlBb.lateral.copy(gripHalfWidth = 0.255f, defaultYawDeg = 26f)
    )

    // 17. B-Stance RDL (True staggered kickstand rear-foot dumbbell hip hinge biasing lead leg)
    val bStanceRdl: ExerciseAnimationSpec = HingeRowAnimations.rdlBb.derive(
        exerciseId = "b_stance_rdl",
        cycleDurationMs = 3100,
        prop = EquipmentProp.Dumbbell(
            headRadius = 0.065f,
            handleHalfLen = 0.055f,
            orientation = DumbbellOrientation.INLINE_X,
            attachment = HandAttachment.BOTH_HANDS
        ),
        viewport = WorldRect(minX = -0.92f, minY = -0.10f, maxX = 0.90f, maxY = 1.92f),
        formGuide = FormGuide.NEUTRAL_SPINE,
        lateral = LateralProfile(
            stanceHalfWidth = 0.155f,
            kneeOutZ = 0.02f,
            gripHalfWidth = 0.255f,
            elbowFlareZ = 0.03f,
            defaultYawDeg = 32f
        )
    ) { kf ->
        val p = kf.pose
        val isTop = p.lumbarAngle > 80f
        val isHinged = p.lumbarAngle < 45f
        kf.copy(
            pose = p.copy(
                anchorX = 0.06f,
                shinAngle = if (isTop) 86f else if (isHinged) 85f else 86f,
                thighRelAngle = if (isTop) 10f else p.thighRelAngle,
                farAnchorX = -0.22f,
                farAnchorY = 0.065f,
                farLegBendDir = 1f,
                farFootAngle = -24f,
                lumbarAngle = if (isHinged) 27f else p.lumbarAngle,
                handTargetX = (p.handTargetX ?: 0.115f) + 0.06f
            )
        )
    }

    // 18. Sumo Goblet Squat (Wide-stance externally rotated dumbbell squat targeting glutes and adductors)
    val dbSumoSquat: ExerciseAnimationSpec = SquatAnimations.gobletSquat.copy(
        exerciseId = "db_sumo_squat",
        lateral = LateralProfile(
            stanceHalfWidth = 0.31f,
            kneeOutZ = 0.10f,
            toeOutZ = 0.085f,
            gripHalfWidth = 0.10f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 34f
        )
    )

    // 19. Curtsy Lunge (True 3D diagonal crossover reverse lunge emphasizing glute medius)
    val curtsyLunge: ExerciseAnimationSpec = LungeBoxSquatAnimations.reverseLunge.derive(
        exerciseId = "curtsy_lunge",
        lateral = LungeBoxSquatAnimations.reverseLunge.lateral.copy(
            stanceHalfWidth = 0.155f,
            kneeOutZ = 0.04f,
            defaultYawDeg = 56f
        )
    ) { kf ->
        val p = kf.pose
        val isDeep = p.thighRelAngle > 60f
        val isMid = p.thighRelAngle in 20f..60f
        kf.copy(
            pose = p.copy(
                farFootZOffset = when {
                    isDeep -> 0.42f
                    isMid -> 0.22f
                    else -> 0f
                }
            )
        )
    }

    // 20. Frog Pump (Supine externally rotated soles-together glute bridge isolation with braced floor elbows)
    val frogPump: ExerciseAnimationSpec = OlympicHingeAnimations.gluteBridge.derive(
        exerciseId = "frog_pump",
        cycleDurationMs = 2200,
        lateral = LateralProfile(
            stanceHalfWidth = 0.055f,
            kneeOutZ = 0.25f,
            toeOutZ = -0.02f,
            gripHalfWidth = 0.26f,
            elbowFlareZ = 0.08f,
            defaultYawDeg = 38f
        )
    ) { kf ->
        val p = kf.pose
        kf.copy(
            pose = p.copy(
                shoulderAngle = -26f,
                elbowRelAngle = 28f
            )
        )
    }

    // 21. Donkey Kickback (Quadruped bent-knee hip extension driving dorsiflexed heel toward ceiling)
    val gluteKickback: ExerciseAnimationSpec = PlankIsometricAnimations.birdDog.derive(
        exerciseId = "glute_kickback",
        cycleDurationMs = 3000,
        formGuide = FormGuide.NONE,
        motionPathTarget = MotionPathTarget.FOOT
    ) { kf ->
        val p = kf.pose
        val nearExtended = p.thighRelAngle > 90f
        val farExtended = (p.farThighRelAngle ?: -90f) > 90f
        kf.copy(
            pose = p.copy(
                handTargetX = 0.32f,
                handTargetY = 0.02f,
                farHandTargetX = 0.32f,
                farHandTargetY = 0.02f,
                thighRelAngle = if (nearExtended) 166f else p.thighRelAngle,
                shinAngle = if (nearExtended) 92f else p.shinAngle,
                footAngle = if (nearExtended) -178f else p.footAngle,
                farThighRelAngle = if (farExtended) 166f else p.farThighRelAngle,
                farShinAngle = if (farExtended) 92f else p.farShinAngle,
                farFootAngle = if (farExtended) -178f else p.farFootAngle
            )
        )
    }

    // 22. Kettlebell Sumo Deadlift (Wide-stance vertical-shin kettlebell pull between feet)
    val kbSumoDeadlift: ExerciseAnimationSpec = HingeRowAnimations.deadlift.derive(
        exerciseId = "kb_sumo_deadlift",
        cycleDurationMs = 3000,
        prop = EquipmentProp.Kettlebell(
            bodyRadius = 0.090f,
            handleHeight = 0.088f,
            attachment = HandAttachment.CENTERED_BOTH
        ),
        teachingFrameT = 0.26f,
        formGuide = FormGuide.NEUTRAL_SPINE,
        lateral = LateralProfile(
            stanceHalfWidth = 0.31f,
            kneeOutZ = 0.105f,
            toeOutZ = 0.09f,
            gripHalfWidth = 0.09f,
            elbowFlareZ = 0.04f,
            defaultYawDeg = 32f
        )
    ) { kf ->
        val p = kf.pose
        val isBottom = p.lumbarAngle < 35f
        kf.copy(
            pose = p.copy(
                lumbarAngle = if (isBottom) 33f else p.lumbarAngle,
                handTargetX = if (isBottom) 0.115f else p.handTargetX,
                handTargetY = if (isBottom) 0.315f else p.handTargetY
            ),
            contacts = setOf(Contact.FEET_FLAT)
        )
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        dbBenchPress,
        inclineDbPress,
        arnoldPress,
        dbLateralRaise,
        dbTricepExt,
        skullCrusher,
        chinup,
        bbBicepCurl,
        dbBicepCurl,
        dbHammerCurl,
        dbRearDeltFly,
        bbShrug,
        bbHipThrust,
        standingCalfRaise,
        dbHipThrust,
        dbRdl,
        bStanceRdl,
        dbSumoSquat,
        curtsyLunge,
        frogPump,
        gluteKickback,
        kbSumoDeadlift
    )
}
