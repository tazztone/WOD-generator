package com.wodgen.ultimate.ui.animation3d

import com.wodgen.ultimate.engine.animation.OrbitCameraMath
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import com.wodgen.ultimate.engine.animation.gltf.ManifestPhaseWindow
import org.junit.Assert.assertEquals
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
}
