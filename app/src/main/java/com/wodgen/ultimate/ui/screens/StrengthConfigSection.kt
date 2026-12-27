package com.wodgen.ultimate.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.SplitProgram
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
        shape = RoundedCornerShape(13.dp),
        color = if (active) pillAccent.soft else WodColors.Panel,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) pillAccent.border else WodColors.Line
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(13.dp))
            .semantics {
                role = Role.Tab
                selected = active
            }
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) pillAccent.primary else WodColors.PanelHover)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) WodColors.Canvas else WodColors.InkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(0.dp),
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
    suggestedNextSplitDays: Map<String, String> = emptyMap(),
    onUpdateConfig: ((WorkoutConfig) -> WorkoutConfig) -> Unit,
    onUpdateStrengthConfig: ((StrengthConfig) -> StrengthConfig) -> Unit,
    onSelectStrengthProgram: (SplitProgram) -> Unit,
    onSelectStrengthSplit: (String) -> Unit,
    onSelectStrengthFocus: (String?) -> Unit,
    onShowTerm: (String) -> Unit
) {
    val accent = LocalModeAccent.current
    val sc = config.strengthConfig
    val effectiveCount = StrengthGenerator.recommendedExerciseCount(sc)
    val activeProgram = StrengthGenerator.programForSplit(sc.split)
    val suggestedDayForActiveProgram = suggestedNextSplitDays[activeProgram.id]
    val compatibleFocuses = StrengthGenerator.compatibleFocusAreas(sc.split)
    val orderedCompatibleFocuses = StrengthGenerator.FOCUS_AREAS.filter { it in compatibleFocuses }

    // Unified Split Program + Today's Day + Optional Muscle Emphasis Card
    WodCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ui.splitLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                InfoTipButton(
                    contentDescription = "${ui.splitLabel} ${ui.infoTitle}",
                    onClick = { onShowTerm(TermId.STRENGTH_SPLITS) }
                )
            }
            Text(
                text = ui.splitNames[sc.split] ?: sc.split,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = accent.primary
            )
        }

        // 3 cohesive real-world Split Programs: Full Body | Upper / Lower | Push / Pull / Legs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SplitProgram.entries.forEach { program ->
                val isSelected = activeProgram == program
                val label = ui.splitProgramNames[program.id] ?: program.days.joinToString(" / ")
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        }
                        .clickable { onSelectStrengthProgram(program) }
                        .testTag("split_program_${program.id}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) accent.soft else WodColors.Canvas,
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) accent.border else WodColors.Line
                    )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) accent.primary else WodColors.InkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Inline Day Selector for multi-day programs (Upper / Lower or Push / Pull / Legs)
        AnimatedVisibility(
            visible = activeProgram.days.size > 1,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = ui.sessionDayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = WodColors.InkDim
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WodColors.Canvas)
                        .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    activeProgram.days.forEach { day ->
                        val active = sc.split == day
                        val isNext = suggestedDayForActiveProgram == day
                        val dayLabel = ui.splitNames[day] ?: day
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .semantics {
                                    role = Role.RadioButton
                                    selected = active
                                }
                                .clickable { onSelectStrengthSplit(day) }
                                .testTag("split_chip_${day.lowercase().replace(' ', '_')}"),
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) WodColors.PanelHover else WodColors.Canvas,
                            border = if (active) BorderStroke(1.dp, accent.border) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) accent.primary else WodColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isNext) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (active) accent.primary else accent.soft,
                                        border = if (active) null else BorderStroke(1.dp, accent.border)
                                    ) {
                                        Text(
                                            text = ui.nextUpBadge,
                                            fontFamily = MonoFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = if (active) WodColors.Canvas else accent.primary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scoped Optional Muscle Emphasis (only muscles valid for the selected day — zero duplicate Glutes split)
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = WodColors.Line)
        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ui.optionalEmphasisLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                InfoTipButton(
                    contentDescription = "${ui.optionalEmphasisLabel} ${ui.infoTitle}",
                    onClick = { onShowTerm(TermId.MUSCLE_EMPHASIS) }
                )
            }
            val activeFocus = sc.focusArea
            if (activeFocus == null) {
                Text(
                    text = ui.optionalEmphasisSub,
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

        Spacer(Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            orderedCompatibleFocuses.forEach { area ->
                val active = sc.focusArea == area
                val label = ui.focusAreaNames[area] ?: area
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
                    color = if (active) accent.soft else WodColors.Canvas,
                    border = BorderStroke(
                        if (active) 1.5.dp else 1.dp,
                        if (active) accent.border else WodColors.Line
                    )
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
                            color = if (active) accent.primary else WodColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Rich 2x2 Training Goal Selector Card (clarifies Strength vs Hypertrophy vs Powerbuilding vs Endurance)
    WodCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(ui.goalLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            InfoTipButton(
                contentDescription = "${ui.goalLabel} ${ui.infoTitle}",
                onClick = { onShowTerm(TermId.STRENGTH_GOALS) }
            )
        }
        StrengthGenerator.GOALS.chunked(2).forEachIndexed { rowIdx, rowGoals ->
            if (rowIdx > 0) Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowGoals.forEach { goal ->
                    val active = sc.goal == goal
                    val title = ui.goalShortNames[goal] ?: ui.goalNames[goal] ?: goal
                    val subtitle = ui.goalSubtitles[goal].orEmpty()
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 62.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .semantics {
                                role = Role.RadioButton
                                selected = active
                            }
                            .clickable { onUpdateStrengthConfig { it.copy(goal = goal) } }
                            .testTag("goal_chip_${goal.lowercase()}"),
                        shape = RoundedCornerShape(11.dp),
                        color = if (active) accent.soft else WodColors.Canvas,
                        border = BorderStroke(
                            if (active) 1.5.dp else 1.dp,
                            if (active) accent.border else WodColors.Line
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (active) accent.primary else WodColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitle.isNotEmpty()) {
                                Text(
                                    text = subtitle,
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    color = if (active) WodColors.InkMuted else WodColors.InkDim,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = WodColors.Line)
        Spacer(Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Text(t.level, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            InfoTipButton(
                contentDescription = "${t.level} ${ui.infoTitle}",
                onClick = { onShowTerm(TermId.DIFFICULTY) }
            )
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

    // Strength Session Options Card (every technical option has an inline contextual tooltip)
    WodCard(contentPadding = PaddingValues(0.dp)) {
        // Auto exercise count + optional manual slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(ui.autoCountLabel, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                        Text(
                            text = "$effectiveCount ${ui.movementsCount}",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = accent.primary
                        )
                        InfoTipButton(
                            contentDescription = "${ui.autoCountLabel} ${ui.infoTitle}",
                            onClick = { onShowTerm(TermId.AUTO_COUNT) }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.includeWarmup, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                    InfoTipButton(
                        contentDescription = "${t.includeWarmup} ${ui.infoTitle}",
                        onClick = { onShowTerm(TermId.WARMUP) }
                    )
                }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ui.supersetAccessories, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                    InfoTipButton(
                        contentDescription = "${ui.supersetAccessories} ${ui.infoTitle}",
                        onClick = { onShowTerm(TermId.SUPERSETS) }
                    )
                }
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
