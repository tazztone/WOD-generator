package com.wodgen.ultimate.engine.animation

import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.defaultSkeleton
import com.wodgen.ultimate.engine.animation.AnimationAuthoringHelpers.derive

/**
 * Olympic Lifting & Posterior-Chain Hinge animations (12 specs):
 * Clean, Power Clean, Snatch, Power Snatch, Alt DB Snatch, DB Hang Snatch, DB Clean,
 * Devil Press, Single-Leg Deadlift, Glute Bridge, Single-Leg Glute Bridge, Back Extension.
 * Pure Kotlin (zero Android/Compose imports).
 */
internal object OlympicHingeAnimations {

    private val feet = setOf(Contact.FEET_FLAT)
    private val onFloor = setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)

    // 1. Barbell Squat Clean (Competition bar path + true anterior-deltoid front-rack shelf contact)
    val cleanBb: ExerciseAnimationSpec = run {
        val floorSetup = PoseAngles(
            anchorX = 0f, shinAngle = 78f, thighRelAngle = 98f,
            lumbarAngle = 28f, thoracicRelAngle = 2f, neckRelAngle = 2f,
            handTargetX = 0.115f, handTargetY = 0.240f, armBendDir = -1f, footAngle = 0f
        )
        val passKnee = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 44f,
            lumbarAngle = 54f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.105f, handTargetY = 0.715f, armBendDir = -1f, footAngle = 0f
        )
        val tripleExt = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            handTargetX = 0.120f, handTargetY = 1.080f, armBendDir = -1f, footAngle = 0f
        )
        val catchBottom = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 62f, thighRelAngle = 128f,
                lumbarAngle = 76f, thoracicRelAngle = 2f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        val standRack = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f
            ),
            defaultSkeleton
        )
        ExerciseAnimationSpec(
            exerciseId = "clean_bb",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.86f, minY = -0.10f, maxX = 0.92f, maxY = 2.02f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.16f,
                kneeOutZ = 0.04f,
                gripHalfWidth = 0.26f,
                elbowFlareZ = 0.06f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(0.10f, floorSetup, SegmentEasing.EASE_IN, feet),
                Keyframe(0.22f, passKnee, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.32f, tripleExt, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, catchBottom, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, catchBottom, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.66f, standRack, SegmentEasing.HOLD, feet),
                Keyframe(0.76f, standRack, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, passKnee, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.94f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(1.00f, floorSetup, SegmentEasing.HOLD, onFloor)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.36f, PhaseKey.PULL, 0.30f, cueIndex = 1),
                PhaseWindow(0.36f, 0.54f, PhaseKey.BOTTOM, 0.44f, cueIndex = 2),
                PhaseWindow(0.54f, 0.76f, PhaseKey.LOCKOUT, 0.68f, cueIndex = 2),
                PhaseWindow(0.76f, 1.00f, PhaseKey.LOWER, 0.86f, cueIndex = 0)
            )
        )
    }

    // 2. Barbell Power Clean (Quarter-squat catch seated flush on anterior deltoids)
    val powerCleanBb: ExerciseAnimationSpec = cleanBb.derive(
        exerciseId = "pwr_clean",
        cycleDurationMs = 3000,
        teachingFrameT = 0.46f
    ) { kf ->
        if (kf.t in 0.40f..0.52f) {
            kf.copy(
                pose = KinematicsEvaluator.withFrontRackContact(
                    PoseAngles(
                        anchorX = 0f, shinAngle = 78f, thighRelAngle = 52f,
                        lumbarAngle = 76f, thoracicRelAngle = 1f, neckRelAngle = 2f,
                        armBendDir = -1f, footAngle = 0f
                    ),
                    defaultSkeleton
                )
            )
        } else {
            kf
        }
    }

    // 3. Barbell Squat Snatch (Wide-grip competition close bar path with chin-clear vertical pull)
    val snatchBb: ExerciseAnimationSpec = run {
        val floorSetup = PoseAngles(
            anchorX = 0f, shinAngle = 78f, thighRelAngle = 98f,
            lumbarAngle = 26f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            handTargetX = 0.115f, handTargetY = 0.240f, armBendDir = -1f, footAngle = 0f
        )
        val passKnee = PoseAngles(
            anchorX = 0f, shinAngle = 88f, thighRelAngle = 46f,
            lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f,
            handTargetX = 0.105f, handTargetY = 0.700f, armBendDir = -1f, footAngle = 0f
        )
        val hipPull = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 6f,
            handTargetX = 0.125f, handTargetY = 1.360f, armBendDir = -1f, footAngle = 0f
        )
        val turnover = PoseAngles(
            anchorX = 0f, shinAngle = 72f, thighRelAngle = 82f,
            lumbarAngle = 76f, thoracicRelAngle = 1f, neckRelAngle = 4f,
            handTargetX = 0.065f, handTargetY = 1.600f, armBendDir = -1f, footAngle = 0f
        )
        val ohsCatch = PoseAngles(
            anchorX = 0f, shinAngle = 62f, thighRelAngle = 128f,
            lumbarAngle = 68f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            handTargetX = 0.015f, handTargetY = 1.445f, armBendDir = -1f, footAngle = 0f
        )
        val ohsAscent = PoseAngles(
            anchorX = 0f, shinAngle = 76f, thighRelAngle = 64f,
            lumbarAngle = 79f, thoracicRelAngle = 1f, neckRelAngle = 2f,
            handTargetX = 0.015f, handTargetY = 1.845f, armBendDir = -1f, footAngle = 0f
        )
        val standLockout = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.025f, handTargetY = 2.020f, armBendDir = -1f, footAngle = 0f
        )
        val midReturn = PoseAngles(
            anchorX = 0f, shinAngle = 87f, thighRelAngle = 18f,
            lumbarAngle = 88f, thoracicRelAngle = 0f, neckRelAngle = 8f,
            handTargetX = 0.130f, handTargetY = 1.460f, armBendDir = -1f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "snatch_bb",
            cycleDurationMs = 3500,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Barbell(plateRadius = 0.215f, mount = BarbellMount.HANDS),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.40f),
            teachingFrameT = 0.45f,
            formGuide = FormGuide.BAR_PATH_LINE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.165f,
                kneeOutZ = 0.045f,
                gripHalfWidth = 0.42f,
                elbowFlareZ = 0.24f,
                defaultYawDeg = 30f
            ),
            keyframes = listOf(
                Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(0.10f, floorSetup, SegmentEasing.EASE_IN, feet),
                Keyframe(0.22f, passKnee, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.32f, hipPull, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.37f, turnover, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, ohsCatch, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, ohsCatch, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.58f, ohsAscent, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.66f, standLockout, SegmentEasing.HOLD, feet),
                Keyframe(0.75f, standLockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.84f, midReturn, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.91f, passKnee, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.96f, floorSetup, SegmentEasing.HOLD, onFloor),
                Keyframe(1.00f, floorSetup, SegmentEasing.HOLD, onFloor)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.12f, PhaseKey.SET, 0.05f, cueIndex = 0),
                PhaseWindow(0.12f, 0.36f, PhaseKey.PULL, 0.30f, cueIndex = 1),
                PhaseWindow(0.36f, 0.54f, PhaseKey.BOTTOM, 0.45f, cueIndex = 2),
                PhaseWindow(0.54f, 0.76f, PhaseKey.LOCKOUT, 0.68f, cueIndex = 2),
                PhaseWindow(0.76f, 1.00f, PhaseKey.LOWER, 0.86f, cueIndex = 0)
            )
        )
    }

    // 4. Barbell Power Snatch (Quarter-squat overhead catch with tight competition bar path)
    val powerSnatchBb: ExerciseAnimationSpec = snatchBb.derive(
        exerciseId = "pwr_snatch",
        cycleDurationMs = 3100,
        teachingFrameT = 0.46f
    ) { kf ->
        when {
            kf.t in 0.35f..0.39f -> kf.copy(
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 84f, thighRelAngle = 28f,
                    lumbarAngle = 86f, thoracicRelAngle = 0.5f, neckRelAngle = 6f,
                    handTargetX = 0.110f, handTargetY = 1.720f, armBendDir = -1f, footAngle = 0f
                )
            )
            kf.t in 0.40f..0.52f -> kf.copy(
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 78f, thighRelAngle = 52f,
                    lumbarAngle = 78f, thoracicRelAngle = 1f, neckRelAngle = 2f,
                    handTargetX = 0.045f, handTargetY = 1.880f, armBendDir = -1f, footAngle = 0f
                )
            )
            kf.t in 0.55f..0.61f -> kf.copy(
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 84f, thighRelAngle = 26f,
                    lumbarAngle = 84f, thoracicRelAngle = 0.5f, neckRelAngle = 0f,
                    handTargetX = 0.030f, handTargetY = 2.005f, armBendDir = -1f, footAngle = 0f
                )
            )
            else -> kf
        }
    }

    // 5. Alternating DB Snatch (Single-arm floor-to-overhead punch with dynamic DB handle rotation)
    val snatchDb: ExerciseAnimationSpec = run {
        val floorSetup = PoseAngles(
            anchorX = 0f, shinAngle = 72f, thighRelAngle = 108f,
            lumbarAngle = 22f, thoracicRelAngle = 2f, neckRelAngle = 4f,
            handTargetX = 0.21f, handTargetY = 0.16f, armBendDir = -1f,
            farShoulderAngle = -125f, farElbowRelAngle = 20f,
            torsoTwistDeg = -10f, footAngle = 0f,
            dbAxisYawDeg = 0f
        )
        val highPull = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 92f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.16f, handTargetY = 1.38f, armBendDir = -1f,
            farShoulderAngle = -112f, farElbowRelAngle = 15f,
            torsoTwistDeg = 4f, footAngle = 0f,
            dbAxisYawDeg = 48f
        )
        val catchOverhead = PoseAngles(
            anchorX = 0f, shinAngle = 82f, thighRelAngle = 36f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.04f, handTargetY = 1.96f, armBendDir = -1f,
            farShoulderAngle = -105f, farElbowRelAngle = 15f,
            torsoTwistDeg = 0f, footAngle = 0f,
            dbAxisYawDeg = 84f
        )
        val lockout = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.02f, handTargetY = 2.04f, armBendDir = -1f,
            farShoulderAngle = -96f, farElbowRelAngle = 10f,
            torsoTwistDeg = 0f, footAngle = 0f,
            dbAxisYawDeg = 85f
        )
        ExerciseAnimationSpec(
            exerciseId = "snatch_db",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.066f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.RIGHT_ONLY
            ),
            viewport = WorldRect(minX = -0.88f, minY = -0.10f, maxX = 0.94f, maxY = 2.34f),
            teachingFrameT = 0.42f,
            formGuide = FormGuide.LOCKOUT_STACK,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.21f,
                kneeOutZ = 0.05f,
                gripHalfWidth = 0.24f,
                elbowFlareZ = 0.14f,
                defaultYawDeg = 32f
            ),
            keyframes = listOf(
                Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, feet),
                Keyframe(0.12f, floorSetup, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.30f, highPull, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, catchOverhead, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.52f, lockout, SegmentEasing.HOLD, feet),
                Keyframe(0.64f, lockout, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.78f, highPull, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.92f, floorSetup, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, floorSetup, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.44f, PhaseKey.PULL, 0.30f, cueIndex = 1),
                PhaseWindow(0.44f, 0.66f, PhaseKey.LOCKOUT, 0.56f, cueIndex = 2),
                PhaseWindow(0.66f, 0.92f, PhaseKey.LOWER, 0.78f, cueIndex = 1),
                PhaseWindow(0.92f, 1.00f, PhaseKey.SET, 0.95f, cueIndex = 0)
            )
        )
    }

    // 6. DB Hang Snatch (Starts from hang hinge above knee rather than floor)
    val dbSnatchHang: ExerciseAnimationSpec = snatchDb.derive(
        exerciseId = "db_snatch_hang",
        cycleDurationMs = 2500
    ) { kf ->
        if (kf.t <= 0.15f || kf.t >= 0.90f) {
            kf.copy(
                easing = if (kf.t in 0.10f..0.15f) SegmentEasing.EASE_IN_OUT else kf.easing,
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 84f, thighRelAngle = 58f,
                    lumbarAngle = 44f, thoracicRelAngle = 1f, neckRelAngle = 2f,
                    handTargetX = 0.14f, handTargetY = 0.62f, armBendDir = -1f,
                    farShoulderAngle = -118f, farElbowRelAngle = 18f,
                    torsoTwistDeg = -6f, footAngle = 0f,
                    dbAxisYawDeg = 0f
                )
            )
        } else {
            kf
        }
    }

    // 7. DB Power Clean (Dual DB hinge from shins to anterior-delt front-rack quarter-squat catch)
    val dbClean: ExerciseAnimationSpec = run {
        val lowPull = PoseAngles(
            anchorX = 0f, shinAngle = 76f, thighRelAngle = 98f,
            lumbarAngle = 28f, thoracicRelAngle = 2f, neckRelAngle = 2f,
            handTargetX = 0.11f, handTargetY = 0.30f, armBendDir = -1f, footAngle = 0f,
            dbAxisYawDeg = 0f, dbForearmAlign = 0.15f
        )
        val shrug = PoseAngles(
            anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
            lumbarAngle = 91f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.12f, handTargetY = 1.04f, armBendDir = -1f, footAngle = 0f,
            dbAxisYawDeg = 8f, dbForearmAlign = 0.25f
        )
        val catchRack = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 78f, thighRelAngle = 46f,
                lumbarAngle = 80f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f,
                dbAxisYawDeg = 22f, dbForearmAlign = 0.45f
            ),
            defaultSkeleton,
            fwdOffset = 0.132f,
            upOffset = 0.044f
        )
        val standRack = KinematicsEvaluator.withFrontRackContact(
            PoseAngles(
                anchorX = 0f, shinAngle = 90f, thighRelAngle = 0f,
                lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
                armBendDir = -1f, footAngle = 0f,
                dbAxisYawDeg = 22f, dbForearmAlign = 0.45f
            ),
            defaultSkeleton,
            fwdOffset = 0.132f,
            upOffset = 0.044f
        )
        ExerciseAnimationSpec(
            exerciseId = "db_clean",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.065f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -0.84f, minY = -0.10f, maxX = 0.90f, maxY = 1.98f),
            teachingFrameT = 0.44f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.155f,
                kneeOutZ = 0.03f,
                gripHalfWidth = 0.27f,
                elbowFlareZ = 0.08f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, lowPull, SegmentEasing.HOLD, feet),
                Keyframe(0.12f, lowPull, SegmentEasing.BALLISTIC, feet),
                Keyframe(0.28f, shrug, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, catchRack, SegmentEasing.HOLD, feet),
                Keyframe(0.50f, catchRack, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.64f, standRack, SegmentEasing.HOLD, feet),
                Keyframe(0.74f, standRack, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.90f, lowPull, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, lowPull, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.14f, PhaseKey.SET, 0.06f, cueIndex = 0),
                PhaseWindow(0.14f, 0.36f, PhaseKey.PULL, 0.28f, cueIndex = 1),
                PhaseWindow(0.36f, 0.54f, PhaseKey.BOTTOM, 0.44f, cueIndex = 2),
                PhaseWindow(0.54f, 0.74f, PhaseKey.LOCKOUT, 0.66f, cueIndex = 2),
                PhaseWindow(0.74f, 1.00f, PhaseKey.LOWER, 0.84f, cueIndex = 0)
            )
        )
    }

    // 8. Devil Press (DB chest-to-floor burpee + double DB swing-snatch overhead with dynamic DB yaw)
    val devilPress: ExerciseAnimationSpec = run {
        val standOverhead = PoseAngles(
            anchorX = 0f, anchorY = 0.95f,
            thighRelAngle = -90f, shinAngle = -90f, footAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.04f, handTargetY = 2.02f, armBendDir = -1f,
            dbAxisYawDeg = 76f
        )
        val rackLower = PoseAngles(
            anchorX = -0.06f, anchorY = 0.90f,
            thighRelAngle = -64f, shinAngle = -104f, footAngle = 0f,
            lumbarAngle = 72f, thoracicRelAngle = 0f, neckRelAngle = 2f,
            handTargetX = 0.38f, handTargetY = 1.24f, armBendDir = -1f,
            dbAxisYawDeg = 32f
        )
        val hingeDown = PoseAngles(
            anchorX = -0.03f, anchorY = 0.835f,
            thighRelAngle = -56f, shinAngle = -124f, footAngle = 0f,
            lumbarAngle = -37f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.30f, handTargetY = 0.07f, armBendDir = -1f,
            dbAxisYawDeg = 0f
        )
        val kickBack = PoseAngles(
            anchorX = -0.30f, anchorY = 0.82f,
            thighRelAngle = -144f, shinAngle = -168f, footAngle = -50f,
            lumbarAngle = -31f, thoracicRelAngle = 0f, neckRelAngle = 14f,
            handTargetX = 0.30f, handTargetY = 0.07f, armBendDir = -1f,
            dbAxisYawDeg = 0f
        )
        val proneBottom = PoseAngles(
            anchorX = -0.34f, anchorY = 0.21f,
            thighRelAngle = -175f, shinAngle = -176f, footAngle = -152f,
            lumbarAngle = 4f, thoracicRelAngle = 4f, neckRelAngle = 6f,
            handTargetX = 0.30f, handTargetY = 0.07f, armBendDir = -1f,
            dbAxisYawDeg = 0f
        )
        val hopWideHike = PoseAngles(
            anchorX = -0.07f, anchorY = 0.80f,
            thighRelAngle = -50f, shinAngle = -126f, footAngle = 0f,
            lumbarAngle = -24f, thoracicRelAngle = 0f, neckRelAngle = 12f,
            handTargetX = 0.30f, handTargetY = 0.08f, armBendDir = -1f,
            dbAxisYawDeg = 0f
        )
        val riseMid = PoseAngles(
            anchorX = -0.045f, anchorY = 0.915f,
            thighRelAngle = -69f, shinAngle = -109f, footAngle = 0f,
            lumbarAngle = 38f, thoracicRelAngle = 0f, neckRelAngle = 4f,
            handTargetX = 0.36f, handTargetY = 0.72f, armBendDir = -1f,
            dbAxisYawDeg = 18f
        )
        val swingMid = PoseAngles(
            anchorX = -0.02f, anchorY = 0.955f,
            thighRelAngle = -88f, shinAngle = -92f, footAngle = 0f,
            lumbarAngle = 86f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.36f, handTargetY = 1.24f, armBendDir = -1f,
            dbAxisYawDeg = 46f
        )
        ExerciseAnimationSpec(
            exerciseId = "devil_press",
            cycleDurationMs = 3800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.064f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -1.42f, minY = -0.10f, maxX = 0.92f, maxY = 2.34f),
            teachingFrameT = 0.70f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.22f,
                kneeOutZ = 0.04f,
                gripHalfWidth = 0.29f,
                elbowFlareZ = 0.08f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, standOverhead, SegmentEasing.HOLD, feet),
                Keyframe(0.03f, standOverhead, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.15f, rackLower, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.27f, hingeDown, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.35f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.42f, proneBottom, SegmentEasing.HOLD, setOf(Contact.TOES_PINNED, Contact.HANDS_PINNED)),
                Keyframe(0.49f, proneBottom, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.56f, kickBack, SegmentEasing.EASE_IN_OUT, setOf(Contact.HANDS_PINNED)),
                Keyframe(0.64f, hopWideHike, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.70f, riseMid, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.76f, swingMid, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.88f, standOverhead, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, standOverhead, SegmentEasing.HOLD, feet)
            ),
            phases = listOf(
                PhaseWindow(0.00f, 0.24f, PhaseKey.DESCEND, 0.16f, cueIndex = 0),
                PhaseWindow(0.24f, 0.46f, PhaseKey.BOTTOM, 0.38f, cueIndex = 0),
                PhaseWindow(0.46f, 0.72f, PhaseKey.DRIVE_UP, 0.64f, cueIndex = 1),
                PhaseWindow(0.72f, 1.00f, PhaseKey.LOCKOUT, 0.84f, cueIndex = 2)
            )
        )
    }

    // 9. Single-Leg Deadlift (Balance hinge into horizontal T with dual DBs)
    val singleLegDeadlift: ExerciseAnimationSpec = run {
        val stand = PoseAngles(
            anchorX = 0f, shinAngle = 89f, thighRelAngle = 2f,
            farThighRelAngle = -94f, farShinAngle = -96f, farFootAngle = 0f,
            lumbarAngle = 90f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.06f, handTargetY = 0.90f, armBendDir = -1f, footAngle = 0f
        )
        val midHinge = PoseAngles(
            anchorX = 0f, shinAngle = 85f, thighRelAngle = 14f,
            farThighRelAngle = -142f, farShinAngle = -144f, farFootAngle = -40f,
            lumbarAngle = 46f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.26f, handTargetY = 0.76f, armBendDir = -1f, footAngle = 0f
        )
        val fullT = PoseAngles(
            anchorX = 0f, shinAngle = 84f, thighRelAngle = 18f,
            farThighRelAngle = 176f, farShinAngle = 174f, farFootAngle = -82f,
            lumbarAngle = 6f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            handTargetX = 0.44f, handTargetY = 0.48f, armBendDir = -1f, footAngle = 0f
        )
        ExerciseAnimationSpec(
            exerciseId = "sl_deadlift",
            cycleDurationMs = 3400,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.Dumbbell(
                headRadius = 0.065f,
                handleHalfLen = 0.055f,
                orientation = DumbbellOrientation.INLINE_X,
                attachment = HandAttachment.BOTH_HANDS
            ),
            viewport = WorldRect(minX = -1.10f, minY = -0.10f, maxX = 1.05f, maxY = 1.92f),
            teachingFrameT = 0.48f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HAND,
            lateral = LateralProfile(
                stanceHalfWidth = 0.13f,
                gripHalfWidth = 0.265f,
                elbowFlareZ = 0.03f,
                defaultYawDeg = 26f
            ),
            keyframes = listOf(
                Keyframe(0.00f, stand, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, stand, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.28f, midHinge, SegmentEasing.EASE_OUT, feet),
                Keyframe(0.42f, fullT, SegmentEasing.HOLD, feet),
                Keyframe(0.56f, fullT, SegmentEasing.EASE_IN, feet),
                Keyframe(0.72f, midHinge, SegmentEasing.EASE_OUT, feet),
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

    // 10. Glute Bridge (Supine floor hip thrust to straight knee-hip-shoulder line)
    val gluteBridge: ExerciseAnimationSpec = run {
        // Supine on floor: shoulders stay grounded near (-0.42, 0.12), feet planted around (+0.52, 0.08).
        val floorRest = PoseAngles(
            anchorX = 0.10f, anchorY = 0.12f,
            thighRelAngle = 42f, shinAngle = -48f, footAngle = 0f,
            lumbarAngle = 180f, thoracicRelAngle = 0f, neckRelAngle = 0f,
            shoulderAngle = -8f, elbowRelAngle = 6f
        )
        val bridgePeak = PoseAngles(
            anchorX = 0.18f, anchorY = 0.38f,
            thighRelAngle = 15f, shinAngle = -70f, footAngle = 0f,
            lumbarAngle = 207f, thoracicRelAngle = -2f, neckRelAngle = -14f,
            shoulderAngle = -18f, elbowRelAngle = 16f
        )
        ExerciseAnimationSpec(
            exerciseId = "glute_bridge",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 0.96f, maxY = 0.78f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.HIP,
            lateral = LateralProfile(stanceHalfWidth = 0.15f, gripHalfWidth = 0.24f, defaultYawDeg = 28f),
            keyframes = listOf(
                Keyframe(0.00f, floorRest, SegmentEasing.HOLD, feet),
                Keyframe(0.14f, floorRest, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.42f, bridgePeak, SegmentEasing.HOLD, feet),
                Keyframe(0.58f, bridgePeak, SegmentEasing.EASE_IN_OUT, feet),
                Keyframe(0.86f, floorRest, SegmentEasing.HOLD, feet),
                Keyframe(1.00f, floorRest, SegmentEasing.HOLD, feet)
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

    // 11. Single-Leg Glute Bridge (Far leg extended inline with elevated thigh)
    val singleLegGluteBridge: ExerciseAnimationSpec = gluteBridge.derive(
        exerciseId = "single_leg_glute_bridge",
        cycleDurationMs = 2900,
        viewport = WorldRect(minX = -0.96f, minY = -0.10f, maxX = 1.12f, maxY = 1.25f)
    ) { kf ->
        val p = kf.pose
        val isTop = p.anchorY > 0.25f
        kf.copy(
            pose = p.copy(
                farThighRelAngle = if (isTop) 26f else 44f,
                farShinAngle = if (isTop) 26f else 42f,
                farFootAngle = 70f
            )
        )
    }

    // 12. Back Extension (Prone bodyweight arch-up with feet anchored and hands at temples)
    val backExtension: ExerciseAnimationSpec = run {
        // Prone on floor: feet extend left (-X), chest/head extend right (+X) and lift cleanly into arch.
        val proneFlat = PoseAngles(
            anchorX = -0.04f, anchorY = 0.14f,
            thighRelAngle = 179f, shinAngle = 180f, footAngle = -140f,
            lumbarAngle = 4f, thoracicRelAngle = 2f, neckRelAngle = 0f,
            shoulderAngle = 10f, elbowRelAngle = -148f
        )
        val archPeak = PoseAngles(
            anchorX = -0.04f, anchorY = 0.14f,
            thighRelAngle = 178f, shinAngle = 180f, footAngle = -140f,
            lumbarAngle = 24f, thoracicRelAngle = 14f, neckRelAngle = 0f,
            shoulderAngle = 42f, elbowRelAngle = -144f
        )
        ExerciseAnimationSpec(
            exerciseId = "back_extension",
            cycleDurationMs = 2800,
            skeleton = defaultSkeleton,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.None,
            viewport = WorldRect(minX = -1.12f, minY = -0.10f, maxX = 0.96f, maxY = 0.86f),
            teachingFrameT = 0.50f,
            formGuide = FormGuide.NONE,
            motionPathTarget = MotionPathTarget.CHEST,
            lateral = LateralProfile(
                stanceHalfWidth = 0.12f,
                gripHalfWidth = 0.14f,
                elbowFlareZ = 0.22f,
                defaultYawDeg = 28f
            ),
            keyframes = listOf(
                Keyframe(0.00f, proneFlat, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.14f, proneFlat, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.42f, archPeak, SegmentEasing.HOLD, emptySet()),
                Keyframe(0.58f, archPeak, SegmentEasing.EASE_IN_OUT, emptySet()),
                Keyframe(0.86f, proneFlat, SegmentEasing.HOLD, emptySet()),
                Keyframe(1.00f, proneFlat, SegmentEasing.HOLD, emptySet())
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

    // 13. Hang Power Clean (Barbell starting above knees -> explosive triple ext -> front-delt rack catch)
    val hangPowerCleanBb: ExerciseAnimationSpec = powerCleanBb.derive(
        exerciseId = "hang_pwr_clean",
        cycleDurationMs = 2600,
        teachingFrameT = 0.44f
    ) { kf ->
        when {
            kf.t <= 0.12f || kf.t >= 0.92f -> kf.copy(
                contacts = feet,
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 86f, thighRelAngle = 48f,
                    lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f,
                    handTargetX = 0.110f, handTargetY = 0.660f, armBendDir = -1f, footAngle = 0f
                )
            )
            else -> kf
        }
    }

    // 14. Single-Arm KB Clean (Hang hike -> explosive hip drive -> forearm-nested FRONT_RACK catch)
    val kbClean: ExerciseAnimationSpec = dbClean.derive(
        exerciseId = "kb_clean",
        cycleDurationMs = 2700,
        prop = EquipmentProp.Kettlebell(
            bodyRadius = 0.086f,
            handleHeight = 0.082f,
            attachment = HandAttachment.RIGHT_ONLY
        ),
        lateral = dbClean.lateral.copy(gripHalfWidth = 0.22f, elbowFlareZ = 0.06f, defaultYawDeg = 30f)
    ) { kf ->
        val p = kf.pose
        when {
            kf.t <= 0.14f || kf.t >= 0.88f -> kf.copy(
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 84f, thighRelAngle = 52f,
                    lumbarAngle = 48f, thoracicRelAngle = 1f, neckRelAngle = 2f,
                    handTargetX = 0.12f, handTargetY = 0.62f, armBendDir = -1f,
                    farShoulderAngle = -118f, farElbowRelAngle = 18f,
                    torsoTwistDeg = -6f, footAngle = 0f,
                    kbPoseMode = KettlebellPoseMode.PENDULUM
                )
            )
            kf.t in 0.40f..0.76f -> kf.copy(
                pose = p.copy(
                    farShoulderAngle = -102f,
                    farElbowRelAngle = 14f,
                    torsoTwistDeg = 0f,
                    kbPoseMode = KettlebellPoseMode.FRONT_RACK
                )
            )
            else -> kf.copy(
                pose = p.copy(
                    farShoulderAngle = -102f,
                    farElbowRelAngle = 14f,
                    torsoTwistDeg = 0f,
                    kbPoseMode = KettlebellPoseMode.PENDULUM
                )
            )
        }
    }

    // 15. Hang Power Snatch (Wide-grip barbell starting above knees -> overhead quarter-squat catch)
    val hangPowerSnatchBb: ExerciseAnimationSpec = powerSnatchBb.derive(
        exerciseId = "hang_pwr_snatch",
        cycleDurationMs = 2700,
        teachingFrameT = 0.46f
    ) { kf ->
        when {
            kf.t <= 0.12f || kf.t >= 0.92f -> kf.copy(
                contacts = feet,
                easing = if (kf.t in 0.08f..0.12f) SegmentEasing.EASE_IN_OUT else kf.easing,
                pose = PoseAngles(
                    anchorX = 0f, shinAngle = 86f, thighRelAngle = 48f,
                    lumbarAngle = 52f, thoracicRelAngle = 1f, neckRelAngle = 0f,
                    handTargetX = 0.110f, handTargetY = 0.660f, armBendDir = -1f, footAngle = 0f
                )
            )
            kf.t in 0.20f..0.24f -> kf.copy(easing = SegmentEasing.EASE_IN_OUT)
            else -> kf
        }
    }

    val all: List<ExerciseAnimationSpec> = listOf(
        cleanBb,
        powerCleanBb,
        hangPowerCleanBb,
        snatchBb,
        powerSnatchBb,
        hangPowerSnatchBb,
        snatchDb,
        dbSnatchHang,
        dbClean,
        kbClean,
        devilPress,
        singleLegDeadlift,
        gluteBridge,
        singleLegGluteBridge,
        backExtension
    )
}
