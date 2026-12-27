package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.ui.components.InfoTipButton
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import com.wodgen.ultimate.ui.theme.accentForMode
import kotlin.math.roundToInt

/**
 * Balanced full-width training-mode selector strip for WOD Conditioning vs Strength Training.
 */
@Composable
internal fun TrainingModeStrip(
    activeMode: TrainingMode,
    ui: UiStrings,
    onSelectMode: (TrainingMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModePill(
            mode = TrainingMode.WOD,
            title = ui.modeWod,
            subtitle = ui.modeWodSub,
            icon = Icons.Default.Bolt,
            active = activeMode == TrainingMode.WOD,
            onClick = { onSelectMode(TrainingMode.WOD) },
            testTag = "mode_tab_wod",
            modifier = Modifier.weight(1f)
        )
        ModePill(
            mode = TrainingMode.STRENGTH,
            title = ui.modeStrength,
            subtitle = ui.modeStrengthSub,
            icon = Icons.Default.FitnessCenter,
            active = activeMode == TrainingMode.STRENGTH,
            onClick = { onSelectMode(TrainingMode.STRENGTH) },
            testTag = "mode_tab_strength",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModePill(
    mode: TrainingMode,
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val pillAccent = accentForMode(mode)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) pillAccent.soft else WodColors.Panel,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) pillAccent.border else WodColors.Line
        ),
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .semantics {
                role = Role.Tab
                selected = active
            }
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) pillAccent.primary else WodColors.PanelHover)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) WodColors.Canvas else WodColors.InkMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (active) pillAccent.primary else WodColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) WodColors.InkMuted else WodColors.InkDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StrengthConfigSection(
    config: WorkoutConfig,
    t: AppLocale,
    ui: UiStrings,
    onUpdateConfig: ((WorkoutConfig) -> WorkoutConfig) -> Unit,
    onUpdateStrengthConfig: ((StrengthConfig) -> StrengthConfig) -> Unit,
    onSelectStrengthSplit: (String) -> Unit,
    onSelectStrengthFocus: (String?) -> Unit,
    onShowInfo: (String) -> Unit
) {
    val accent = LocalModeAccent.current
    val sc = config.strengthConfig
    val effectiveCount = StrengthGenerator.recommendedExerciseCount(sc)
    val compatibleFocuses = StrengthGenerator.compatibleFocusAreas(sc.split)
    val splitRows = listOf(
        listOf("Full Body", "Upper", "Lower"),
        listOf("Push", "Pull"),
        listOf("Legs", "Glutes")
    )

    // Split selector card (balanced 3-row layout including dedicated Glutes split)
    WodCard {
        Text(ui.splitLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
        Spacer(Modifier.height(8.dp))
        splitRows.forEachIndexed { rowIdx, rowSplits ->
            if (rowIdx > 0) Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowSplits.forEach { split ->
                    val active = sc.split == split
                    val label = ui.splitNames[split] ?: split
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .semantics {
                                role = Role.RadioButton
                                selected = active
                            }
                            .clickable { onSelectStrengthSplit(split) }
                            .testTag("split_chip_${split.lowercase().replace(' ', '_')}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) accent.soft else WodColors.Canvas,
                        border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) accent.border else WodColors.Line)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) accent.primary else WodColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // Target Focus selector card (optional muscle-group bias layered on top of split)
    WodCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(ui.focusAreaLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            val activeFocus = sc.focusArea
            if (activeFocus == null) {
                Text(
                    text = ui.focusBalanced,
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = WodColors.InkDim
                )
            } else {
                val focusLabel = ui.focusAreaNames[activeFocus] ?: activeFocus
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.soft,
                    border = BorderStroke(1.dp, accent.border),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics { role = Role.Button }
                        .clickable { onSelectStrengthFocus(null) }
                        .testTag("focus_clear_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = String.format(ui.focusBadgeFmt, focusLabel),
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = accent.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = ui.close,
                            tint = accent.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StrengthGenerator.FOCUS_AREAS.forEach { area ->
                val active = sc.focusArea == area
                val compatible = area in compatibleFocuses
                val label = ui.focusAreaNames[area] ?: area
                val containerColor = when {
                    active -> accent.soft
                    compatible -> WodColors.Canvas
                    else -> WodColors.Canvas.copy(alpha = 0.55f)
                }
                val borderColor = when {
                    active -> accent.border
                    compatible -> WodColors.Line
                    else -> WodColors.Line.copy(alpha = 0.55f)
                }
                val textColor = when {
                    active -> accent.primary
                    compatible -> WodColors.InkMuted
                    else -> WodColors.InkDim
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics {
                            role = Role.Checkbox
                            toggleableState = if (active) ToggleableState.On else ToggleableState.Off
                        }
                        .clickable { onSelectStrengthFocus(area) }
                        .testTag("focus_chip_${area.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = containerColor,
                    border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (active) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = accent.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Training Goal selector card (2x2 grid)
    WodCard {
        Text(ui.goalLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
        Spacer(Modifier.height(8.dp))
        StrengthGenerator.GOALS.chunked(2).forEachIndexed { rowIdx, rowGoals ->
            if (rowIdx > 0) Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowGoals.forEach { goal ->
                    val active = sc.goal == goal
                    val label = ui.goalNames[goal] ?: goal
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .semantics {
                                role = Role.RadioButton
                                selected = active
                            }
                            .clickable { onUpdateStrengthConfig { it.copy(goal = goal) } }
                            .testTag("goal_chip_${goal.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) accent.soft else WodColors.Canvas,
                        border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) accent.primary else WodColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // Duration & Level card
    WodCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(t.duration, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${sc.duration}",
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = accent.primary
                )
                Text(
                    text = " ${ui.minShort}",
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = WodColors.InkMuted,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
        Slider(
            value = sc.duration.toFloat(),
            onValueChange = { v ->
                val snapped = ((v / 5f).roundToInt() * 5).coerceIn(20, 90)
                onUpdateStrengthConfig { it.copy(duration = snapped) }
            },
            valueRange = 20f..90f,
            colors = SliderDefaults.colors(
                thumbColor = accent.primary,
                activeTrackColor = accent.primary,
                inactiveTrackColor = WodColors.PanelHover
            ),
            modifier = Modifier
                .testTag("strength_duration_slider")
                .semantics { contentDescription = "${t.duration}: ${sc.duration} ${ui.minShort}" }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20m", "45m", "60m", "90m").forEach {
                Text(it, fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim)
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = WodColors.Line)
        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Text(t.level, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            InfoTipButton(contentDescription = "${t.level} ${ui.infoTitle}", onClick = { onShowInfo(t.ttLevel) })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(WodColors.Canvas)
                .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Rx" to t.rx, "Scaled" to t.scaled, "Beginner" to t.beginner).forEach { (value, label) ->
                val active = config.difficulty == value
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .semantics {
                            role = Role.RadioButton
                            selected = active
                        }
                        .clickable { onUpdateConfig { it.copy(difficulty = value) } },
                    shape = RoundedCornerShape(9.dp),
                    color = if (active) WodColors.PanelHover else WodColors.Canvas,
                    border = if (active) BorderStroke(1.dp, accent.border) else null
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) accent.primary else WodColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Strength Session Options Card
    WodCard(contentPadding = PaddingValues(0.dp)) {
        // Auto exercise count + optional manual slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(ui.autoCountLabel, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                        Text(
                            text = "$effectiveCount ${ui.movementsCount}",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = accent.primary
                        )
                    }
                    Text(ui.autoCountSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                }
                Spacer(Modifier.width(8.dp))
                WodSwitch(
                    checked = sc.autoExerciseCount,
                    onCheckedChange = { checked -> onUpdateStrengthConfig { it.copy(autoExerciseCount = checked) } },
                    label = ui.autoCountLabel,
                    modifier = Modifier.testTag("strength_auto_count_switch")
                )
            }
            if (!sc.autoExerciseCount) {
                Slider(
                    value = sc.numExercises.toFloat(),
                    onValueChange = { v ->
                        onUpdateStrengthConfig { it.copy(numExercises = v.roundToInt().coerceIn(3, 8)) }
                    },
                    valueRange = 3f..8f,
                    steps = 4,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = WodColors.PanelHover
                    ),
                    modifier = Modifier
                        .testTag("strength_count_slider")
                        .semantics { contentDescription = "${t.movements}: ${sc.numExercises}" }
                )
            }
        }

        HorizontalDivider(color = WodColors.Line)

        // Warmup & Ramp-Up toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(t.includeWarmup, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                Text(ui.strengthWarmupSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
            }
            Spacer(Modifier.width(8.dp))
            WodSwitch(
                checked = sc.includeWarmup,
                onCheckedChange = { checked -> onUpdateStrengthConfig { it.copy(includeWarmup = checked) } },
                label = t.includeWarmup,
                modifier = Modifier.testTag("strength_warmup_switch")
            )
        }

        HorizontalDivider(color = WodColors.Line)

        // Superset Accessories toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(ui.supersetAccessories, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                Text(ui.supersetAccessoriesSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
            }
            Spacer(Modifier.width(8.dp))
            WodSwitch(
                checked = sc.supersetAccessories,
                onCheckedChange = { checked -> onUpdateStrengthConfig { it.copy(supersetAccessories = checked) } },
                label = ui.supersetAccessories,
                modifier = Modifier.testTag("strength_superset_switch")
            )
        }
    }
}
