package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.CritiqueFix
import com.wodgen.ultimate.engine.CritiqueGrade
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.CritiqueSeverity
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CritiqueScreen(
    workout: Workout,
    critique: WorkoutCritique,
    options: CritiqueOptions,
    canUndo: Boolean,
    isSaved: Boolean,
    exerciseMap: Map<String, Exercise>,
    gymProfiles: List<EquipmentProfile> = EquipmentProfile.builtInDefaults(),
    activeEquipmentProfileId: String? = null,
    lang: String,
    onBack: () -> Unit,
    onToggleProfileCheck: () -> Unit,
    onToggleRecoveryCheck: () -> Unit = {},
    onApplyEquipmentProfile: (String) -> Unit = {},
    onApplyFix: (CritiqueFix) -> Unit,
    onApplyAllFixes: () -> Unit,
    onUndo: () -> Unit,
    onRunInPreview: () -> Unit,
    onToggleSave: () -> Unit,
    onEditCustom: () -> Unit
) {
    BackHandler { onBack() }

    val t = Locales.get(lang)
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

    val heroCard: @Composable () -> Unit = {
        CritiqueScoreHeroCard(
            workout = workout,
            critique = critique,
            isStrength = isStrength,
            animatedScore = animatedScore,
            animatedSweep = animatedSweep,
            scoreColor = scoreColor,
            lang = lang
        )
    }

    val profileAndRecoveryCard: @Composable () -> Unit = {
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

            if (options.checkEquipmentAndInjuries && gymProfiles.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = c.switchGymProfileLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = WodColors.InkDim
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    gymProfiles.forEach { profile ->
                        val active = activeEquipmentProfileId == profile.id
                        val displayName = LocalesCritique.profileDisplayName(profile, c)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .semantics {
                                    role = Role.RadioButton
                                    selected = active
                                }
                                .clickable { onApplyEquipmentProfile(profile.id) }
                                .testTag("critique_gym_profile_${profile.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) accent.soft else WodColors.Canvas,
                            border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = displayName,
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

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = WodColors.Line)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(c.weeklyToggleLabel, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                    Text(c.weeklyToggleSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                }
                Spacer(Modifier.width(8.dp))
                WodSwitch(
                    checked = options.checkRecentHistory,
                    onCheckedChange = { onToggleRecoveryCheck() },
                    label = c.weeklyToggleLabel,
                    modifier = Modifier.testTag("critique_weekly_toggle")
                )
            }
        }
    }

    val biomechanicsCard: @Composable (Boolean) -> Unit = { isNarrow ->
        CritiqueBiomechanicsCard(
            workout = workout,
            critique = critique,
            isStrength = isStrength,
            isNarrow = isNarrow,
            exerciseMap = exerciseMap,
            lang = lang
        )
    }

    val weeklyLoadCard: @Composable () -> Unit = {
        WeeklyLoadTelemetryCard(
            summary = critique.metrics.weeklyLoad,
            lang = lang,
            modifier = Modifier.testTag("critique_weekly_load_card")
        )
    }

    val undoStrip: @Composable () -> Unit = {
        if (canUndo) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = WodColors.Panel,
                border = BorderStroke(1.dp, WodColors.LineStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = c.fixAppliedNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    WodButton(
                        onClick = onUndo,
                        variant = WodButtonVariant.SECONDARY,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("critique_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = c.undoLastFix,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    val applyAllBanner: @Composable (Boolean) -> Unit = { isNarrow ->
        if (critique.fixableCount >= 2) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accent.soft,
                border = BorderStroke(1.dp, accent.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isNarrow) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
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
                        WodButton(
                            onClick = onApplyAllFixes,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("critique_apply_all_button")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = c.fixAllShort,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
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
                                text = c.fixAllShort,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    val findingsColumn: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isTablet = maxWidth >= 720.dp
            val isNarrow = maxWidth < 380.dp

            Column(
                modifier = Modifier
                    .widthIn(max = if (isTablet) 1120.dp else 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top bar: Back + Edit + Save (kept clean for narrow locales)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WodButton(
                        onClick = onBack,
                        variant = WodButtonVariant.GHOST,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("critique_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(t.back, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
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

                if (isTablet) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("critique_tablet_layout"),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(0.44f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            heroCard()
                            profileAndRecoveryCard()
                            biomechanicsCard(false)
                            weeklyLoadCard()
                        }
                        Column(
                            modifier = Modifier.weight(0.56f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            undoStrip()
                            applyAllBanner(false)
                            findingsColumn()
                        }
                    }
                } else {
                    undoStrip()
                    heroCard()
                    profileAndRecoveryCard()
                    applyAllBanner(isNarrow)
                    biomechanicsCard(isNarrow)
                    weeklyLoadCard()
                    findingsColumn()
                }

                Spacer(Modifier.height(8.dp))
            }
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
                        .widthIn(max = 1120.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WodButton(
                        onClick = onEditCustom,
                        variant = WodButtonVariant.SECONDARY,
                        minHeight = 50.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("critique_footer_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = c.editCustom,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
