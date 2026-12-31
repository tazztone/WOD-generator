package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.CritiqueUiStrings
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.engine.CritiqueGrade
import com.wodgen.ultimate.engine.LadderStrategy
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.engine.WorkoutAnalyzer
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

private val CUSTOM_WOD_FORMATS = listOf("AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")
private val DIFFICULTIES = listOf("Rx", "Scaled", "Beginner")

@Composable
internal fun WodCustomParams(
    draft: Workout,
    t: AppLocale,
    c: CritiqueUiStrings,
    isNarrow: Boolean,
    onUpdateDraft: ((Workout) -> Workout) -> Unit
) {
    val accent = LocalModeAccent.current

    Text(t.style, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CUSTOM_WOD_FORMATS.forEach { fmt ->
            val active = draft.template == fmt
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) accent.soft else WodColors.Canvas,
                border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onUpdateDraft { cur ->
                            val cap = when (fmt) {
                                "Tabata" -> cur.timeCap.coerceIn(4, 20)
                                "Death By" -> cur.timeCap.coerceIn(5, if (cur.isPartner) 20 else 15)
                                else -> cur.timeCap.coerceIn(4, 120)
                            }
                            val nextRounds = when (fmt) {
                                "RFT" -> cur.rounds?.coerceIn(2, 12) ?: 4
                                "EMOM", "Death By" -> cap
                                "Tabata" -> cap * 2
                                "Chipper" -> 1
                                "Ladder" -> WorkoutAnalyzer.parseLadderScheme(cur.ladderScheme)?.first ?: 3
                                else -> null
                            }
                            val scheme = if (fmt == "Ladder") (cur.ladderScheme ?: "21-15-9") else null
                            val adjustedMoves = cur.exercises.map { slot ->
                                when (fmt) {
                                    "Tabata" -> slot.copy(reps = RepValue.Label("Max"))
                                    "Death By" -> slot.copy(reps = RepValue.Label("1 + 1 every min"))
                                    "Ladder" -> if (ScalingEngine.usesFixedPrescription(slot.exercise)) slot
                                    else slot.copy(reps = RepValue.Label(scheme ?: "21-15-9"))
                                    else -> if (slot.reps is RepValue.Label && (slot.reps.text == "Max" || slot.reps.text.contains("every min") || slot.reps.text.contains("-"))) {
                                        val cfg = WorkoutConfig(duration = cap, difficulty = cur.difficulty, isPartner = cur.isPartner)
                                        slot.copy(reps = ScalingEngine.scale(slot.exercise, cfg, fmt))
                                    } else {
                                        slot
                                    }
                                }
                            }
                            cur.copy(
                                template = fmt,
                                timeCap = cap,
                                rounds = nextRounds,
                                ladderScheme = scheme,
                                exercises = adjustedMoves
                            )
                        }
                    }
                    .testTag("custom_format_${fmt.lowercase().replace(" ", "_")}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(
                        text = fmt,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) accent.primary else WodColors.InkMuted
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(12.dp))

    // Time Cap & Rounds row (stacks vertically on narrow phones when RFT shows both steppers)
    val timeCapStepper: @Composable (Modifier) -> Unit = { mod ->
        CompactNumberStepper(
            label = c.timeCapLabel,
            valueText = "${draft.timeCap} min",
            onDecrement = {
                onUpdateDraft { cur ->
                    val step = if (cur.template in setOf("Tabata", "Death By", "EMOM")) 1 else 5
                    val nextCap = maxOf(1, cur.timeCap - step)
                    cur.copy(
                        timeCap = nextCap,
                        rounds = when (cur.template) {
                            "EMOM", "Death By" -> nextCap
                            "Tabata" -> nextCap * 2
                            else -> cur.rounds
                        }
                    )
                }
            },
            onIncrement = {
                onUpdateDraft { cur ->
                    val step = if (cur.template in setOf("Tabata", "Death By", "EMOM")) 1 else 5
                    val nextCap = minOf(120, cur.timeCap + step)
                    cur.copy(
                        timeCap = nextCap,
                        rounds = when (cur.template) {
                            "EMOM", "Death By" -> nextCap
                            "Tabata" -> nextCap * 2
                            else -> cur.rounds
                        }
                    )
                }
            },
            modifier = mod,
            tagPrefix = "custom_timecap"
        )
    }

    val roundsStepper: @Composable (Modifier) -> Unit = { mod ->
        CompactNumberStepper(
            label = c.roundsLabel,
            valueText = "${draft.rounds ?: 4}",
            onDecrement = {
                onUpdateDraft { cur -> cur.copy(rounds = maxOf(1, (cur.rounds ?: 4) - 1)) }
            },
            onIncrement = {
                onUpdateDraft { cur -> cur.copy(rounds = minOf(20, (cur.rounds ?: 4) + 1)) }
            },
            modifier = mod,
            tagPrefix = "custom_rounds"
        )
    }

    if (isNarrow && draft.template == "RFT") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            timeCapStepper(Modifier.fillMaxWidth())
            roundsStepper(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            timeCapStepper(Modifier.weight(1f))
            if (draft.template == "RFT") {
                roundsStepper(Modifier.weight(1f))
            }
        }
    }

    if (draft.template == "Ladder") {
        Spacer(Modifier.height(10.dp))
        Text(c.ladderSchemeLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LadderStrategy.catalog.forEach { opt ->
                val active = draft.ladderScheme == opt.scheme
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) accent.soft else WodColors.Canvas,
                    border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onUpdateDraft { cur ->
                                cur.copy(
                                    ladderScheme = opt.scheme,
                                    rounds = opt.rounds,
                                    exercises = cur.exercises.map { slot ->
                                        if (ScalingEngine.usesFixedPrescription(slot.exercise)) slot
                                        else slot.copy(reps = RepValue.Label(opt.scheme))
                                    }
                                )
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(opt.scheme, fontFamily = MonoFont, fontSize = 12.sp, color = if (active) accent.primary else WodColors.InkMuted)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = draft.ladderScheme.orEmpty(),
            onValueChange = { raw ->
                val clipped = raw.take(28)
                val parsed = WorkoutAnalyzer.parseLadderScheme(clipped)
                onUpdateDraft { cur ->
                    cur.copy(
                        ladderScheme = clipped,
                        rounds = parsed?.first ?: cur.rounds,
                        exercises = cur.exercises.map { slot ->
                            if (ScalingEngine.usesFixedPrescription(slot.exercise)) slot
                            else slot.copy(reps = RepValue.Label(clipped.ifBlank { "21-15-9" }))
                        }
                    )
                }
            },
            placeholder = { Text(c.customSchemeHint, color = WodColors.InkDim) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.border,
                unfocusedBorderColor = WodColors.LineStrong,
                focusedTextColor = WodColors.Ink,
                unfocusedTextColor = WodColors.Ink,
                cursorColor = accent.primary,
                focusedContainerColor = WodColors.Canvas,
                unfocusedContainerColor = WodColors.Canvas
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_ladder_input")
        )
    }

    Spacer(Modifier.height(12.dp))

    // Difficulty Scale row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DIFFICULTIES.forEach { diff ->
            val active = draft.difficulty == diff
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) accent.soft else WodColors.Canvas,
                border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onUpdateDraft { it.copy(difficulty = diff) } }
                    .testTag("custom_diff_${diff.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = diff,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) accent.primary else WodColors.InkMuted
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Partner toggle
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(t.partnerMode, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
            if (draft.isPartner) {
                Text(
                    text = if (draft.template in WorkoutConfigConstants.INTERVAL_TEMPLATES) {
                        c.partnerIntervalNote
                    } else {
                        c.partnerContinuousNote
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WodColors.InkMuted
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        WodSwitch(
            checked = draft.isPartner,
            onCheckedChange = { enabled -> onUpdateDraft { it.copy(isPartner = enabled) } },
            label = t.partnerMode,
            modifier = Modifier.testTag("custom_partner_switch")
        )
    }
}

@Composable
internal fun StrengthCustomParams(
    draft: Workout,
    ui: UiStrings,
    c: CritiqueUiStrings,
    isNarrow: Boolean,
    onUpdateDraft: ((Workout) -> Workout) -> Unit
) {
    val split = draft.strengthSplit ?: draft.template
    val goal = draft.strengthGoal ?: draft.focus
    val splitSelector: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod) {
            Text(ui.splitLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Spacer(Modifier.height(6.dp))
            WodDropdown(
                selected = split,
                options = StrengthGenerator.SPLITS.map { it to (ui.splitNames[it] ?: it) },
                onSelect = { nextSplit ->
                    onUpdateDraft { it.copy(template = nextSplit, strengthSplit = nextSplit) }
                },
                modifier = Modifier.testTag("custom_strength_split_dropdown")
            )
        }
    }
    val goalSelector: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod) {
            Text(ui.goalLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Spacer(Modifier.height(6.dp))
            WodDropdown(
                selected = goal,
                options = StrengthGenerator.GOALS.map { it to (ui.goalNames[it] ?: it) },
                onSelect = { nextGoal ->
                    onUpdateDraft { it.copy(focus = nextGoal, strengthGoal = nextGoal) }
                },
                modifier = Modifier.testTag("custom_strength_goal_dropdown")
            )
        }
    }
    if (isNarrow) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            splitSelector(Modifier.fillMaxWidth())
            goalSelector(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            splitSelector(Modifier.weight(1f))
            goalSelector(Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(10.dp))
    CompactNumberStepper(
        label = c.timeCapLabel,
        valueText = "${draft.timeCap} min",
        onDecrement = { onUpdateDraft { it.copy(timeCap = maxOf(20, it.timeCap - 5)) } },
        onIncrement = { onUpdateDraft { it.copy(timeCap = minOf(90, it.timeCap + 5)) } },
        modifier = Modifier.fillMaxWidth(),
        tagPrefix = "custom_strength_duration"
    )
}

@Composable
internal fun CompactNumberStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = WodColors.InkMuted)
        Spacer(Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = WodColors.Canvas,
            border = BorderStroke(1.dp, WodColors.Line)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDecrement, modifier = Modifier.testTag("${tagPrefix}_dec")) {
                    Icon(Icons.Default.Remove, contentDescription = "-", tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = valueText,
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = WodColors.Ink,
                    maxLines = 1
                )
                IconButton(onClick = onIncrement, modifier = Modifier.testTag("${tagPrefix}_inc")) {
                    Icon(Icons.Default.Add, contentDescription = "+", tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun LiveCustomCritiqueDock(
    draft: Workout,
    critique: WorkoutCritique?,
    lang: String,
    onInspectCritique: () -> Unit,
    onPreviewAndStart: () -> Unit
) {
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val hasExercises = draft.exercises.isNotEmpty()
    val scoreColor = when (critique?.grade) {
        CritiqueGrade.DIALED_IN -> accent.primary
        CritiqueGrade.SOLID -> WodColors.Rest
        CritiqueGrade.NEEDS_WORK -> WodColors.Amber
        CritiqueGrade.HIGH_RISK -> WodColors.Coral
        null -> WodColors.InkMuted
    }

    Surface(
        color = WodColors.Canvas.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalDivider(color = WodColors.Line)
            Column(
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasExercises && critique != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = scoreColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${critique.score}/100",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = scoreColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = LocalesCritique.gradeLabel(critique.grade, c),
                                style = MaterialTheme.typography.labelMedium,
                                color = WodColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (critique.criticalCount > 0) {
                                Text(
                                    text = "${critique.criticalCount}!",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = WodColors.Coral
                                )
                            }
                            if (critique.warningCount > 0) {
                                Text(
                                    text = "${critique.warningCount}▲",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = WodColors.Amber
                                )
                            }
                            Text(
                                text = "${LocalesCritique.formatDuration(critique.metrics.estimatedWorkSeconds)} / ${draft.timeCap}m",
                                fontFamily = MonoFont,
                                fontSize = 11.sp,
                                color = WodColors.InkMuted
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WodButton(
                        onClick = onInspectCritique,
                        enabled = hasExercises,
                        variant = WodButtonVariant.SECONDARY,
                        minHeight = 50.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_inspect_critique_button")
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text(
                            text = c.inspectCritique,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    WodButton(
                        onClick = onPreviewAndStart,
                        enabled = hasExercises,
                        minHeight = 50.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_preview_start_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text(
                            text = c.previewAndStart,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
