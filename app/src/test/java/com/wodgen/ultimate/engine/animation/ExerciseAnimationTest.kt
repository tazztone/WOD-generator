package com.wodgen.ultimate.engine.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

class ExerciseAnimationTest {

    private fun dist(a: Vec2, b: Vec2): Float = hypot(b.x - a.x, b.y - a.y)

    private fun assertApprox(label: String, expected: Float, actual: Float, tol: Float) {
        assertTrue(
            "$label: expected=$expected actual=$actual (diff=${abs(expected - actual)} > tol=$tol)",
            abs(expected - actual) <= tol
        )
    }

    @Test
    fun catalogCoversAllExercisesInAssetsJson() {
        val jsonFile = listOf(
            java.io.File("src/main/assets/exercises.json"),
            java.io.File("app/src/main/assets/exercises.json")
        ).first { it.exists() }
        val raw = jsonFile.readText()
        val idRegex = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"")
        val assetIds = idRegex.findAll(raw).map { it.groupValues[1] }.toSet()
        val catalogIds = ExerciseAnimationCatalog.allSpecs().map { it.exerciseId }.toSet()

        assertEquals("Expected 150 exercises in exercises.json", 150, assetIds.size)
        val missing = assetIds - catalogIds
        val extra = catalogIds - assetIds
        assertTrue("Missing animations for exercises.json IDs: $missing", missing.isEmpty())
        assertTrue("Extra animation IDs not in exercises.json: $extra", extra.isEmpty())
        assertEquals(assetIds.size, ExerciseAnimationCatalog.allSpecs().size)
        for (id in assetIds) {
            assertTrue("Expected $id in catalog", ExerciseAnimationCatalog.hasAnimation(id))
            assertNotNull(ExerciseAnimationCatalog.get(id))
        }
        assertFalse(ExerciseAnimationCatalog.hasAnimation("nonexistent_exercise"))
    }

    @Test
    fun boneLengthsAndLoopClosureHoldForAllSpecs() {
        val sampleCount = 120
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val sk = spec.skeleton
            val start = KinematicsEvaluator.evaluate(spec, 0f).world
            val end = KinematicsEvaluator.evaluate(spec, 0.9999f).world

            // Seamless loop closure across all 20 specs.
            assertApprox("${spec.exerciseId} loop hip x", start.hip.x, end.hip.x, 0.003f)
            assertApprox("${spec.exerciseId} loop hip y", start.hip.y, end.hip.y, 0.003f)
            assertApprox("${spec.exerciseId} loop shoulder x", start.shoulder.x, end.shoulder.x, 0.003f)
            assertApprox("${spec.exerciseId} loop shoulder y", start.shoulder.y, end.shoulder.y, 0.003f)

            for (i in 0..sampleCount) {
                val t = i / sampleCount.toFloat()
                val pose = KinematicsEvaluator.evaluate(spec, t).world
                val tol = 0.015f

                assertApprox("${spec.exerciseId} t=$t shin", sk.shin, dist(pose.ankle, pose.knee), sk.shin * tol)
                assertApprox("${spec.exerciseId} t=$t farShin", sk.shin, dist(pose.farAnkle, pose.farKnee), sk.shin * tol)
                assertApprox("${spec.exerciseId} t=$t thigh", sk.thigh, dist(pose.knee, pose.hip), sk.thigh * tol)
                assertApprox("${spec.exerciseId} t=$t farThigh", sk.thigh, dist(pose.farKnee, pose.farHip), sk.thigh * tol)
                assertApprox("${spec.exerciseId} t=$t lowerSpine", sk.lowerSpine, dist(pose.hip, pose.midSpine), sk.lowerSpine * tol)
                assertApprox("${spec.exerciseId} t=$t upperSpine", sk.upperSpine, dist(pose.midSpine, pose.shoulder), sk.upperSpine * tol)
                assertApprox("${spec.exerciseId} t=$t neck", sk.neck, dist(pose.shoulder, pose.neckTop), sk.neck * tol)
                assertApprox("${spec.exerciseId} t=$t headOffset", sk.headOffset, dist(pose.neckTop, pose.head), sk.headOffset * tol)
                assertApprox("${spec.exerciseId} t=$t upperArm", sk.upperArm, dist(pose.shoulder, pose.nearElbow), sk.upperArm * tol)
                assertApprox("${spec.exerciseId} t=$t forearm", sk.forearm, dist(pose.nearElbow, pose.nearHand), sk.forearm * tol)
                assertApprox("${spec.exerciseId} t=$t farUpperArm", sk.upperArm, dist(pose.farShoulder, pose.farElbow), sk.upperArm * tol)
                assertApprox("${spec.exerciseId} t=$t farForearm", sk.forearm, dist(pose.farElbow, pose.farHand), sk.forearm * tol)

                // Head and hip remain inside camera viewport (zero clipping).
                assertTrue("${spec.exerciseId} t=$t hip X in viewport", pose.hip.x in spec.viewport.minX..spec.viewport.maxX)
                assertTrue(
                    "${spec.exerciseId} t=$t head top (${pose.head.y + sk.headRadius}) <= ${spec.viewport.maxY}",
                    pose.head.y + sk.headRadius <= spec.viewport.maxY
                )
            }
        }
    }

    @Test
    fun phaseWindowsAreContiguousCoverUnitCycleAndMapAllThreeCues() {
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val phases = spec.phases
            assertTrue("${spec.exerciseId} phases non-empty", phases.isNotEmpty())
            assertApprox("${spec.exerciseId} starts at 0", 0f, phases.first().startT, 1e-4f)
            assertApprox("${spec.exerciseId} ends at 1", 1f, phases.last().endT, 1e-4f)
            for (i in phases.indices) {
                val p = phases[i]
                assertTrue("${spec.exerciseId} phase[$i] start < end", p.startT < p.endT)
                assertTrue("${spec.exerciseId} phase[$i] inspectT inside window", p.inspectT >= p.startT && p.inspectT < p.endT)
                if (i > 0) {
                    assertApprox("${spec.exerciseId} phase[$i] contiguous", phases[i - 1].endT, p.startT, 1e-4f)
                }
            }
            assertTrue(spec.teachingFrameT in 0f..0.9999f)
            for (cueIdx in 0..2) {
                val inspectT = KinematicsEvaluator.inspectTForCue(spec, cueIdx)
                assertNotNull("${spec.exerciseId} cue $cueIdx mapped", inspectT)
                assertTrue("${spec.exerciseId} cue $cueIdx inspectT in [0,1)", inspectT!! in 0f..0.9999f)
            }
        }
    }

    @Test
    fun airSquatAndDerivedSquatsAchieveDepthWithPinnedFeet() {
        val squatIds = listOf("air_squat", "bs_bb", "fs_bb", "ohs_bb", "goblet", "fs_db", "sumo_squat")
        for (id in squatIds) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            val bottom = KinematicsEvaluator.evaluate(spec, spec.teachingFrameT)
            assertEquals("$id teaching phase", PhaseKey.BOTTOM, bottom.phase.phaseKey)
            assertTrue("$id hip below knee at bottom", bottom.world.hip.y < bottom.world.knee.y)
            assertApprox("$id heel on floor", 0f, bottom.world.heel.y, 0.002f)
            assertApprox("$id toe on floor", 0f, bottom.world.toe.y, 0.002f)
            if (spec.prop is EquipmentProp.Barbell) {
                assertNotNull("$id resolves barbellCenter", bottom.world.barbellCenter)
            }
        }
    }

    @Test
    fun ringRowMaintainsRigidPlankConstantStrapAndBottomRimGrip() {
        val spec = ExerciseAnimationCatalog.get("ring_row")!!
        val prop = spec.prop as EquipmentProp.Rings
        val maxArmReach = spec.skeleton.upperArm + spec.skeleton.forearm
        val start = KinematicsEvaluator.evaluate(spec, 0f).world

        for (i in 0..100) {
            val t = i / 100f
            val p = KinematicsEvaluator.evaluate(spec, t).world
            val ring = p.ringCenter!!
            val anchor = p.ringAnchor!!
            val grip = p.ringGrip!!

            assertApprox("t=$t heel x", start.heel.x, p.heel.x, 0.002f)
            assertApprox("t=$t heel y", 0f, p.heel.y, 0.002f)
            assertApprox("t=$t strap len", prop.strapLength, dist(anchor, ring), prop.strapLength * 0.001f)
            assertTrue("t=$t grip reachable", dist(p.shoulder, grip) <= maxArmReach * 0.995f)
            assertApprox("t=$t hand grips bottom rim", 0f, dist(p.nearHand, grip), 0.003f)

            val legAng = atan2(p.hip.y - p.ankle.y, p.hip.x - p.ankle.x) * 180.0 / PI
            val torsoAng = atan2(p.shoulder.y - p.hip.y, p.shoulder.x - p.hip.x) * 180.0 / PI
            assertTrue("t=$t rigid plank", abs(torsoAng - legAng) <= 1.0)
        }
    }

    @Test
    fun ringPushupMaintainsToePivotAndTautRingGrip() {
        val spec = ExerciseAnimationCatalog.get("ring_pushup")!!
        val prop = spec.prop as EquipmentProp.Rings
        val maxArmReach = spec.skeleton.upperArm + spec.skeleton.forearm
        val start = KinematicsEvaluator.evaluate(spec, 0f).world

        for (i in 0..100) {
            val t = i / 100f
            val p = KinematicsEvaluator.evaluate(spec, t).world
            val ring = p.ringCenter!!
            val anchor = p.ringAnchor!!
            val grip = p.ringGrip!!

            assertTrue("t=$t TOES_PINNED active", Contact.TOES_PINNED in p.activeContacts)
            assertTrue("t=$t RINGS_GRIP active", Contact.RINGS_GRIP in p.activeContacts)
            assertApprox("t=$t toe x", start.toe.x, p.toe.x, 0.002f)
            assertApprox("t=$t toe y", 0f, p.toe.y, 0.002f)
            assertApprox("t=$t strap len", prop.strapLength, dist(anchor, ring), prop.strapLength * 0.001f)
            assertTrue("t=$t grip reachable", dist(p.shoulder, grip) <= maxArmReach * 0.995f)
            assertApprox("t=$t hand grips bottom rim", 0f, dist(p.nearHand, grip), 0.003f)
        }
    }

    @Test
    fun pushupMaintainsRigidPlankPinnedToesAndPinnedFloorHands() {
        val spec = ExerciseAnimationCatalog.get("pushup")!!
        val start = KinematicsEvaluator.evaluate(spec, 0f).world

        for (i in 0..100) {
            val t = i / 100f
            val p = KinematicsEvaluator.evaluate(spec, t).world
            assertTrue("t=$t HANDS_PINNED active", Contact.HANDS_PINNED in p.activeContacts)
            assertTrue("t=$t TOES_PINNED active", Contact.TOES_PINNED in p.activeContacts)
            assertApprox("t=$t toe pinned x", start.toe.x, p.toe.x, 0.002f)
            assertApprox("t=$t toe pinned y", 0f, p.toe.y, 0.002f)
            assertApprox("t=$t hand pinned x", start.nearHand.x, p.nearHand.x, 0.005f)
            assertApprox("t=$t hand pinned y", 0.02f, p.nearHand.y, 0.005f)

            val legAng = atan2(p.hip.y - p.ankle.y, p.hip.x - p.ankle.x) * 180.0 / PI
            val torsoAng = atan2(p.shoulder.y - p.hip.y, p.shoulder.x - p.hip.x) * 180.0 / PI
            assertTrue("t=$t rigid pushup plank", abs(torsoAng - legAng) <= 1.0)
            assertTrue("t=$t head clears floor", p.head.y - spec.skeleton.headRadius > 0f)
        }

        val bottom = KinematicsEvaluator.evaluate(spec, spec.teachingFrameT).world
        assertTrue("Bottom lowers shoulders clearly toward floor", bottom.shoulder.y < start.shoulder.y - 0.30f)
    }

    @Test
    fun deadliftTracksVerticalMidfootBarPathAndFloorContact() {
        val spec = ExerciseAnimationCatalog.get("dl_bb")!!
        val setup = KinematicsEvaluator.evaluate(spec, 0.05f).world
        val lockout = KinematicsEvaluator.evaluate(spec, 0.50f).world

        assertTrue("Setup has BAR_ON_FLOOR", Contact.BAR_ON_FLOOR in setup.activeContacts)
        assertNotNull(setup.barbellCenter)
        assertNotNull(lockout.barbellCenter)
        // Bar stays close to vertical midfoot line across the pull.
        for (i in 0..100) {
            val bar = KinematicsEvaluator.evaluate(spec, i / 100f).world.barbellCenter!!
            assertTrue("t=${i / 100f} bar stays near midfoot (x=${bar.x})", bar.x in -0.02f..0.14f)
            assertTrue("t=${i / 100f} bumper stays above floor", bar.y >= 0.21f)
        }
        assertTrue("Lockout elevates bar > 0.60m above setup", lockout.barbellCenter!!.y > setup.barbellCenter!!.y + 0.60f)
    }

    @Test
    fun pullupFamilyLocksHandsToOverheadBarAndClearsChin() {
        for (id in listOf("pullup", "strict_pullup", "c2b")) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            val bar = (spec.prop as EquipmentProp.PullupBar).anchor
            for (i in 0..100) {
                val p = KinematicsEvaluator.evaluate(spec, i / 100f).world
                assertTrue("$id BAR_GRIP active", Contact.BAR_GRIP in p.activeContacts)
                assertApprox("$id hand stays locked to bar", 0f, dist(p.nearHand, bar), 0.005f)
            }
            val peak = KinematicsEvaluator.evaluate(spec, spec.teachingFrameT).world
            val chinY = peak.head.y - spec.skeleton.headRadius
            assertTrue("$id chin ($chinY) clears bar (${bar.y})", chinY > bar.y)
        }
    }

    @Test
    fun situpAnchorsHipOverAbMatAndCurlesPastHipCrease() {
        val spec = ExerciseAnimationCatalog.get("situp")!!
        val supine = KinematicsEvaluator.evaluate(spec, 0.05f).world
        val top = KinematicsEvaluator.evaluate(spec, spec.teachingFrameT).world

        assertApprox("Hip stays anchored X", supine.hip.x, top.hip.x, 0.002f)
        assertApprox("Hip stays anchored Y", supine.hip.y, top.hip.y, 0.002f)
        assertTrue("Supine shoulders lie behind hip", supine.shoulder.x < supine.hip.x - 0.35f)
        assertTrue("Top shoulders pass ahead of hip crease", top.shoulder.x > top.hip.x + 0.10f)
    }

    @Test
    fun motionPathDataHasValidPointsPeakAndDirectionWithinViewport() {
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val data = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
            assertEquals("${spec.exerciseId} sample count", 28, data.points.size)
            assertEquals("${spec.exerciseId} 3D sample count", 28, data.points3D.size)
            assertTrue("${spec.exerciseId} valid peakIndex", data.peakIndex in data.points.indices)
            assertApprox("${spec.exerciseId} unit approachDir", 1f, hypot(data.approachDir.x, data.approachDir.y), 0.02f)
            assertApprox(
                "${spec.exerciseId} unit approachDir3D",
                1f,
                hypot(hypot(data.approachDir3D.x, data.approachDir3D.y), data.approachDir3D.z),
                0.02f
            )
            for (pt in data.points) {
                assertTrue("${spec.exerciseId} motion path X in viewport", pt.x in spec.viewport.minX..spec.viewport.maxX)
                assertTrue("${spec.exerciseId} motion path Y in viewport", pt.y in spec.viewport.minY..spec.viewport.maxY)
            }
        }
    }

    @Test
    fun mutableBufferMatchesImmutableEvaluate() {
        val buffer = MutableEvaluatedPose()
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            for (i in 0..20) {
                val t = i / 20f
                val immutable = KinematicsEvaluator.evaluate(spec, t)
                KinematicsEvaluator.evaluateInto(spec, t, buffer)
                assertEquals(immutable.phase.phaseKey, buffer.phaseKey)
                assertEquals(immutable.world.activeContacts, buffer.activeContacts)
                assertApprox("hip x", immutable.world.hip.x, buffer.hip.x, 1e-6f)
                assertApprox("hip y", immutable.world.hip.y, buffer.hip.y, 1e-6f)
                assertApprox("hand x", immutable.world.nearHand.x, buffer.nearHand.x, 1e-6f)
                assertApprox("hand y", immutable.world.nearHand.y, buffer.nearHand.y, 1e-6f)
                if (immutable.world.barbellCenter != null) {
                    assertTrue(buffer.hasBarbell)
                    assertApprox("bar x", immutable.world.barbellCenter.x, buffer.barbellCenter.x, 1e-6f)
                }
            }
        }
    }

    @Test
    fun nextPhaseInspectTSkipsDuplicateAdjacentPhaseKeys() {
        val squat = ExerciseAnimationCatalog.get("air_squat")!!
        assertEquals(squat.phases[0].inspectT, KinematicsEvaluator.nextPhaseInspectT(squat, squat.phases.lastIndex), 1e-6f)
        assertEquals(squat.phases[1].inspectT, KinematicsEvaluator.nextPhaseInspectT(squat, 0), 1e-6f)

        val ring = ExerciseAnimationCatalog.get("ring_row")!!
        val nextAfterLastSet = KinematicsEvaluator.nextPhaseInspectT(ring, ring.phases.lastIndex)
        val nextPhaseKey = ring.phases[KinematicsEvaluator.resolvePhaseIndex(ring.phases, nextAfterLastSet)].phaseKey
        assertNotEquals(PhaseKey.SET, nextPhaseKey)
        assertEquals(PhaseKey.PULL, nextPhaseKey)
    }

    @Test
    fun stageCamera3DProjectsDepthAndRemovesLegacyFarOffsetInFrontView() {
        val sumo = ExerciseAnimationCatalog.get("sumo_squat")!!
        val air = ExerciseAnimationCatalog.get("air_squat")!!
        assertTrue("Sumo stance wider than air squat", sumo.lateral.stanceHalfWidth > air.lateral.stanceHalfWidth + 0.10f)

        val poseBuf = MutableEvaluatedPose()
        val pose3D = MutablePose3D()
        KinematicsEvaluator.evaluateInto(sumo, sumo.teachingFrameT, poseBuf)
        pose3D.liftFrom(poseBuf, sumo.lateral)

        // Bilateral symmetry: left/right ankles have equal X/Y and opposite Z.
        assertApprox("Ankle X symmetric", pose3D.rightAnkle.x, pose3D.leftAnkle.x, 1e-5f)
        assertApprox("Ankle Y symmetric", pose3D.rightAnkle.y, pose3D.leftAnkle.y, 1e-5f)
        assertApprox("Ankle Z opposite", pose3D.rightAnkle.z, -pose3D.leftAnkle.z, 1e-5f)

        val cam = StageCamera3D()
        val pRight = ProjectedPoint3D()
        val pLeft = ProjectedPoint3D()

        // Side view (yaw = 0): right side (+Z) is nearer to camera than left side (-Z).
        cam.configure(sumo.viewport, 600f, 400f, yawDeg = 0f)
        cam.projectInto(pose3D.rightAnkle.x, pose3D.rightAnkle.y, pose3D.rightAnkle.z, pRight)
        cam.projectInto(pose3D.leftAnkle.x, pose3D.leftAnkle.y, pose3D.leftAnkle.z, pLeft)
        assertTrue("Side view right ankle nearer than left", pRight.depth > pLeft.depth)

        // Front view (yaw = 90): right ankle appears on screen left, left ankle on screen right, equal depth.
        cam.configure(sumo.viewport, 600f, 400f, yawDeg = 90f)
        cam.projectInto(pose3D.rightAnkle.x, pose3D.rightAnkle.y, pose3D.rightAnkle.z, pRight)
        cam.projectInto(pose3D.leftAnkle.x, pose3D.leftAnkle.y, pose3D.leftAnkle.z, pLeft)
        assertTrue("Front view separates feet horizontally", pLeft.x > pRight.x + 40f)
        assertApprox("Front view equal depth for symmetric feet", pRight.depth, pLeft.depth, 1e-3f)

        // Shortest-angle wrap across +/-180 boundary.
        assertApprox("Shortest wrap", 20f, StageCamera3D.shortestAngleDelta(170f, -170f), 1e-4f)
        assertApprox("Shortest wrap negative", -20f, StageCamera3D.shortestAngleDelta(-170f, 170f), 1e-4f)
    }

    @Test
    fun boxJumpLandsOnPlyoBoxTopAndThrusterHitsDepthAndLockout() {
        val boxSpec = ExerciseAnimationCatalog.get("box_jump")!!
        val box = boxSpec.prop as EquipmentProp.PlyoBox
        val land = KinematicsEvaluator.evaluate(boxSpec, boxSpec.teachingFrameT).world
        assertApprox("Box jump heel lands on top of box", box.height, land.heel.y, 0.02f)

        val thruster = ExerciseAnimationCatalog.get("thruster_bb")!!
        val bottom = KinematicsEvaluator.evaluate(thruster, thruster.teachingFrameT).world
        val lockout = KinematicsEvaluator.evaluate(thruster, 0.74f).world
        assertTrue("Thruster hits squat depth", bottom.hip.y < bottom.knee.y)
        assertTrue("Thruster presses bar above head", lockout.barbellCenter!!.y > lockout.head.y + 0.15f)
    }

    @Test
    fun boxJumpFeetClearSolidPlyoBoxAcrossFullCycle() {
        val spec = ExerciseAnimationCatalog.get("box_jump")!!
        val box = spec.prop as EquipmentProp.PlyoBox
        val x0 = box.x - box.width * 0.5f
        val x1 = box.x + box.width * 0.5f
        for (i in 0..120) {
            val t = i / 120f
            val p = KinematicsEvaluator.evaluate(spec, t).world
            val heelInside = p.heel.x in (x0 + 0.01f)..(x1 - 0.01f) && p.heel.y < box.height - 0.01f
            val toeInside = p.toe.x in (x0 + 0.01f)..(x1 - 0.01f) && p.toe.y < box.height - 0.01f
            assertFalse("t=$t heel clips PlyoBox (${p.heel})", heelInside)
            assertFalse("t=$t toe clips PlyoBox (${p.toe})", toeInside)
        }
    }

    @Test
    fun rackBarbellHandsStayLockedToBarAcrossFullCycle() {
        for (id in listOf("bs_bb", "fs_bb", "good_morning_bb")) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            for (i in 0..60) {
                val t = i / 60f
                val p = KinematicsEvaluator.evaluate(spec, t).world
                val bar = p.barbellCenter!!
                assertApprox("$id t=$t hand stays on rack bar", 0f, dist(p.nearHand, bar), 0.01f)
            }
        }
    }

    @Test
    fun flexionModulatedLateralZPreventsLockoutBowlegsAndChickenWings() {
        val sumo = ExerciseAnimationCatalog.get("sumo_squat")!!
        val poseBuf = MutableEvaluatedPose()
        val pose3D = MutablePose3D()

        KinematicsEvaluator.evaluateInto(sumo, 0.02f, poseBuf)
        pose3D.liftFrom(poseBuf, sumo.lateral)
        val standingKneeZ = pose3D.rightKnee.z

        KinematicsEvaluator.evaluateInto(sumo, sumo.teachingFrameT, poseBuf)
        pose3D.liftFrom(poseBuf, sumo.lateral)
        val bottomKneeZ = pose3D.rightKnee.z
        assertTrue("Sumo knees track wider at bottom ($bottomKneeZ) than standing lockout ($standingKneeZ)", bottomKneeZ > standingKneeZ + 0.08f)

        val upright = ExerciseAnimationCatalog.get("upright_row")!!
        KinematicsEvaluator.evaluateInto(upright, 0.02f, poseBuf)
        pose3D.liftFrom(poseBuf, upright.lateral)
        val hangElbowZ = pose3D.rightElbow.z

        KinematicsEvaluator.evaluateInto(upright, upright.teachingFrameT, poseBuf)
        pose3D.liftFrom(poseBuf, upright.lateral)
        val pullElbowZ = pose3D.rightElbow.z
        assertTrue("Upright row elbows stay inline at hang ($hangElbowZ) and flare at pull ($pullElbowZ)", pullElbowZ > hangElbowZ + 0.14f)
    }

    @Test
    fun plyoBoxBackFaceCullingShowsValidFaceCountAcross360Orbit() {
        val spec = ExerciseAnimationCatalog.get("box_jump")!!
        val box = spec.prop as EquipmentProp.PlyoBox
        val cam = StageCamera3D()
        val x0 = box.x - box.width * 0.5f
        val x1 = box.x + box.width * 0.5f
        val h = box.height
        val z0 = -box.depth * 0.5f
        val z1 = box.depth * 0.5f
        val cy = h * 0.5f

        for (yawDeg in -180..180 step 15) {
            cam.configure(spec.viewport, 600f, 400f, yawDeg.toFloat(), StageCamera3D.DEFAULT_PITCH_DEG)
            var visible = 0
            if (cam.isFaceVisible(box.x, cy, z0, 0f, 0f, -1f)) visible++
            if (cam.isFaceVisible(box.x, cy, z1, 0f, 0f, 1f)) visible++
            if (cam.isFaceVisible(x0, cy, 0f, -1f, 0f, 0f)) visible++
            if (cam.isFaceVisible(x1, cy, 0f, 1f, 0f, 0f)) visible++
            if (cam.isFaceVisible(box.x, h, 0f, 0f, 1f, 0f)) visible++
            assertTrue("yaw=$yawDeg visible box faces=$visible must be 1..3", visible in 1..3)
        }
    }

    @Test
    fun kettlebellSwingDirectionTransitionsSmoothlyWithoutPop() {
        val spec = ExerciseAnimationCatalog.get("kb_swing")!!
        val poseBuf = MutableEvaluatedPose()
        val dir = MutableVec2()
        var prevAngleDeg: Double? = null
        for (i in 0..120) {
            val t = i / 120f
            KinematicsEvaluator.evaluateInto(spec, t, poseBuf)
            KinematicsEvaluator.computeKettlebellDirInto(
                poseBuf.shoulder.x, poseBuf.shoulder.y,
                poseBuf.nearHand.x, poseBuf.nearHand.y,
                dir
            )
            val angDeg = atan2(dir.y.toDouble(), dir.x.toDouble()) * 180.0 / PI
            val prev = prevAngleDeg
            if (prev != null) {
                val delta = abs(((angDeg - prev + 540.0) % 360.0) - 180.0)
                assertTrue("t=$t kettlebell direction jumped $delta deg", delta < 12.0)
            }
            prevAngleDeg = angDeg
        }
    }

    @Test
    fun allSpecsPassBiomechanicalCollisionFloorAndContinuityAudit() {
        val allFailures = mutableListOf<String>()
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val summary = AnimationAudit.auditSpec(spec, sampleCount = 120)
            if (!summary.isClean) {
                val topIssues = summary.findings
                    .groupBy { it.part }
                    .map { (part, list) ->
                        val worst = list.maxBy { it.penetrationMeters }
                        "  - ${spec.exerciseId} [$part] worst=${worst.penetrationMeters}m @ t=${worst.t}: ${worst.detail} (${list.size} frames)"
                    }
                allFailures += topIssues
            }
        }
        assertTrue(
            "Biomechanical audit failures across catalog:\n${allFailures.joinToString("\n")}",
            allFailures.isEmpty()
        )
    }

    @Test
    fun verticalBarbellAndHighPullLiftsMaintainTightBarPath() {
        val limits = mapOf(
            "dl_bb" to 0.035f,
            "strict_press_bb" to 0.115f,
            "push_press_bb" to 0.115f,
            "thruster_bb" to 0.125f,
            "upright_row" to 0.035f,
            "pendlay_row" to 0.11f,
            "clean_bb" to 0.120f,
            "pwr_clean" to 0.085f,
            "hang_pwr_clean" to 0.085f,
            "snatch_bb" to 0.135f,
            "pwr_snatch" to 0.135f,
            "hang_pwr_snatch" to 0.135f,
            "push_jerk_bb" to 0.125f,
            "split_jerk_bb" to 0.125f,
            "cluster" to 0.125f,
            "ohs_bb" to 0.025f
        )
        for ((id, maxSwing) in limits) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            val summary = AnimationAudit.auditSpec(spec, sampleCount = 120)
            assertTrue(
                "$id bar swing ${summary.barSwingMeters}m exceeded tight limit ${maxSwing}m (minX=${summary.barMinX}, maxX=${summary.barMaxX})",
                summary.barSwingMeters <= maxSwing
            )
        }

        val sdlhp = ExerciseAnimationCatalog.get("sdlhp_kb")!!
        var minHandX = Float.POSITIVE_INFINITY
        var maxHandX = Float.NEGATIVE_INFINITY
        for (i in 0..120) {
            val hx = KinematicsEvaluator.evaluate(sdlhp, i / 120f).world.nearHand.x
            if (hx < minHandX) minHandX = hx
            if (hx > maxHandX) maxHandX = hx
        }
        assertTrue(
            "sdlhp_kb hand swing ${maxHandX - minHandX}m must stay tight (<= 0.05m)",
            (maxHandX - minHandX) <= 0.05f
        )
    }

    @Test
    fun frontRackBarbellLiftsMakeAnteriorDeltoidContact() {
        val frontRackIds = listOf(
            "clean_bb", "pwr_clean", "hang_pwr_clean", "cluster",
            "fs_bb", "thruster_bb", "strict_press_bb", "push_press_bb",
            "push_jerk_bb", "split_jerk_bb"
        )
        val buf = MutableEvaluatedPose()
        for (id in frontRackIds) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            var bestRackErr = Float.POSITIVE_INFINITY
            var bestFwd = 0f
            var bestUp = 0f
            for (i in 0..120) {
                val t = i / 120f
                KinematicsEvaluator.evaluateInto(spec, t, buf)
                assertTrue("$id must have barbell", buf.hasBarbell)
                val sx = buf.shoulder.x - buf.midSpine.x
                val sy = buf.shoulder.y - buf.midSpine.y
                val sLen = hypot(sx, sy).coerceAtLeast(1e-4f)
                val upX = sx / sLen
                val upY = sy / sLen
                val fwdX = upY
                val fwdY = -upX
                val dx = buf.barbellCenter.x - buf.shoulder.x
                val dy = buf.barbellCenter.y - buf.shoulder.y
                val fwd = dx * fwdX + dy * fwdY
                val up = dx * upX + dy * upY
                val err = hypot(fwd - KinematicsEvaluator.FRONT_RACK_FWD, up - KinematicsEvaluator.FRONT_RACK_UP)
                if (err < bestRackErr) {
                    bestRackErr = err
                    bestFwd = fwd
                    bestUp = up
                }
            }
            assertTrue(
                "$id never seated barbell on anterior deltoid shelf (closest fwd=${bestFwd}m, up=${bestUp}m, err=${bestRackErr}m)",
                bestFwd in 0.095f..0.135f && bestUp in 0.035f..0.080f && bestRackErr <= 0.025f
            )
        }
    }

    @Test
    fun redesignedGymEquipmentAndMovementPlanesAreBiomechanicallyAccurate() {
        val buf = MutableEvaluatedPose()
        val p3 = MutablePose3D()

        // 1. DB Lateral Raise & DB Rear Delt Fly abduct laterally in 3D frontal plane.
        for (id in listOf("db_lateral_raise", "db_rear_delt_fly")) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            KinematicsEvaluator.evaluateInto(spec, spec.teachingFrameT, buf)
            p3.liftFrom(buf, spec.lateral, spec.skeleton)
            assertTrue("$id right hand abducts wide (+Z=${p3.rightHand.z})", p3.rightHand.z > 0.55f)
            assertTrue("$id left hand abducts wide (-Z=${p3.leftHand.z})", p3.leftHand.z < -0.55f)
        }

        // 2. Arnold Press rotates dumbbells across 3 distinct orientations (supinated -> neutral -> pronated).
        val arnold = ExerciseAnimationCatalog.get("arnold_press")!!
        KinematicsEvaluator.evaluateInto(arnold, 0.06f, buf)
        val startYaw = buf.dbAxisYawDeg
        KinematicsEvaluator.evaluateInto(arnold, 0.28f, buf)
        val midYaw = buf.dbAxisYawDeg
        p3.liftFrom(buf, arnold.lateral, arnold.skeleton)
        val openHandZ = p3.rightHand.z
        KinematicsEvaluator.evaluateInto(arnold, 0.50f, buf)
        val topYaw = buf.dbAxisYawDeg
        assertTrue("Arnold press start yaw near 90° ($startYaw)", startYaw >= 80f)
        assertTrue("Arnold press mid yaw rotates through neutral ($midYaw)", midYaw <= 35f)
        assertTrue("Arnold press lockout yaw rotates back near 88° ($topYaw)", topYaw >= 80f)
        assertTrue("Arnold press opens elbows/hands laterally mid-press (z=$openHandZ)", openHandZ > 0.30f)

        // 3. Incline DB Press includes an inclined bench backrest.
        val incline = ExerciseAnimationCatalog.get("incline_db_press")!!
        val inclineBench = (incline.prop as EquipmentProp.Dumbbell).bench!!
        assertTrue("Incline bench backrest tilted > 35° (${inclineBench.inclineDeg})", inclineBench.inclineDeg > 35f)

        // 4. B-Stance RDL places rear foot in a staggered kickstand behind lead ankle.
        val bStance = ExerciseAnimationCatalog.get("b_stance_rdl")!!
        KinematicsEvaluator.evaluateInto(bStance, bStance.teachingFrameT, buf)
        assertTrue(
            "B-Stance RDL rear ankle (${buf.farAnkle.x}) staggered behind lead ankle (${buf.ankle.x})",
            buf.farAnkle.x < buf.ankle.x - 0.22f
        )

        // 5. Curtsy Lunge crosses trailing foot diagonally past midline behind front leg.
        val curtsy = ExerciseAnimationCatalog.get("curtsy_lunge")!!
        KinematicsEvaluator.evaluateInto(curtsy, curtsy.teachingFrameT, buf)
        p3.liftFrom(buf, curtsy.lateral, curtsy.skeleton)
        assertTrue(
            "Curtsy lunge rear ankle crosses midline into +Z (z=${p3.leftAnkle.z})",
            p3.leftAnkle.z > 0.15f
        )

        // 6. Kettlebell Clean / Press / Goblet use sculpted 3D KettlebellPoseMode states.
        val kbClean = ExerciseAnimationCatalog.get("kb_clean")!!
        KinematicsEvaluator.evaluateInto(kbClean, kbClean.teachingFrameT, buf)
        assertEquals("kb_clean uses FRONT_RACK at catch", KettlebellPoseMode.FRONT_RACK, buf.kbPoseModeA)

        val kbPress = ExerciseAnimationCatalog.get("kb_press")!!
        KinematicsEvaluator.evaluateInto(kbPress, 0.06f, buf)
        assertEquals("kb_press starts in FRONT_RACK", KettlebellPoseMode.FRONT_RACK, buf.kbPoseModeA)
        KinematicsEvaluator.evaluateInto(kbPress, kbPress.teachingFrameT, buf)
        assertEquals("kb_press locks out in OVERHEAD", KettlebellPoseMode.OVERHEAD, buf.kbPoseModeA)

        val kbGoblet = ExerciseAnimationCatalog.get("kb_goblet")!!
        KinematicsEvaluator.evaluateInto(kbGoblet, kbGoblet.teachingFrameT, buf)
        assertEquals("kb_goblet uses GOBLET mode", KettlebellPoseMode.GOBLET, buf.kbPoseModeA)

        // 7. DB Hammer Curl and Overhead DB Tricep Ext enable forearm-aligned hex dumbbell orientation.
        for (id in listOf("db_hammer_curl", "db_tricep_ext")) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            KinematicsEvaluator.evaluateInto(spec, spec.teachingFrameT, buf)
            assertTrue("$id aligns dumbbell to forearm (${buf.dbForearmAlign})", buf.dbForearmAlign >= 0.5f)
        }
    }

    @Test
    fun toesToBarReachesBarAndChestToBarClearsHigh() {
        val ttb = ExerciseAnimationCatalog.get("ttb")!!
        val ttbBar = (ttb.prop as EquipmentProp.PullupBar).anchor
        var minToeDist = Float.POSITIVE_INFINITY
        for (i in 0..120) {
            val p = KinematicsEvaluator.evaluate(ttb, i / 120f).world
            val d = dist(p.toe, ttbBar)
            if (d < minToeDist) minToeDist = d
        }
        assertTrue("ttb toe should reach within 0.12m of bar (was $minToeDist)", minToeDist <= 0.12f)

        val c2b = ExerciseAnimationCatalog.get("c2b")!!
        val c2bBar = (c2b.prop as EquipmentProp.PullupBar).anchor
        val peak = KinematicsEvaluator.evaluate(c2b, c2b.teachingFrameT).world
        assertTrue(
            "c2b shoulder (${peak.shoulder.y}) should rise close to/above bar (${c2bBar.y - 0.14f})",
            peak.shoulder.y >= c2bBar.y - 0.14f
        )
    }

    @Test
    fun allSpecsFitViewportIncludingEquipmentExtents() {
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val vp = spec.viewport
            val prop = spec.prop
            for (i in 0..60) {
                val p = KinematicsEvaluator.evaluate(spec, i / 60f).world
                if (prop is EquipmentProp.Barbell && p.barbellCenter != null) {
                    val b = p.barbellCenter
                    assertTrue(
                        "${spec.exerciseId} bar top (${b.y + prop.plateRadius}) <= maxY (${vp.maxY})",
                        b.y + prop.plateRadius <= vp.maxY + 0.02f
                    )
                    assertTrue(
                        "${spec.exerciseId} bar center X (${b.x}) in viewport",
                        b.x in vp.minX..vp.maxX
                    )
                }
            }
        }
    }

    @Test
    fun newEngineCapabilitiesSupportAsymmetricLegsInvertedSupportFreeRootAnd3DOrientation() {
        val sk = Skeleton()

        // 1. Asymmetric split stance (near leg FK + far leg 2-bone IK pinned behind).
        val splitSpec = ExerciseAnimationSpec(
            exerciseId = "test_split_lunge",
            cycleDurationMs = 2000,
            skeleton = sk,
            anchorMode = AnchorMode.FEET_PINNED_FK,
            prop = EquipmentProp.None,
            viewport = WorldRect(-1.1f, -0.1f, 1.1f, 2.0f),
            keyframes = listOf(
                Keyframe(
                    t = 0f,
                    pose = PoseAngles(
                        anchorX = 0.30f, shinAngle = 86f, thighRelAngle = 92f,
                        farAnchorX = -0.35f, farAnchorY = 0f, farLegBendDir = 1f,
                        lumbarAngle = 90f, shoulderAngle = -88f,
                        handTargetX = 0.25f, handTargetY = 1.05f, armBendDir = -1f
                    )
                ),
                Keyframe(
                    t = 1f,
                    pose = PoseAngles(
                        anchorX = 0.30f, shinAngle = 86f, thighRelAngle = 92f,
                        farAnchorX = -0.35f, farAnchorY = 0f, farLegBendDir = 1f,
                        lumbarAngle = 90f, shoulderAngle = -88f,
                        handTargetX = 0.25f, handTargetY = 1.05f, armBendDir = -1f
                    )
                )
            ),
            phases = listOf(PhaseWindow(0f, 1f, PhaseKey.BOTTOM, 0.5f, 0)),
            teachingFrameT = 0.5f
        )
        val splitPose = KinematicsEvaluator.evaluate(splitSpec, 0.5f).world
        assertApprox("Split far thigh exact", sk.thigh, dist(splitPose.farHip, splitPose.farKnee), sk.thigh * 0.02f)
        assertApprox("Split far shin exact", sk.shin, dist(splitPose.farKnee, splitPose.farAnkle), sk.shin * 0.02f)
        assertTrue("Far ankle separated behind near ankle", splitPose.farAnkle.x < splitPose.ankle.x - 0.50f)
        assertApprox("World hand IK X exact", 0.25f, splitPose.nearHand.x, 0.005f)
        assertApprox("World hand IK Y exact", 1.05f, splitPose.nearHand.y, 0.005f)

        // 2. HANDS_PINNED_INVERTED (HSPU).
        val hspuSpec = ExerciseAnimationSpec(
            exerciseId = "test_hspu",
            cycleDurationMs = 2000,
            skeleton = sk,
            anchorMode = AnchorMode.HANDS_PINNED_INVERTED,
            prop = EquipmentProp.Wall(x = -0.25f),
            viewport = WorldRect(-0.8f, -0.1f, 0.8f, 2.5f),
            keyframes = listOf(
                Keyframe(0f, PoseAngles(anchorX = 0.0f, anchorY = 0.56f, handAnchorX = 0.02f, shinAngle = 90f, lumbarAngle = 90f)),
                Keyframe(0.5f, PoseAngles(anchorX = 0.0f, anchorY = 0.34f, handAnchorX = 0.02f, shinAngle = 90f, lumbarAngle = 90f)),
                Keyframe(1f, PoseAngles(anchorX = 0.0f, anchorY = 0.56f, handAnchorX = 0.02f, shinAngle = 90f, lumbarAngle = 90f))
            ),
            phases = listOf(PhaseWindow(0f, 1f, PhaseKey.BOTTOM, 0.5f, 0)),
            teachingFrameT = 0.5f
        )
        val hspuTop = KinematicsEvaluator.evaluate(hspuSpec, 0f).world
        val hspuBottom = KinematicsEvaluator.evaluate(hspuSpec, 0.5f).world
        assertApprox("HSPU hand pinned to floor", 0.02f, hspuBottom.nearHand.y, 0.005f)
        assertTrue("HSPU feet inverted high above shoulder", hspuTop.ankle.y > hspuTop.shoulder.y + 1.20f)
        assertTrue("HSPU head stays above floor", hspuBottom.head.y - sk.headRadius > 0.01f)

        // 3. OVERHEAD_SUPPORT_IK (Bar Muscle-Up / Ring Dip).
        val supportSpec = ExerciseAnimationSpec(
            exerciseId = "test_support",
            cycleDurationMs = 2000,
            skeleton = sk,
            anchorMode = AnchorMode.OVERHEAD_SUPPORT_IK,
            prop = EquipmentProp.PullupBar(anchor = Vec2(0f, 1.85f)),
            viewport = WorldRect(-0.8f, -0.1f, 0.8f, 2.8f),
            keyframes = listOf(
                Keyframe(0f, PoseAngles(anchorX = -0.05f, anchorY = 1.45f, shinAngle = 90f, lumbarAngle = 90f, armBendDir = 1f)),
                Keyframe(0.5f, PoseAngles(anchorX = -0.02f, anchorY = 2.38f, shinAngle = 90f, lumbarAngle = 90f, armBendDir = -1f)),
                Keyframe(1f, PoseAngles(anchorX = -0.05f, anchorY = 1.45f, shinAngle = 90f, lumbarAngle = 90f, armBendDir = 1f))
            ),
            phases = listOf(PhaseWindow(0f, 1f, PhaseKey.LOCKOUT, 0.5f, 0)),
            teachingFrameT = 0.5f
        )
        val supportTop = KinematicsEvaluator.evaluate(supportSpec, 0.5f).world
        assertApprox("Support hands stay locked to bar", 0f, dist(supportTop.nearHand, Vec2(0f, 1.85f)), 0.008f)
        assertTrue("Support lockout pushes shoulder above bar", supportTop.shoulder.y > 2.30f)

        // 4. FREE_ROOT_HIP + 3D bodyRollDeg / torsoTwistDeg / lateralAbduction / lateralOffsetZ.
        val freeSpec = ExerciseAnimationSpec(
            exerciseId = "test_free_3d",
            cycleDurationMs = 2000,
            skeleton = sk,
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            prop = EquipmentProp.MedBall(),
            viewport = WorldRect(-1.2f, -0.1f, 1.2f, 2.0f),
            keyframes = listOf(
                Keyframe(
                    t = 0f,
                    pose = PoseAngles(
                        anchorX = 0f, anchorY = 0.45f,
                        thighRelAngle = -140f, shinAngle = -145f,
                        farThighRelAngle = -125f, farShinAngle = -135f,
                        lumbarAngle = 25f, shoulderAngle = -75f,
                        bodyRollDeg = 90f, torsoTwistDeg = 20f,
                        lateralAbduction = 0.8f, lateralOffsetZ = 0.15f,
                        propTargetX = 0.40f, propTargetY = 1.50f, ropePhaseDeg = 180f
                    )
                ),
                Keyframe(
                    t = 1f,
                    pose = PoseAngles(
                        anchorX = 0f, anchorY = 0.45f,
                        thighRelAngle = -140f, shinAngle = -145f,
                        farThighRelAngle = -125f, farShinAngle = -135f,
                        lumbarAngle = 25f, shoulderAngle = -75f,
                        bodyRollDeg = 90f, torsoTwistDeg = 20f,
                        lateralAbduction = 0.8f, lateralOffsetZ = 0.15f,
                        propTargetX = 0.40f, propTargetY = 1.50f, ropePhaseDeg = 180f
                    )
                )
            ),
            phases = listOf(PhaseWindow(0f, 1f, PhaseKey.SET, 0.5f, 0)),
            teachingFrameT = 0.5f
        )
        val freeBuf = MutableEvaluatedPose()
        val free3D = MutablePose3D()
        KinematicsEvaluator.evaluateInto(freeSpec, 0.5f, freeBuf)
        free3D.liftFrom(freeBuf, freeSpec.lateral)
        assertTrue("Free root preserves propTarget", free3D.hasPropTarget)
        assertApprox("Free root propTarget Y", 1.50f, free3D.propTarget.y, 0.005f)
        assertApprox("Free root ropePhaseDeg", 180f, free3D.ropePhaseDeg, 0.1f)
        // 90 deg right-handed X-roll maps +Z -> -Y, stacking right/left hips vertically and rotating torso orthonormal frame.
        assertTrue("90 deg roll stacks right hip and left hip vertically", abs(free3D.rightHip.y - free3D.leftHip.y) > 0.15f)
        assertTrue("90 deg roll aligns hipRight vertically (|y| > 0.90)", abs(free3D.hipRight.y) > 0.90f)
    }

    @Test
    fun new3DChannelsAndExpandedArchetypesBehaveBiomaechanically() {
        val buf = MutableEvaluatedPose()
        val p3 = MutablePose3D()

        // Side Bend uses lateralBendDeg to shift shoulder laterally in +Z.
        val sideBend = ExerciseAnimationCatalog.get("side_bend_db")!!
        KinematicsEvaluator.evaluateInto(sideBend, sideBend.teachingFrameT, buf)
        p3.liftFrom(buf, sideBend.lateral)
        assertTrue("Side bend bends shoulder laterally in +Z (${p3.shoulderCenter.z})", p3.shoulderCenter.z > 0.12f)

        // Windshield Wipers sweep both ankles widely across +/-Z via legSweepZDeg.
        val wipers = ExerciseAnimationCatalog.get("windshield_wiper")!!
        KinematicsEvaluator.evaluateInto(wipers, 0.25f, buf)
        p3.liftFrom(buf, wipers.lateral)
        val rightZ = p3.rightAnkle.z
        KinematicsEvaluator.evaluateInto(wipers, 0.75f, buf)
        p3.liftFrom(buf, wipers.lateral)
        val leftZ = p3.rightAnkle.z
        assertTrue("Windshield wipers sweep ankles > 0.80m across Z ($leftZ..$rightZ)", rightZ - leftZ > 0.80f)

        // Plank Shoulder Taps cross right hand toward -Z midline via nearHandZOffset.
        val taps = ExerciseAnimationCatalog.get("plank_shoulder_tap")!!
        KinematicsEvaluator.evaluateInto(taps, 0.26f, buf)
        p3.liftFrom(buf, taps.lateral)
        assertTrue("Plank shoulder tap crosses right hand across midline (z=${p3.rightHand.z})", p3.rightHand.z < 0f)

        // Wall Ball launches MedBall up to target wall line and has composite Wall prop.
        val wallBall = ExerciseAnimationCatalog.get("wall_ball")!!
        val mbProp = wallBall.prop as EquipmentProp.MedBall
        assertNotNull("Wall Ball includes composite Wall prop", mbProp.wall)
        val peakBall = KinematicsEvaluator.evaluate(wallBall, 0.70f).world.propTarget!!
        assertTrue("Wall Ball reaches target height (${peakBall.y})", peakBall.y >= 2.40f)

        // Bench Press includes composite Bench prop and presses barbell cleanly overhead from chest.
        val bench = ExerciseAnimationCatalog.get("bench_press")!!
        val bbProp = bench.prop as EquipmentProp.Barbell
        assertNotNull("Bench Press includes composite Bench prop", bbProp.bench)
        val benchTop = KinematicsEvaluator.evaluate(bench, 0.05f).world.barbellCenter!!
        val benchBot = KinematicsEvaluator.evaluate(bench, bench.teachingFrameT).world.barbellCenter!!
        assertTrue("Bench Press travels > 0.35m vertically", benchTop.y - benchBot.y > 0.35f)

        // Bar Muscle-Up rises from dead hang below bar to locked-out support above bar.
        val bmu = ExerciseAnimationCatalog.get("bmu")!!
        val bmuBar = (bmu.prop as EquipmentProp.PullupBar).anchor
        val bmuHang = KinematicsEvaluator.evaluate(bmu, 0.05f).world
        val bmuTop = KinematicsEvaluator.evaluate(bmu, bmu.teachingFrameT).world
        assertTrue("BMU starts below bar", bmuHang.shoulder.y < bmuBar.y - 0.35f)
        assertTrue("BMU locks out above bar", bmuTop.shoulder.y > bmuBar.y + 0.40f)

        // Double Unders spin rope 720 degrees per cycle.
        val du = ExerciseAnimationCatalog.get("du")!!
        val duMid = KinematicsEvaluator.evaluate(du, 0.50f).world
        assertApprox("DU mid-cycle completes first 360 deg revolution", 360f, duMid.ropePhaseDeg, 5f)
    }

    @Test
    fun stageSceneRenderer3DRendersAllSpecsAcrossAnglesWithoutOverflow() {
        var drawCalls = 0
        val countingCanvas = object : StageCanvas {
            override val width: Float = 400f
            override val height: Float = 300f
            override fun dpToPx(dp: Float): Float = dp * 2.5f
            override fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, argb: Int, strokePx: Float, roundCap: Boolean, dashed: Boolean) {
                assertTrue("drawLine finite coords", x1.isFinite() && y1.isFinite() && x2.isFinite() && y2.isFinite())
                drawCalls++
            }
            override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {
                assertTrue("fillCircle finite", cx.isFinite() && cy.isFinite() && radius.isFinite())
                drawCalls++
            }
            override fun strokeCircle(cx: Float, cy: Float, radius: Float, argb: Int, strokePx: Float) {
                assertTrue("strokeCircle finite", cx.isFinite() && cy.isFinite() && radius.isFinite())
                drawCalls++
            }
            override fun fillPolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int) {
                assertTrue("fillPolygon count >= 3", count >= 3)
                drawCalls++
            }
            override fun strokePolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int, strokePx: Float, roundJoin: Boolean) {
                assertTrue("strokePolygon count >= 3", count >= 3)
                drawCalls++
            }
        }

        val poseBuf = MutableEvaluatedPose()
        val pool = RenderPool3D()
        val yaws = floatArrayOf(
            StageCamera3D.PRESET_SIDE_YAW,
            StageCamera3D.PRESET_THREE_QUARTER_YAW,
            StageCamera3D.PRESET_FRONT_YAW
        )

        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val motionPath = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
            for (yaw in yaws) {
                for (t in floatArrayOf(0f, spec.teachingFrameT)) {
                    drawCalls = 0
                    StageSceneRenderer3D.renderFrame(
                        canvas = countingCanvas,
                        spec = spec,
                        t = t,
                        yawDeg = yaw,
                        pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                        poseBuffer = poseBuf,
                        pool = pool,
                        motionPath = motionPath
                    )
                    assertFalse("${spec.exerciseId} @yaw=$yaw t=$t overflowed MAX_PRIMITIVES ($MAX_PRIMITIVES)", pool.overflowed)
                    assertTrue("${spec.exerciseId} @yaw=$yaw t=$t rendered primitives", pool.count > 0 && drawCalls > 0)
                }
            }
        }
    }

    @Test
    fun stageSceneRenderer3DRendersFull360OrbitCleanlyAcrossAnchorModes() {
        var drawCalls = 0
        val validatingCanvas = object : StageCanvas {
            override val width: Float = 400f
            override val height: Float = 300f
            override fun dpToPx(dp: Float): Float = dp * 2.5f
            override fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, argb: Int, strokePx: Float, roundCap: Boolean, dashed: Boolean) {
                assertTrue(x1.isFinite() && y1.isFinite() && x2.isFinite() && y2.isFinite() && strokePx.isFinite())
                drawCalls++
            }
            override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {
                assertTrue(cx.isFinite() && cy.isFinite() && radius.isFinite() && radius >= 0f)
                drawCalls++
            }
            override fun strokeCircle(cx: Float, cy: Float, radius: Float, argb: Int, strokePx: Float) {
                assertTrue(cx.isFinite() && cy.isFinite() && radius.isFinite() && strokePx.isFinite())
                drawCalls++
            }
            override fun fillPolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int) {
                assertTrue(count >= 3)
                for (i in 0 until count) assertTrue(xs[i].isFinite() && ys[i].isFinite())
                drawCalls++
            }
            override fun strokePolygon(xs: FloatArray, ys: FloatArray, count: Int, argb: Int, strokePx: Float, roundJoin: Boolean) {
                assertTrue(count >= 3 && strokePx.isFinite())
                for (i in 0 until count) assertTrue(xs[i].isFinite() && ys[i].isFinite())
                drawCalls++
            }
        }

        val poseBuf = MutableEvaluatedPose()
        val pool = RenderPool3D()
        val representativeIds = listOf(
            "air_squat", "plank", "pushup", "pullup", "ring_row",
            "hspu", "side_plank", "bulgarian_split_squat", "pwr_clean", "kb_swing", "row",
            "clean_bb", "snatch_bb", "db_lateral_raise", "arnold_press", "incline_db_press",
            "kb_press", "kb_goblet", "bike", "ski", "curtsy_lunge"
        )
        for (id in representativeIds) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            val motionPath = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
            for (yawDeg in 0 until 360 step 15) {
                drawCalls = 0
                StageSceneRenderer3D.renderFrame(
                    canvas = validatingCanvas,
                    spec = spec,
                    t = spec.teachingFrameT,
                    yawDeg = yawDeg.toFloat(),
                    pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                    poseBuffer = poseBuf,
                    pool = pool,
                    motionPath = motionPath
                )
                assertFalse("$id @yaw=$yawDeg overflowed MAX_PRIMITIVES", pool.overflowed)
                assertTrue("$id @yaw=$yawDeg rendered primitives", pool.count > 0 && drawCalls > 0)
            }
        }
    }

    @Test
    fun animationQualityScorerEvaluatesAllSpecsAcrossAllFifteenPacks() {
        assertEquals("Expected 15 family packs", 15, ExerciseAnimationCatalog.packs.size)
        var evaluated = 0
        for (pack in ExerciseAnimationCatalog.packs) {
            assertTrue("Pack ${pack.key} non-empty", pack.specs.isNotEmpty())
            for (spec in pack.specs) {
                val summary = AnimationQualityScorer.evaluate(spec, packName = pack.key, sampleCount = 120)
                val id = spec.exerciseId
                val m = summary.metrics
                assertTrue("$id score in 0..100", summary.score in 0..100)
                assertEquals("$id hard findings clean", 0, m.hardFindingCount)
                assertTrue("$id finite height fill", m.heightFillRatio.isFinite())

                // Phase 4 graduated deterministic CI quality gates across all 128 specs.
                assertTrue(
                    "$id loop joint gap ${m.maxLoopJointGapMeters}m >= 0.03m",
                    m.maxLoopJointGapMeters < 0.03f
                )
                assertTrue(
                    "$id loop velocity seam ${m.loopVelocitySeamMeters}m/step >= 0.09m/step",
                    m.loopVelocitySeamMeters < 0.09f
                )
                assertEquals("$id limb bend-sign inversions", 0, m.bendFlipCount)
                assertTrue(
                    "$id Wall/Bench penetration ${m.maxPropWallBenchPenMeters}m > 0.02m",
                    m.maxPropWallBenchPenMeters <= 0.02f
                )
                assertEquals("$id airborne contact-tag frames", 0, m.airborneContactFrames)
                assertTrue(
                    "$id knee hyperextension ${m.maxKneeHyperextDeg}° > 8°",
                    m.maxKneeHyperextDeg <= 8f
                )
                assertTrue(
                    "$id knee over-flexion ${m.maxKneeFlexDeg}° > 158°",
                    m.maxKneeFlexDeg <= 158f
                )
                assertTrue(
                    "$id elbow over-flexion ${m.maxElbowFlexDeg}° > 158°",
                    m.maxElbowFlexDeg <= 158f
                )
                assertTrue(
                    "$id backwards elbow bend ${m.maxElbowReverseDeg}° > 14°",
                    m.maxElbowReverseDeg <= 14f
                )
                assertTrue(
                    "$id ankle angle ${m.worstAnkleAngleDeg}° outside [8°, 145°]",
                    m.worstAnkleAngleDeg in 8f..145f
                )
                assertTrue(
                    "$id hip hyperextension ${m.maxHipHyperextDeg}° > 48°",
                    m.maxHipHyperextDeg <= 48f
                )
                assertTrue(
                    "$id 3D shoulder ROM violation ${m.maxShoulderViolationDeg}° > 0°",
                    m.maxShoulderViolationDeg == 0f
                )
                assertTrue(
                    "$id IK reach clamp ${m.maxIkOverreachMeters}m > 0.015m",
                    m.maxIkOverreachMeters <= 0.015f
                )
                assertTrue(
                    "$id edge margin ${m.minEdgeMarginRatio} < 0.02",
                    m.minEdgeMarginRatio >= 0.02f
                )
                assertTrue(
                    "$id 3D bone stretch ${(m.maxBoneStretch3DRatio * 100f).toInt()}% > 16%",
                    m.maxBoneStretch3DRatio <= 0.16f
                )
                val blockingFindings = summary.findings.filter {
                    it.severity == AnimationQualityScorer.Severity.CRITICAL ||
                        it.severity == AnimationQualityScorer.Severity.WARN
                }
                assertTrue(
                    "$id has WARN/CRITICAL quality findings: $blockingFindings",
                    blockingFindings.isEmpty()
                )
                evaluated++
            }
        }
        assertEquals("All 150 specs evaluated across packs", 150, evaluated)
    }

    @Test
    fun animationQualityScorerDetectsAnatomicalRomAnd3DBoneStretchViolations() {
        val base = ExerciseAnimationCatalog.packs
            .flatMap { it.specs }
            .first { it.exerciseId == "air_squat" }

        val badKnee = base.copy(
            keyframes = base.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(shinAngle = 90f, thighRelAngle = -35f))
            }
        )
        val kneeSummary = AnimationQualityScorer.evaluate(badKnee, sampleCount = 24)
        assertTrue(
            "Expected knee_rom finding for hyperextended knee, got ${kneeSummary.findings}",
            kneeSummary.findings.any { it.category == "knee_rom" }
        )

        val badAnkle = base.copy(
            anchorMode = AnchorMode.FREE_ROOT_HIP,
            keyframes = base.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(anchorY = 1.0f, shinAngle = -90f, thighRelAngle = 0f, footAngle = 180f))
            }
        )
        val ankleSummary = AnimationQualityScorer.evaluate(badAnkle, sampleCount = 24)
        assertTrue(
            "Expected ankle_rom finding for reversed foot, got ${ankleSummary.findings}",
            ankleSummary.findings.any { it.category == "ankle_rom" }
        )

        val badElbow = base.copy(
            keyframes = base.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(shoulderAngle = -75f, elbowRelAngle = -65f))
            }
        )
        val elbowSummary = AnimationQualityScorer.evaluate(badElbow, sampleCount = 24)
        assertTrue(
            "Expected elbow_rom finding for backwards elbow, got ${elbowSummary.findings}",
            elbowSummary.findings.any { it.category == "elbow_rom" }
        )

        // True 3D elbow ROM evaluates BACK_RACK without skipping (collapsed narrow grip with zero flare reverses elbow).
        val bsBb = ExerciseAnimationCatalog.get("bs_bb")!!
        val badBackRack = bsBb.copy(
            lateral = bsBb.lateral.copy(gripHalfWidth = 0.04f, elbowFlareZ = 0f)
        )
        val backRackSummary = AnimationQualityScorer.evaluate(badBackRack, sampleCount = 24)
        assertTrue(
            "Expected elbow_rom finding on degenerate BACK_RACK grip, got ${backRackSummary.findings}",
            backRackSummary.findings.any { it.category == "elbow_rom" }
        )

        // FREE_ROOT_HIP continuous foot-contact specs must flag horizontal foot skating.
        val bridge = ExerciseAnimationCatalog.get("glute_bridge")!!
        val skatingFeet = bridge.copy(
            keyframes = bridge.keyframes.map { kf ->
                if (kf.t in 0.35f..0.65f) {
                    kf.copy(pose = kf.pose.copy(thighRelAngle = 22f, shinAngle = -45f))
                } else {
                    kf
                }
            }
        )
        val skateSummary = AnimationQualityScorer.evaluate(skatingFeet, sampleCount = 24)
        assertTrue(
            "Expected contact_drift finding for FREE_ROOT_HIP skating feet, got ${skateSummary.findings}",
            skateSummary.findings.any { it.category == "contact_drift" }
        )

        // True 3D shoulder ROM catches posterior hyperextension under rolled/twisted torso.
        val badShoulder3D = base.copy(
            keyframes = base.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(bodyRollDeg = 90f, torsoTwistDeg = 25f, shoulderAngle = -195f, elbowRelAngle = 20f))
            }
        )
        val shoulderSummary = AnimationQualityScorer.evaluate(badShoulder3D, sampleCount = 24)
        assertTrue(
            "Expected shoulder_rom finding under rolled torso, got ${shoulderSummary.findings}",
            shoulderSummary.findings.any { it.category == "shoulder_rom" }
        )

        // Unreachable IK hand target is flagged as WARN/CRITICAL ik_reach_clamp.
        val badIkReach = base.copy(
            keyframes = base.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(handTargetX = 1.60f, handTargetY = 1.60f, armBendDir = -1f))
            }
        )
        val ikSummary = AnimationQualityScorer.evaluate(badIkReach, sampleCount = 24)
        assertTrue(
            "Expected WARN/CRITICAL ik_reach_clamp for unreachable target, got ${ikSummary.findings}",
            ikSummary.findings.any {
                it.category == "ik_reach_clamp" &&
                    (it.severity == AnimationQualityScorer.Severity.WARN ||
                        it.severity == AnimationQualityScorer.Severity.CRITICAL)
            }
        )

        val badStretch = base.copy(
            keyframes = base.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(nearHandZOffset = 0.75f))
            }
        )
        val stretchSummary = AnimationQualityScorer.evaluate(badStretch, sampleCount = 24)
        assertTrue(
            "Expected bone_stretch_3d finding for extreme Z lateral offset, got ${stretchSummary.findings}",
            stretchSummary.findings.any { it.category == "bone_stretch_3d" }
        )
    }

    @Test
    fun bilateral3DMotionPathsDumbbellBenchAuditAnd3DKbAutoFitWorkCorrectly() {
        // 1. Bilateral abduction and alternating hand/foot exercises populate independent 3D secondary tracks.
        for (id in listOf("db_lateral_raise", "db_rear_delt_fly", "bird_dog", "renegade", "glute_kickback")) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            val mp = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
            assertTrue("$id must enable bilateral 3D limb tracking", mp.isBilateralLimb)
            assertEquals("$id secondary track count", 28, mp.secondaryPoints3D.size)
            assertTrue("$id secondary peak valid", mp.secondaryPeakIndex in 0 until 28)
        }

        // 2. Lateral Z-axis motion keeps true Z component in approachDir3D (not corrupted into X).
        val wipers = ExerciseAnimationCatalog.get("windshield_wiper")!!
        val wiperPath = KinematicsEvaluator.sampleMotionPathData(wipers, sampleCount = 28)
        assertTrue(
            "windshield_wiper approachDir3D must point predominantly along Z (${wiperPath.approachDir3D})",
            abs(wiperPath.approachDir3D.z) > 0.5f
        )

        // 3. AnimationQualityScorer audits Dumbbell.bench (including inclined backrest) for penetration.
        val incline = ExerciseAnimationCatalog.get("incline_db_press")!!
        val badIncline = incline.copy(
            lateral = incline.lateral.copy(gripHalfWidth = 0.05f),
            keyframes = incline.keyframes.map { kf ->
                kf.copy(pose = kf.pose.copy(handTargetX = -0.154f, handTargetY = 0.694f))
            }
        )
        val benchAudit = AnimationQualityScorer.evaluate(badIncline, sampleCount = 24)
        assertTrue(
            "Expected prop_clearance finding for hand clipping inclined Dumbbell.bench, got ${benchAudit.findings}",
            benchAudit.findings.any { it.category == "prop_clearance" }
        )

        // 4. autoFitViewport accounts for 3D KettlebellPoseMode (OVERHEAD bell rests behind wrist without clipping).
        val kbPress = ExerciseAnimationCatalog.get("kb_press")!!
        val fitted = StageCamera3D.autoFitViewport(kbPress)
        assertTrue("kb_press fitted viewport maxY covers overhead lockout (${fitted.maxY})", fitted.maxY in 2.08f..2.30f)
    }

    @Test
    fun autoFitViewportTightensLowProfileFloorSpecsWithoutClipping() {
        val cam = StageCamera3D()
        val proj = ProjectedPoint3D()
        val buf = MutableEvaluatedPose()
        val p3 = MutablePose3D()
        val yaws = floatArrayOf(
            StageCamera3D.PRESET_SIDE_YAW,
            StageCamera3D.PRESET_THREE_QUARTER_YAW,
            StageCamera3D.PRESET_FRONT_YAW
        )

        for (id in listOf("mtn_climber", "side_plank", "ab_rollout", "plank", "back_extension")) {
            val spec = ExerciseAnimationCatalog.get(id)!!
            val loose = spec.copy(viewport = WorldRect(-1.4f, -0.2f, 1.4f, 1.8f))
            val fitted = StageCamera3D.autoFitViewport(loose)
            val fittedHeight = fitted.maxY - fitted.minY
            val looseHeight = loose.viewport.maxY - loose.viewport.minY
            assertTrue(
                "$id autoFitViewport height ($fittedHeight) should tighten loose rect ($looseHeight)",
                fittedHeight < looseHeight * 0.65f
            )
            assertTrue("$id autoFitViewport preserves grounded floor margin", fitted.minY <= -0.05f)

            for (yaw in yaws) {
                cam.configure(spec.viewport, 400f, 300f, yawDeg = yaw)
                for (i in 0..24) {
                    KinematicsEvaluator.evaluateInto(spec, i / 24f, buf)
                    p3.liftFrom(buf, spec.lateral)
                    val pts = arrayOf(
                        p3.head, p3.hipCenter, p3.rightHand, p3.leftHand, p3.rightToe, p3.leftToe
                    )
                    for (pt in pts) {
                        cam.projectInto(pt.x, pt.y, pt.z, proj)
                        assertTrue("$id @yaw=$yaw x=${proj.x} in canvas", proj.x in 0f..400f)
                        assertTrue("$id @yaw=$yaw y=${proj.y} in canvas", proj.y in 0f..300f)
                    }
                }
            }
        }
    }

    @Test
    fun engineAnimationPackageContainsZeroAndroidOrComposeImports() {
        val dir = listOf(
            java.io.File("src/main/java/com/wodgen/ultimate/engine/animation"),
            java.io.File("app/src/main/java/com/wodgen/ultimate/engine/animation")
        ).first { it.isDirectory }

        val ktFiles = dir.listFiles { f -> f.isFile && f.extension == "kt" }.orEmpty()
        assertTrue("Expected animation source files", ktFiles.size >= 15)
        for (file in ktFiles) {
            val forbidden = file.readLines().filter { line ->
                val trimmed = line.trim()
                trimmed.startsWith("import android.") || trimmed.startsWith("import androidx.")
            }
            assertTrue(
                "${file.name} must remain pure Kotlin (found Android/Compose imports: $forbidden)",
                forbidden.isEmpty()
            )
        }
    }
}

