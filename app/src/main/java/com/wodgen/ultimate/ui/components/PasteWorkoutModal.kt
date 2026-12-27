package com.wodgen.ultimate.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ParseConfidence
import com.wodgen.ultimate.engine.ParsedMovementLine
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.WorkoutTextParser
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

private const val SAMPLE_FRAN = "Fran\n21-15-9 Thrusters, Pull-ups"
private const val SAMPLE_EMOM = "EMOM 12: 15 KB Swings / 10 Burpees / 12 Box Jumps"
private const val SAMPLE_STRENGTH = "Upper Strength\n4x8 Bench Press (120s)\n4x8 Bent Over Row (90s)\nA1: 3x12 Dumbbell Shoulder Press\nA2: 3x12 Bicep Curls"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasteWorkoutModal(
    open: Boolean,
    allExercises: List<Exercise>,
    config: WorkoutConfig,
    hasExistingDraftMoves: Boolean,
    isExerciseSafe: (Exercise) -> Boolean,
    lang: String,
    onImport: (ParsedWorkoutDraft, Boolean) -> Unit,
    onShowExerciseInfo: (Exercise) -> Unit,
    onDismiss: () -> Unit
) {
    if (!open) return

    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val clipboard = LocalClipboardManager.current

    var rawText by remember { mutableStateOf("") }
    var appendMode by remember { mutableStateOf(false) }
    var overrides by remember { mutableStateOf<Map<String, Exercise>>(emptyMap()) }
    var skippedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickingLineId by remember { mutableStateOf<String?>(null) }

    val baseParsed = remember(rawText, allExercises, config) {
        WorkoutTextParser.parse(
            rawInput = rawText,
            allExercises = allExercises,
            defaultMode = TrainingMode.fromId(config.mode),
            defaultConfig = config
        )
    }

    val effectiveDraft = remember(baseParsed, overrides, skippedIds) {
        baseParsed.copy(
            lines = baseParsed.lines.map { line ->
                val overrideEx = overrides[line.id]
                val isSkipped = line.id in skippedIds
                line.copy(
                    matchedExercise = overrideEx ?: line.matchedExercise,
                    confidence = if (overrideEx != null) ParseConfidence.EXACT else line.confidence,
                    skipped = isSkipped
                )
            }
        )
    }

    if (pickingLineId != null) {
        ExercisePickerModal(
            open = true,
            allExercises = allExercises,
            mode = effectiveDraft.mode,
            config = config,
            isExerciseSafe = isExerciseSafe,
            existingIds = emptySet(),
            lang = lang,
            titleOverride = c.pickerTitle,
            onSelect = { chosen ->
                val lid = pickingLineId
                if (lid != null) {
                    overrides = overrides + (lid to chosen)
                    skippedIds = skippedIds - lid
                }
                pickingLineId = null
            },
            onShowExerciseInfo = onShowExerciseInfo,
            onDismiss = { pickingLineId = null }
        )
    }

    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = c.pasteModalTitle,
        subtitle = c.pasteModalSub,
        closeContentDescription = ui.close,
        scrollable = true
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Clipboard + Quick Samples bar
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.soft,
                    border = BorderStroke(1.dp, accent.border),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val clip = clipboard.getText()?.text.orEmpty()
                            if (clip.isNotBlank()) {
                                rawText = clip
                                overrides = emptyMap()
                                skippedIds = emptySet()
                            }
                        }
                        .testTag("paste_clipboard_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = c.pasteFromClipboard,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent.primary
                        )
                    }
                }

                listOf(
                    Triple("fran", c.pasteSampleCouplet, SAMPLE_FRAN),
                    Triple("emom", c.pasteSampleEmom, SAMPLE_EMOM),
                    Triple("strength", c.pasteSampleStrength, SAMPLE_STRENGTH)
                ).forEach { (id, label, sample) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WodColors.Canvas,
                        border = BorderStroke(1.dp, WodColors.LineStrong),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                rawText = sample
                                overrides = emptyMap()
                                skippedIds = emptySet()
                            }
                            .testTag("paste_sample_$id")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = WodColors.InkMuted
                            )
                        }
                    }
                }
            }

            // Multiline input box
            OutlinedTextField(
                value = rawText,
                onValueChange = { next ->
                    rawText = next
                    overrides = emptyMap()
                    skippedIds = emptySet()
                },
                placeholder = {
                    Text(
                        text = c.pasteInputHint,
                        color = WodColors.InkDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                minLines = 4,
                maxLines = 7,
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
                    .testTag("paste_workout_input")
            )

            // Live Parsed Preview
            if (effectiveDraft.lines.isNotEmpty()) {
                val activeCount = effectiveDraft.activeLines.size
                val matchedCount = effectiveDraft.matchedActiveCount
                val formatLabel = if (effectiveDraft.mode == TrainingMode.STRENGTH) {
                    "${ui.modeStrength} · ${ui.splitNames[effectiveDraft.template] ?: effectiveDraft.template}"
                } else {
                    effectiveDraft.ladderScheme?.let { "${effectiveDraft.template} ($it)" }
                        ?: effectiveDraft.rounds?.let { "${effectiveDraft.template} × $it" }
                        ?: effectiveDraft.template
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WodColors.Canvas,
                    border = BorderStroke(1.dp, accent.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_preview_summary")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = c.pastePreviewTitle.uppercase(),
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = accent.primary
                        )
                        Text(
                            text = String.format(
                                c.pasteDetectedFmt,
                                formatLabel,
                                effectiveDraft.timeCap,
                                matchedCount,
                                activeCount
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = WodColors.Ink
                        )
                        effectiveDraft.title?.let { detectedTitle ->
                            Text(
                                text = detectedTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                effectiveDraft.lines.forEach { line ->
                    ParsedLinePreviewCard(
                        line = line,
                        mode = effectiveDraft.mode,
                        lang = lang,
                        c = c,
                        onSelectSuggestion = { chosen ->
                            overrides = overrides + (line.id to chosen)
                            skippedIds = skippedIds - line.id
                        },
                        onOpenPicker = { pickingLineId = line.id },
                        onToggleSkip = {
                            skippedIds = if (line.id in skippedIds) skippedIds - line.id else skippedIds + line.id
                        }
                    )
                }
            } else if (rawText.isNotBlank()) {
                Text(
                    text = c.pasteNoMovesDetected,
                    style = MaterialTheme.typography.bodySmall,
                    color = WodColors.Coral
                )
            }

            // Replace vs Append selector (shown only when builder already has exercises)
            if (hasExistingDraftMoves) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(false to c.pasteReplaceDraft, true to c.pasteAppendDraft).forEach { (isAppend, label) ->
                        val active = appendMode == isAppend
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) accent.soft else WodColors.Canvas,
                            border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { appendMode = isAppend }
                                .testTag(if (isAppend) "paste_mode_append" else "paste_mode_replace")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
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

            WodButton(
                onClick = {
                    onImport(effectiveDraft, appendMode)
                    onDismiss()
                },
                enabled = effectiveDraft.matchedActiveCount > 0,
                minHeight = 50.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paste_import_confirm_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = c.pasteImportButton,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParsedLinePreviewCard(
    line: ParsedMovementLine,
    mode: TrainingMode,
    lang: String,
    c: com.wodgen.ultimate.data.CritiqueUiStrings,
    onSelectSuggestion: (Exercise) -> Unit,
    onOpenPicker: () -> Unit,
    onToggleSkip: () -> Unit
) {
    val accent = LocalModeAccent.current
    val matched = line.matchedExercise
    val borderColor = when {
        line.skipped -> WodColors.Line
        matched == null -> WodColors.CoralBorder
        line.confidence == ParseConfidence.FUZZY -> WodColors.Amber.copy(alpha = 0.5f)
        else -> accent.border
    }

    val rxText = when {
        mode == TrainingMode.STRENGTH && line.sets != null ->
            "${line.sets}×${line.repRange ?: "8-12"}" + (line.restSeconds?.let { " · ${it}s" } ?: "")
        line.reps != null -> ScalingEngine.formatReps(line.reps, matched)
        else -> null
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (line.skipped) WodColors.Panel.copy(alpha = 0.45f) else WodColors.Canvas,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paste_line_${line.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (line.isBuyIn) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = accent.soft,
                                border = BorderStroke(1.dp, accent.border)
                            ) {
                                Text(
                                    text = c.pasteBuyInBadge,
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = accent.primary,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (line.skipped) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = WodColors.PanelHover
                            ) {
                                Text(
                                    text = c.pasteSkippedBadge,
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = WodColors.InkMuted,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (!line.skipped && matched == null) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = WodColors.Coral,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = matched?.let { EngineUtils.getExerciseName(it, lang) } ?: line.rawText,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (line.skipped) WodColors.InkDim else if (matched != null) WodColors.Ink else WodColors.Coral,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (rxText != null) {
                            Text(
                                text = rxText,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = accent.primary
                            )
                        }
                        if (matched != null && line.rawText.lowercase() != matched.name.lowercase()) {
                            Text(
                                text = "← \"${line.rawText}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.InkDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (!line.skipped && (matched == null || line.confidence == ParseConfidence.FUZZY)) {
                if (matched == null) {
                    Text(
                        text = c.pasteUnmatchedHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted
                    )
                }
                if (line.suggestions.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        line.suggestions.take(3).forEach { sug ->
                            val isChosen = matched?.id == sug.id
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isChosen) accent.soft else WodColors.Panel,
                                border = BorderStroke(1.dp, if (isChosen) accent.border else WodColors.LineStrong),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSelectSuggestion(sug) }
                                    .testTag("paste_suggest_${line.id}_${sug.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = EngineUtils.getExerciseName(sug, lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isChosen) accent.primary else WodColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pick / Skip action strip (48dp touch targets)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = WodColors.Panel,
                    border = BorderStroke(1.dp, WodColors.LineStrong),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onOpenPicker)
                        .testTag("paste_pick_${line.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = WodColors.InkMuted, modifier = Modifier.size(15.dp))
                        Text(c.pastePick, style = MaterialTheme.typography.labelMedium, color = WodColors.Ink)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = WodColors.Panel,
                    border = BorderStroke(1.dp, WodColors.Line),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onToggleSkip)
                        .testTag("paste_skip_${line.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (line.skipped) c.pasteUnskip else c.pasteSkip,
                            style = MaterialTheme.typography.labelMedium,
                            color = WodColors.InkMuted
                        )
                    }
                }
            }
        }
    }
}
