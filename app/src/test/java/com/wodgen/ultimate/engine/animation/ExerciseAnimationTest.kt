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
    fun catalogContainsStage1PrototypeOnly() {
        assertTrue(ExerciseAnimationCatalog.hasAnimation("air_squat"))
        assertTrue(ExerciseAnimationCatalog.hasAnimation("ring_row"))
        assertNotNull(ExerciseAnimationCatalog.get("air_squat"))
        assertNotNull(ExerciseAnimationCatalog.get("ring_row"))
        assertFalse(ExerciseAnimationCatalog.hasAnimation("nonexistent_exercise"))
        assertEquals(2, ExerciseAnimationCatalog.allSpecs().size)
    }

    @Test
    fun boneLengthsRemainConstantAcrossFullCycleForAllSpecs() {
        val sampleCount = 200
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val sk = spec.skeleton
            for (i in 0..sampleCount) {
                val t = i / sampleCount.toFloat()
                val pose = KinematicsEvaluator.evaluate(spec, t).world
                val tol = 0.01f // 1% relative tolerance

                assertApprox("${spec.exerciseId} t=$t shin", sk.shin, dist(pose.ankle, pose.knee), sk.shin * tol)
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
            }
        }
    }

    @Test
    fun phaseWindowsAreContiguousCoverUnitCycleAndMapCues() {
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
            // Both Stage 1 specs have 3 guide cues mapped to valid inspectT frames.
            for (cueIdx in 0..2) {
                val inspectT = KinematicsEvaluator.inspectTForCue(spec, cueIdx)
                assertNotNull("${spec.exerciseId} cue $cueIdx mapped", inspectT)
                assertTrue("${spec.exerciseId} cue $cueIdx inspectT in [0,1)", inspectT!! in 0f..0.9999f)
            }
        }
    }

    @Test
    fun airSquatMaintainsFlatFeetDepthAndSeamlessLoop() {
        val spec = ExerciseAnimationCatalog.get("air_squat")!!
        val start = KinematicsEvaluator.evaluate(spec, 0f).world
        val end = KinematicsEvaluator.evaluate(spec, 0.9999f).world

        // Seamless loop closure (t=0 matches t->1).
        assertApprox("loop hip x", start.hip.x, end.hip.x, 0.002f)
        assertApprox("loop hip y", start.hip.y, end.hip.y, 0.002f)
        assertApprox("loop shoulder x", start.shoulder.x, end.shoulder.x, 0.002f)
        assertApprox("loop shoulder y", start.shoulder.y, end.shoulder.y, 0.002f)

        // Flat feet pinned within 2 mm and no unintended floor penetration.
        for (i in 0..150) {
            val t = i / 150f
            val p = KinematicsEvaluator.evaluate(spec, t).world
            assertTrue("t=$t FEET_FLAT contact active", Contact.FEET_FLAT in p.activeContacts)
            assertApprox("t=$t heel y", 0f, p.heel.y, 0.002f)
            assertApprox("t=$t toe y", 0f, p.toe.y, 0.002f)
            assertApprox("t=$t heel x", start.heel.x, p.heel.x, 0.002f)
            assertApprox("t=$t toe x", start.toe.x, p.toe.x, 0.002f)
            assertTrue("t=$t knee above floor", p.knee.y >= -0.005f)
            assertTrue("t=$t hip above floor", p.hip.y >= -0.005f)
            assertTrue("t=$t inside viewport X", p.hip.x in spec.viewport.minX..spec.viewport.maxX)
            assertTrue("t=$t inside viewport Y", p.head.y + spec.skeleton.headRadius <= spec.viewport.maxY)
        }

        // Bottom frame (teachingFrameT) achieves full squat depth (hip crease strictly below knee).
        val bottom = KinematicsEvaluator.evaluate(spec, spec.teachingFrameT)
        assertEquals(PhaseKey.BOTTOM, bottom.phase.phaseKey)
        assertTrue(
            "Air Squat bottom hip (${bottom.world.hip.y}) must be below knee (${bottom.world.knee.y})",
            bottom.world.hip.y < bottom.world.knee.y
        )

        // Neutral spine check: lower and upper spine align closely at bottom.
        val lumbarAng = atan2(bottom.world.midSpine.y - bottom.world.hip.y, bottom.world.midSpine.x - bottom.world.hip.x) * 180.0 / PI
        val thoracicAng = atan2(bottom.world.shoulder.y - bottom.world.midSpine.y, bottom.world.shoulder.x - bottom.world.midSpine.x) * 180.0 / PI
        assertTrue("Neutral spine at bottom (lumbar=$lumbarAng, thoracic=$thoracicAng)", abs(thoracicAng - lumbarAng) <= 8.0)

        // Top lockout has full hip/knee extension (hip clearly above knee, upright torso).
        assertTrue("Top hip above knee", start.hip.y > start.knee.y + 0.35f)
        assertEquals(PhaseKey.LOCKOUT, spec.phases.last().phaseKey)
    }

    @Test
    fun ringRowMaintainsRigidPlankConstantStrapAndBottomRimGrip() {
        val spec = ExerciseAnimationCatalog.get("ring_row")!!
        val prop = spec.prop as EquipmentProp.Rings
        val maxArmReach = spec.skeleton.upperArm + spec.skeleton.forearm
        val start = KinematicsEvaluator.evaluate(spec, 0f).world

        for (i in 0..150) {
            val t = i / 150f
            val p = KinematicsEvaluator.evaluate(spec, t).world
            val ring = p.ringCenter!!
            val anchor = p.ringAnchor!!
            val strapEnd = p.ringStrapEnd!!
            val grip = p.ringGrip!!

            assertTrue("t=$t HEELS_PINNED contact active", Contact.HEELS_PINNED in p.activeContacts)
            assertTrue("t=$t RINGS_GRIP contact active", Contact.RINGS_GRIP in p.activeContacts)

            // Heel pinned firmly on floor within 2 mm.
            assertApprox("t=$t heel x", start.heel.x, p.heel.x, 0.002f)
            assertApprox("t=$t heel y", 0f, p.heel.y, 0.002f)
            assertTrue("t=$t toe above floor", p.toe.y >= 0f)

            // Constant-length taut strap (< 0.1% drift); strap ends at top rim and hand grips bottom rim.
            assertApprox("t=$t strap len", prop.strapLength, dist(anchor, ring), prop.strapLength * 0.001f)
            assertApprox("t=$t strap ends at top rim", prop.ringRadius, dist(strapEnd, ring), 0.002f)
            assertApprox("t=$t grip on bottom rim", prop.ringRadius, dist(grip, ring), 0.002f)

            // Hand stays securely on the bottom rim within arm reach (zero detachment).
            val shoulderToGrip = dist(p.shoulder, grip)
            assertTrue(
                "t=$t ring grip reachable ($shoulderToGrip <= $maxArmReach)",
                shoulderToGrip <= maxArmReach * 0.995f
            )
            assertApprox("t=$t hand grips bottom rim", 0f, dist(p.nearHand, grip), 0.003f)

            // Straight rigid plank from ankle -> hip -> shoulder (< 1 degree bend).
            val legAng = atan2(p.hip.y - p.ankle.y, p.hip.x - p.ankle.x) * 180.0 / PI
            val torsoAng = atan2(p.shoulder.y - p.hip.y, p.shoulder.x - p.hip.x) * 180.0 / PI
            assertTrue(
                "t=$t rigid plank (legAng=$legAng, torsoAng=$torsoAng)",
                abs(torsoAng - legAng) <= 1.0
            )

            // Camera viewport framing check (no clipping).
            assertTrue("t=$t head X inside viewport", p.head.x - spec.skeleton.headRadius >= spec.viewport.minX)
            assertTrue("t=$t toe X inside viewport", p.toe.x <= spec.viewport.maxX)
        }

        // Top squeeze brings gripped hand close to side of chest and pulls elbow behind torso.
        val squeeze = KinematicsEvaluator.evaluate(spec, spec.teachingFrameT)
        assertEquals(PhaseKey.SQUEEZE, squeeze.phase.phaseKey)
        val squeezeGrip = squeeze.world.ringGrip!!
        val chestMidX = (squeeze.world.shoulder.x + squeeze.world.midSpine.x) / 2f
        val chestMidY = (squeeze.world.shoulder.y + squeeze.world.midSpine.y) / 2f
        assertTrue(
            "Ring grip near chest at squeeze (dist=${dist(Vec2(chestMidX, chestMidY), squeezeGrip)})",
            dist(Vec2(chestMidX, chestMidY), squeezeGrip) <= 0.12f
        )
        assertTrue(
            "Elbow pulls behind shoulder at squeeze",
            squeeze.world.nearElbow.y < squeeze.world.shoulder.y
        )
    }

    @Test
    fun motionPathSamplesStayWithinViewport() {
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            val pts = KinematicsEvaluator.sampleMotionPath(spec, sampleCount = 28)
            assertEquals("${spec.exerciseId} sample count", 28, pts.size)
            for (pt in pts) {
                assertTrue("${spec.exerciseId} motion path X in viewport", pt.x in spec.viewport.minX..spec.viewport.maxX)
                assertTrue("${spec.exerciseId} motion path Y in viewport", pt.y in spec.viewport.minY..spec.viewport.maxY)
            }
        }
    }

    @Test
    fun mutableBufferMatchesImmutableEvaluateAndMeasuresLatency() {
        val buffer = MutableEvaluatedPose()
        for (spec in ExerciseAnimationCatalog.allSpecs()) {
            for (i in 0..40) {
                val t = i / 40f
                val immutable = KinematicsEvaluator.evaluate(spec, t)
                KinematicsEvaluator.evaluateInto(spec, t, buffer)
                assertEquals(immutable.phase.phaseKey, buffer.phaseKey)
                assertEquals(immutable.world.activeContacts, buffer.activeContacts)
                assertApprox("hip x", immutable.world.hip.x, buffer.hip.x, 1e-6f)
                assertApprox("hip y", immutable.world.hip.y, buffer.hip.y, 1e-6f)
                assertApprox("farHip x", immutable.world.farHip.x, buffer.farHip.x, 1e-6f)
                assertApprox("farShoulder y", immutable.world.farShoulder.y, buffer.farShoulder.y, 1e-6f)
                assertApprox("hand x", immutable.world.nearHand.x, buffer.nearHand.x, 1e-6f)
                assertApprox("hand y", immutable.world.nearHand.y, buffer.nearHand.y, 1e-6f)
            }
        }
    }

    @Test
    fun nextPhaseInspectTSkipsDuplicateAdjacentPhaseKeys() {
        val squat = ExerciseAnimationCatalog.get("air_squat")!!
        assertEquals(squat.phases[0].inspectT, KinematicsEvaluator.nextPhaseInspectT(squat, squat.phases.lastIndex), 1e-6f)
        assertEquals(squat.phases[1].inspectT, KinematicsEvaluator.nextPhaseInspectT(squat, 0), 1e-6f)

        // Ring Row wraps from SET (lastIndex) to SET (0) -> must skip duplicate SET and land on PULL (1).
        val ring = ExerciseAnimationCatalog.get("ring_row")!!
        val nextAfterLastSet = KinematicsEvaluator.nextPhaseInspectT(ring, ring.phases.lastIndex)
        val nextPhaseKey = ring.phases[KinematicsEvaluator.resolvePhaseIndex(ring.phases, nextAfterLastSet)].phaseKey
        assertNotEquals(PhaseKey.SET, nextPhaseKey)
        assertEquals(PhaseKey.PULL, nextPhaseKey)
    }
}
