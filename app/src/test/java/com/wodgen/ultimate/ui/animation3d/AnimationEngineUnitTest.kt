package com.wodgen.ultimate.ui.animation3d

import com.wodgen.ultimate.engine.animation.OrbitCameraMath
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import com.wodgen.ultimate.engine.animation.gltf.ManifestPhaseWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationEngineUnitTest {

    @Test
    fun orbitCameraMathNormalizesAnglesAndShortestDeltas() {
        assertEquals(0f, OrbitCameraMath.normalizeYawDeg(360f), 1e-4f)
        assertEquals(-170f, OrbitCameraMath.normalizeYawDeg(190f), 1e-4f)
        assertEquals(180f, OrbitCameraMath.normalizeYawDeg(-180f), 1e-4f)
        assertEquals(20f, OrbitCameraMath.shortestAngleDelta(170f, -170f), 1e-4f)
        assertEquals(-20f, OrbitCameraMath.shortestAngleDelta(-170f, 170f), 1e-4f)
        assertEquals(OrbitCameraMath.MIN_PITCH_DEG, OrbitCameraMath.clampPitchDeg(-12f), 1e-4f)
        assertEquals(OrbitCameraMath.MAX_PITCH_DEG, OrbitCameraMath.clampPitchDeg(88f), 1e-4f)
        assertEquals(0.25f, OrbitCameraMath.wrapUnit(-0.75f), 1e-4f)
        assertEquals(0.25f, OrbitCameraMath.wrapUnit(1.25f), 1e-4f)
    }

    @Test
    fun gltfClipEntryResolvesPhasesAndStepsToDistinctPhaseKeys() {
        val clip = GltfClipEntry(
            exerciseId = "air_squat",
            packAssetPath = "animations/packs/squat.glb",
            durationSec = 3.0f,
            teachingFrameT = 0.48f,
            phases = listOf(
                ManifestPhaseWindow(0.0f, 0.2f, PhaseKey.SET, 0.1f, cueIndex = 0),
                ManifestPhaseWindow(0.2f, 0.5f, PhaseKey.DESCEND, 0.35f, cueIndex = 1),
                ManifestPhaseWindow(0.5f, 0.7f, PhaseKey.BOTTOM, 0.6f, cueIndex = 1),
                ManifestPhaseWindow(0.7f, 0.9f, PhaseKey.DRIVE_UP, 0.8f, cueIndex = 2),
                ManifestPhaseWindow(0.9f, 1.0f, PhaseKey.SET, 0.95f, cueIndex = 0)
            )
        )

        assertEquals(0, clip.resolvePhaseIndex(0.0f))
        assertEquals(2, clip.resolvePhaseIndex(0.55f))
        assertEquals(4, clip.resolvePhaseIndex(0.99f))
        assertEquals(0.35f, clip.nextPhaseInspectT(0), 1e-4f)
        // Wrapping from trailing SET skips leading SET to DESCEND
        assertEquals(0.35f, clip.nextPhaseInspectT(4), 1e-4f)
        // Cue index picks last matching phase inspectT
        assertEquals(0.6f, clip.inspectTForCue(1) ?: -1f, 1e-4f)
    }

    @Test
    fun projectedSkeletonMapsNdcToScreenRejectsBehindCameraAndTracksBarAnchor() {
        val skeleton = ProjectedSkeleton2D()
        val identity = doubleArrayOf(
            1.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, 1.0, 0.0,
            0.0, 0.0, 0.0, 1.0
        )
        // Perspective-like clip matrix where cw = -z (points at z = -1 project with cw = 1)
        val simpleProj = doubleArrayOf(
            1.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, -1.0, -1.0,
            0.0, 0.0, 0.0, 0.0
        )
        skeleton.beginFrame(identity, simpleProj, viewportW = 400f, viewportH = 200f, yawDeg = 32f)

        val out = FloatArray(2)
        // Center point in front of camera (0, 0, -1) -> screen center (200, 100)
        assertTrue(skeleton.projectWorld(0f, 0f, -1f, out))
        assertEquals(200f, out[0], 1e-3f)
        assertEquals(100f, out[1], 1e-3f)

        // Top-right NDC (1, 1) at z=-1 -> screen (400, 0)
        assertTrue(skeleton.projectWorld(1f, 1f, -1f, out))
        assertEquals(400f, out[0], 1e-3f)
        assertEquals(0f, out[1], 1e-3f)

        // Point behind camera (z = +1 -> cw = -1 <= 0) must be rejected cleanly
        assertFalse(skeleton.projectWorld(0f, 0f, 1f, out))
        assertTrue(out[0].isNaN() && out[1].isNaN())

        // Motion path peak detection + bar path anchor
        skeleton.setBarPathAnchor(0.05f, 0.12f)
        assertTrue(skeleton.hasBarPathAnchor)
        assertEquals(0.12f, skeleton.barPathAnchorZ, 1e-4f)

        skeleton.setMotionPathPoint3D(0, 0f, 0f, -1f)
        skeleton.setMotionPathPoint3D(1, 0f, 0.5f, -1f)
        skeleton.setMotionPathPoint3D(2, 0f, 1.2f, -1f)
        skeleton.setMotionPathPoint3D(3, 0f, 0.3f, -1f)
        skeleton.finalizeMotionPath3D(4)
        assertEquals(2, skeleton.motionPeakIdx)
        skeleton.projectMotionPath()
        assertEquals(200f, skeleton.motionScreenX[0], 1e-3f)
        assertEquals(100f, skeleton.motionScreenY[0], 1e-3f)
    }
}
