package com.wodgen.ultimate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.engine.animation.OrbitCameraMath
import com.wodgen.ultimate.engine.animation.gltf.MuscleHeatmapPalette
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt

@Composable
internal fun StagePhaseBadge(
    phaseLabel: String,
    isPlaying: Boolean,
    stepHint: String,
    onStepNextPhase: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Box(
        modifier = modifier
            .padding(start = 6.dp, top = 4.dp)
            .then(
                if (!isPlaying) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .semantics {
                            role = Role.Button
                            contentDescription = "$phaseLabel · $stepHint"
                        }
                        .clickable(onClick = onStepNextPhase)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("anim_phase_badge"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accent.soft,
            border = BorderStroke(1.dp, accent.border)
        ) {
            Text(
                text = if (!isPlaying) "$phaseLabel ›" else phaseLabel,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = accent.primary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
internal fun StageTopControlsRow(
    isCameraModified: Boolean,
    hasMuscles: Boolean,
    showMuscleHeatmap: Boolean,
    speedLabel: String,
    isSlowTempo: Boolean,
    isPlaying: Boolean,
    ui: UiStrings,
    onResetView: () -> Unit,
    onToggleHeatmap: () -> Unit,
    onCycleSpeed: () -> Unit,
    onTogglePlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Row(
        modifier = modifier.padding(top = 2.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = isCameraModified,
            enter = fadeIn(animationSpec = tween(140)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            IconButton(
                onClick = onResetView,
                modifier = Modifier.testTag("anim_reset_view_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(WodColors.Panel.copy(alpha = 0.85f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = ui.animResetView,
                        tint = accent.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (hasMuscles) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .semantics {
                        role = Role.Switch
                        selected = showMuscleHeatmap
                        contentDescription = ui.animMuscleHeatmap
                    }
                    .clickable(onClick = onToggleHeatmap)
                    .testTag("anim_heatmap_toggle")
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (showMuscleHeatmap) Color(0x2EFF3B30) else WodColors.Panel.copy(alpha = 0.85f),
                    border = BorderStroke(
                        1.dp,
                        if (showMuscleHeatmap) Color(0x99FF3B30) else WodColors.LineStrong
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (showMuscleHeatmap) Color(MuscleHeatmapPalette.PRIMARY_SWATCH_ARGB)
                                    else WodColors.InkDim
                                )
                        )
                        Text(
                            text = ui.animMuscleHeatmap,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (showMuscleHeatmap) WodColors.Ink else WodColors.InkMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .semantics {
                    role = Role.Button
                    contentDescription = "${ui.animTeachingTempo} $speedLabel"
                }
                .clickable(onClick = onCycleSpeed)
                .testTag("anim_speed_toggle")
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSlowTempo) accent.soft else WodColors.Panel.copy(alpha = 0.85f),
                border = BorderStroke(
                    1.dp,
                    if (isSlowTempo) accent.border else WodColors.LineStrong
                )
            ) {
                Text(
                    text = speedLabel,
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isSlowTempo) accent.primary else WodColors.InkMuted,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }

        IconButton(
            onClick = onTogglePlayback,
            modifier = Modifier.testTag("anim_play_pause_button")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(WodColors.Panel.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) ui.animPause else ui.animPlay,
                    tint = WodColors.Ink,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MuscleHeatmapLegend(
    targetMuscles: List<String>,
    heatmapEnabled: Boolean,
    ui: UiStrings,
    onSelectMuscle: (String) -> Unit
) {
    val normalized = remember(targetMuscles) {
        targetMuscles.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
    }
    if (normalized.isEmpty()) return

    val primaryColor = Color(MuscleHeatmapPalette.PRIMARY_SWATCH_ARGB)
    val secondaryColor = Color(MuscleHeatmapPalette.SECONDARY_SWATCH_ARGB)

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("anim_muscle_legend")
    ) {
        normalized.forEachIndexed { idx, muscleKey ->
            val isPrimary = idx == 0
            val swatch = if (isPrimary) primaryColor else secondaryColor
            val tierLabel = if (isPrimary) ui.animMusclePrimary else ui.animMuscleSecondary
            val muscleName = ui.muscleNames[muscleKey]
                ?: muscleKey.replace('_', ' ').replaceFirstChar { it.uppercase() }

            // Enforce 48dp minimum interactive touch target around compact visual pill
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .semantics {
                        role = Role.Button
                        contentDescription = "$tierLabel: $muscleName"
                    }
                    .clickable { onSelectMuscle(muscleKey) }
                    .testTag("anim_muscle_chip_$muscleKey")
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (heatmapEnabled) swatch.copy(alpha = if (isPrimary) 0.16f else 0.11f) else WodColors.Canvas,
                    border = BorderStroke(
                        1.dp,
                        if (heatmapEnabled) swatch.copy(alpha = if (isPrimary) 0.55f else 0.38f) else WodColors.Line
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (heatmapEnabled) swatch else WodColors.InkDim)
                        )
                        Text(
                            text = muscleName,
                            fontFamily = MonoFont,
                            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.sp,
                            color = if (heatmapEnabled) WodColors.Ink else WodColors.InkMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = tierLabel,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.sp,
                            color = if (heatmapEnabled) swatch.copy(alpha = 0.9f) else WodColors.InkDim,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrbitStatusRow(
    isOrbiting: Boolean,
    isPlaying: Boolean,
    speedLabel: String,
    isSlowTempo: Boolean,
    yawState: FloatState,
    ui: UiStrings,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            tint = if (isOrbiting) accent.primary else WodColors.InkDim,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = when {
                isOrbiting -> "3D · ${OrbitCameraMath.normalizeYawDeg(yawState.floatValue).roundToInt()}°"
                isPlaying -> "${ui.animOrbitHint}${if (isSlowTempo) " · $speedLabel" else ""}"
                else -> "${ui.animPaused} · ${ui.animStepPhaseHint}"
            },
            fontFamily = MonoFont,
            fontSize = 10.sp,
            color = if (isOrbiting) accent.primary else WodColors.InkDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun AnglePresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (selected) accent.soft else WodColors.Canvas,
            border = BorderStroke(1.dp, if (selected) accent.border else WodColors.Line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label,
                    fontFamily = MonoFont,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    color = if (selected) accent.primary else WodColors.InkMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
