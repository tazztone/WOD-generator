package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.CritiqueFinding
import com.wodgen.ultimate.engine.CritiqueFix
import com.wodgen.ultimate.engine.CritiqueGrade
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.CritiqueSeverity
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

@Composable
fun CritiqueScreen(
    workout: Workout,
    critique: WorkoutCritique,
    options: CritiqueOptions,
    canUndo: Boolean,
    isSaved: Boolean,
    exerciseMap: Map<String, Exercise>,
    lang: String,
    onBack: () -> Unit,
    onToggleProfileCheck: () -> Unit,
    onApplyFix: (CritiqueFix) -> Unit,
    onApplyAllFixes: () -> Unit,
    onUndo: () -> Unit,
    onRunInPreview: () -> Unit,
    onToggleSave: () -> Unit,
    onEditCustom: () -> Unit
) {
    BackHandler { onBack() }

    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH

    val animatedScore by animateIntAsState(
        targetValue = critique.score,
        animationSpec = tween(420),
        label = "critiqueScore"
    )
    val animatedSweep by animateFloatAsState(
        targetValue = (critique.score.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(480),
        label = "critiqueSweep"
    )

    val scoreColor = when (critique.grade) {
        CritiqueGrade.DIALED_IN -> accent.primary
        CritiqueGrade.SOLID -> WodColors.Rest
        CritiqueGrade.NEEDS_WORK -> WodColors.Amber
        CritiqueGrade.HIGH_RISK -> WodColors.Coral
    }

    val criticals = critique.findings.filter { it.severity == CritiqueSeverity.CRITICAL }
    val warnings = critique.findings.filter { it.severity == CritiqueSeverity.WARNING }
    val suggestions = critique.findings.filter { it.severity == CritiqueSeverity.SUGGESTION }
    val strengths = critique.findings.filter { it.severity == CritiqueSeverity.STRENGTH }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Back + Title + Undo + Edit + Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WodButton(
                    onClick = onBack,
                    variant = WodButtonVariant.GHOST,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("critique_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(t.back, style = MaterialTheme.typography.titleMedium)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (canUndo) {
                        WodButton(
                            onClick = onUndo,
                            variant = WodButtonVariant.SECONDARY,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("critique_undo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(c.undoLastFix, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(
                        onClick = onEditCustom,
                        modifier = Modifier.testTag("critique_edit_custom_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = c.editCustom, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier.testTag("critique_save_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = c.saveBlueprint,
                            tint = if (isSaved) accent.primary else WodColors.InkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Hero Score Gauge Card
            WodCard(borderColor = scoreColor.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier.size(96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 9.dp.toPx()
                            val inset = stroke / 2f
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            val topLeft = Offset(inset, inset)
                            drawArc(
                                color = WodColors.PanelHover,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = scoreColor,
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$animatedScore",
                                fontFamily = DisplayFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 34.sp,
                                color = scoreColor
                            )
                            Text(
                                text = c.scoreOutOf100,
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = WodColors.InkDim
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = workout.title?.takeIf { it.isNotBlank() } ?: "${workout.template} · ${workout.timeCap}m",
                            fontFamily = MonoFont,
                            fontSize = 11.sp,
                            color = WodColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = LocalesCritique.gradeLabel(critique.grade, c),
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp,
                            color = WodColors.Ink
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val timeLabel = when {
                                !isStrength && workout.template == "AMRAP" ->
                                    "${c.perRoundLabel}: ${LocalesCritique.formatDuration(critique.metrics.estimatedWorkSeconds)}"
                                !isStrength && workout.template == "EMOM" && critique.metrics.perStationEmomSeconds.isNotEmpty() ->
                                    "${c.avgStationLabel}: ${critique.metrics.perStationEmomSeconds.average().toInt()}s"
                                else ->
                                    "${c.estTimeLabel}: ${LocalesCritique.formatDuration(critique.metrics.estimatedWorkSeconds)} / ${workout.timeCap}:00"
                            }
                            Text(
                                text = timeLabel,
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = WodColors.InkMuted
                            )
                        }
                    }
                }

                // Cap utilization bar
                Spacer(Modifier.height(12.dp))
                val utilFraction = (critique.metrics.capUtilizationPercent / 100f).coerceIn(0f, 1f)
                val barColor = when {
                    critique.metrics.capUtilizationPercent > 100 -> WodColors.Coral
                    critique.metrics.capUtilizationPercent > 90 -> WodColors.Amber
                    else -> scoreColor
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(c.capUtilizationLabel, style = MaterialTheme.typography.labelSmall, color = WodColors.InkDim)
                    Text("${critique.metrics.capUtilizationPercent}%", fontFamily = MonoFont, fontSize = 11.sp, color = barColor)
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(WodColors.Canvas)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(utilFraction)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barColor)
                    )
                }

                // EMOM per-station seconds breakdown
                if (!isStrength && workout.template == "EMOM" && critique.metrics.perStationEmomSeconds.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        critique.metrics.perStationEmomSeconds.forEachIndexed { idx, sec ->
                            val limit = if (workout.difficulty == "Beginner") 35 else 40
                            val chipColor = when {
                                sec > 52 -> WodColors.Coral
                                sec > limit -> WodColors.Amber
                                else -> accent.primary
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = chipColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, chipColor.copy(alpha = 0.4f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "M${idx + 1}: ${sec}s",
                                    fontFamily = MonoFont,
                                    fontSize = 11.sp,
                                    color = chipColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Profile Check Toggle Card (Design vs Personal Profile)
            WodCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.profileCheckLabel, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                        Text(c.profileCheckSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                    }
                    Spacer(Modifier.width(8.dp))
                    WodSwitch(
                        checked = options.checkEquipmentAndInjuries,
                        onCheckedChange = { onToggleProfileCheck() },
                        label = c.profileCheckLabel,
                        modifier = Modifier.testTag("critique_profile_toggle")
                    )
                }
            }

            // Apply All Fixes Banner
            if (critique.fixableCount >= 2) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.soft,
                    border = BorderStroke(1.dp, accent.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = String.format(c.applyAllFixesFmt, critique.fixableCount),
                                style = MaterialTheme.typography.titleMedium,
                                color = accent.primary
                            )
                            Text(
                                text = "${critique.criticalCount} ${c.sectionCritical.lowercase()} · ${critique.warningCount} ${c.sectionWarnings.lowercase()}",
                                fontFamily = MonoFont,
                                fontSize = 11.sp,
                                color = WodColors.InkMuted
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        WodButton(
                            onClick = onApplyAllFixes,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("critique_apply_all_button")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = String.format(c.applyAllFixesFmt, critique.fixableCount),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Biomechanics & Balance Telemetry Card
            WodCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(c.patternsTitle, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                    Text(
                        text = String.format(c.pushPullRatioFmt, critique.metrics.pushCount, critique.metrics.pullCount),
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = accent.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
                val patterns = listOf("Squat", "Hinge", "Push", "Pull", "Core", "Cardio")
                val totalMoves = maxOf(1, workout.exercises.size)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    patterns.forEach { pat ->
                        val count = critique.metrics.patternCounts[pat] ?: 0
                        if (count > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = ui.patternNames[pat] ?: pat,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WodColors.InkMuted,
                                    modifier = Modifier.width(68.dp),
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(WodColors.Canvas)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(count.toFloat() / totalMoves.toFloat())
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(accent.primary)
                                    )
                                }
                                Text(
                                    text = "$count",
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = WodColors.Ink
                                )
                            }
                        }
                    }
                }

                if (isStrength && critique.metrics.muscleSetCounts.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = WodColors.Line)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(c.muscleSetsTitle, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                        Text(
                            text = String.format(c.totalSetsFmt, critique.metrics.totalHardSets),
                            fontFamily = MonoFont,
                            fontSize = 11.sp,
                            color = accent.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    critique.metrics.muscleSetCounts.entries.sortedByDescending { it.value }.forEach { (muscle, sets) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = muscle.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.Ink
                            )
                            Text(
                                text = "$sets sets",
                                fontFamily = MonoFont,
                                fontSize = 11.sp,
                                color = if (sets > 16) WodColors.Coral else WodColors.InkMuted
                            )
                        }
                    }
                }

                if (!isStrength) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = WodColors.Line)
                    Spacer(Modifier.height(10.dp))
                    Text(c.clashTimelineTitle, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    Spacer(Modifier.height(6.dp))
                    if (critique.metrics.clashTransitions.isEmpty()) {
                        Text(c.noClashesLabel, style = MaterialTheme.typography.bodySmall, color = accent.primary)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            critique.metrics.clashTransitions.forEach { tr ->
                                val fromName = EngineUtils.getExerciseName(exerciseMap[tr.fromExerciseId], lang)
                                val toName = EngineUtils.getExerciseName(exerciseMap[tr.toExerciseId], lang)
                                val badge = buildList {
                                    tr.samePattern?.let { add(ui.patternNames[it] ?: it) }
                                    addAll(tr.sharedClashTags)
                                }.joinToString(", ")
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = WodColors.Canvas,
                                    border = BorderStroke(1.dp, WodColors.Amber.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$fromName -> $toName",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WodColors.Ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = badge,
                                            fontFamily = MonoFont,
                                            fontSize = 11.sp,
                                            color = WodColors.Amber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Findings Sections
            if (criticals.isNotEmpty()) {
                FindingSection(
                    title = c.sectionCritical,
                    findings = criticals,
                    tint = WodColors.Coral,
                    exerciseMap = exerciseMap,
                    lang = lang,
                    onApplyFix = onApplyFix
                )
            }
            if (warnings.isNotEmpty()) {
                FindingSection(
                    title = c.sectionWarnings,
                    findings = warnings,
                    tint = WodColors.Amber,
                    exerciseMap = exerciseMap,
                    lang = lang,
                    onApplyFix = onApplyFix
                )
            }
            if (suggestions.isNotEmpty()) {
                FindingSection(
                    title = c.sectionSuggestions,
                    findings = suggestions,
                    tint = WodColors.Rest,
                    exerciseMap = exerciseMap,
                    lang = lang,
                    onApplyFix = onApplyFix
                )
            }
            if (strengths.isNotEmpty()) {
                FindingSection(
                    title = c.sectionStrengths,
                    findings = strengths,
                    tint = accent.primary,
                    exerciseMap = exerciseMap,
                    lang = lang,
                    onApplyFix = onApplyFix
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        // Sticky Bottom Action Footer
        Surface(
            color = WodColors.Canvas.copy(alpha = 0.96f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalDivider(color = WodColors.Line)
                Row(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WodButton(
                        onClick = onEditCustom,
                        variant = WodButtonVariant.SECONDARY,
                        minHeight = 50.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("critique_footer_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(c.editCustom, style = MaterialTheme.typography.labelLarge)
                    }
                    WodButton(
                        onClick = onRunInPreview,
                        minHeight = 50.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("critique_run_preview_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = c.runInPreview,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FindingSection(
    title: String,
    findings: List<CritiqueFinding>,
    tint: Color,
    exerciseMap: Map<String, Exercise>,
    lang: String,
    onApplyFix: (CritiqueFix) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$title (${findings.size})",
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = tint
        )
        findings.forEach { finding ->
            val formatted = LocalesCritique.formatFinding(finding, exerciseMap, lang)
            val icon = when (finding.severity) {
                CritiqueSeverity.CRITICAL -> Icons.Default.Error
                CritiqueSeverity.WARNING -> Icons.Default.Warning
                CritiqueSeverity.SUGGESTION -> Icons.Default.Info
                CritiqueSeverity.STRENGTH -> Icons.Default.CheckCircle
            }
            WodCard(borderColor = tint.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatted.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = WodColors.Ink,
                                modifier = Modifier.weight(1f)
                            )
                            if (finding.deduction > 0) {
                                Text(
                                    text = "-${finding.deduction}",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = tint
                                )
                            }
                        }
                        Text(
                            text = formatted.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = WodColors.InkMuted
                        )
                        val fix = finding.fix
                        val fixLabel = formatted.fixLabel
                        if (fix != null && fixLabel != null) {
                            Spacer(Modifier.height(4.dp))
                            WodButton(
                                onClick = { onApplyFix(fix) },
                                variant = WodButtonVariant.SECONDARY,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("critique_fix_${finding.id}")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(fixLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
