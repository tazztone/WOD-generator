package com.wodgen.ultimate.ui.animation3d

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.wodgen.ultimate.engine.animation.gltf.ManifestPhaseWindow
import com.wodgen.ultimate.ui.components.drawScrubTrack

/**
 * Minimal draw-phase-only 2D stage overlay rendering exclusively the bottom timeline scrub bar
 * for a clean, uncluttered 3D studio stage. Reads [progressState] strictly inside DrawScope so
 * 60–120 Hz playback triggers draw invalidation only (zero Compose recompositions).
 */
@Composable
internal fun StageOverlay2D(
    progressState: FloatState,
    phases: List<ManifestPhaseWindow>,
    isScrubbing: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawScrubTrack(
            t = progressState.floatValue,
            phases = phases,
            isScrubbing = isScrubbing,
            isPlaying = isPlaying,
            accentColor = accentColor
        )
    }
}
