package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.CritiqueGrade
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.LadderStrategy
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.engine.WorkoutAnalyzer
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.ExerciseAnimationThumbnail
import com.wodgen.ultimate.ui.components.ExercisePickerModal
import com.wodgen.ultimate.ui.components.PasteWorkoutModal
import com.wodgen.ultimate.ui.components.ThumbnailAnimationScope
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

private val CUSTOM_WOD_FORMATS = listOf("AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")
private val DIFFICULTIES = listOf("Rx", "Scaled", "Beginner")
private val STRENGTH_REP_CHIPS = listOf("3-5", "5-8", "6-10", "8-12", "10-15", "15-20", "45s")
private val STRENGTH_REST_CHIPS = listOf(45, 60, 90, 120, 180)
private val SUPERSET_OPTIONS = listOf(null, "A1", "A2", "B1", "B2", "C1", "C2")
private val DISTANCE_PRESETS = listOf("100m", "200m", "400m", "600m", "800m", "1000m")
private val CARRY_PRESETS = listOf("15m", "20m", "30m", "40m", "50m", "60m")
private val FEET_PRESETS = listOf("25ft", "50ft", "75ft", "100ft")
private val HOLD_PRESETS = listOf("15s", "20s", "30s", "45s", "60s")
private val CAL_PRESETS = listOf(10, 15, 20, 25, 30, 40, 50)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomBuilderContent(
    draft: Workout,
    config: WorkoutConfig,
    lang: String,
    allExercises: List<Exercise>,
    editingBlueprintId: String? = null,
    isExerciseSafe: (Exercise) -> Boolean,
    lastWorkout: Workout?,
    onUpdateDraft: ((Workout) -> Workout) -> Unit,
    onAddExercise: (Exercise, Boolean) -> Unit,
    onRemoveExercise: (Int) -> Unit,
    onClearBuyIn: () -> Unit,
    onMoveExercise: (Int, Int) -> Unit,
    onUpdateExercise: (Int, (WorkoutExercise) -> WorkoutExercise) -> Unit,
    onUpdateBuyInReps: (RepValue) -> Unit,
    onApplyStarter: (String) -> Unit,
    onCloneWorkout: (Workout) -> Unit,
    onClearDraft: () -> Unit,
    onImportParsedWorkout: (ParsedWorkoutDraft, Boolean) -> Unit = { _, _ -> },
    onSaveCustomExercise: ((Exercise) -> Unit)? = null,
    onDeleteCustomExercise: ((String) -> Unit)? = null,
    onSaveEditingBlueprintInPlace: () -> Unit = {},
    onSaveEditingBlueprintAsCopy: () -> Unit = {},
    onCancelBlueprintEditing: () -> Unit = {},
    onShowExerciseInfo: (Exercise) -> Unit
) {
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val mode = TrainingMode.fromId(draft.mode)
    val isStrength = mode == TrainingMode.STRENGTH

    var pickerOpen by remember { mutableStateOf(false) }
    var pickerForBuyIn by remember { mutableStateOf(false) }
    var pasteModalOpen by remember { mutableStateOf(false) }

    val existingIds = remember(draft.exercises, draft.buyIn) {
        buildSet {
            draft.exercises.forEach { add(it.exercise.id) }
            draft.buyIn?.exercise?.id?.let { add(it) }
        }
    }

    ExercisePickerModal(
        open = pickerOpen,
        allExercises = allExercises,
        mode = mode,
        config = config,
        isExerciseSafe = isExerciseSafe,
        existingIds = existingIds,
        lang = lang,
        titleOverride = if (pickerForBuyIn) c.addBuyIn else c.pickerTitle,
        onSelect = { ex -> onAddExercise(ex, pickerForBuyIn) },
        onShowExerciseInfo = onShowExerciseInfo,
        onSaveCustomExercise = onSaveCustomExercise,
        onDeleteCustomExercise = onDeleteCustomExercise,
        onDismiss = { pickerOpen = false }
    )

    PasteWorkoutModal(
        open = pasteModalOpen,
        allExercises = allExercises,
        config = config,
        hasExistingDraftMoves = draft.exercises.isNotEmpty(),
        isExerciseSafe = isExerciseSafe,
        lang = lang,
        onImport = onImportParsedWorkout,
        onShowExerciseInfo = onShowExerciseInfo,
        onDismiss = { pasteModalOpen = false }
    )

    // In-Place Blueprint Editing Banner
    if (editingBlueprintId != null) {
        val bpName = draft.title?.takeIf { it.isNotBlank() } ?: draft.template
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accent.soft,
            border = BorderStroke(1.dp, accent.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editing_blueprint_banner")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = String.format(c.editingBlueprintBannerFmt, bpName),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WodColors.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WodButton(
                        onClick = onSaveEditingBlueprintInPlace,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("blueprint_save_changes_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(c.saveBlueprintChanges, style = MaterialTheme.typography.labelLarge)
                    }
                    WodButton(
                        onClick = onSaveEditingBlueprintAsCopy,
                        variant = WodButtonVariant.SECONDARY,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("blueprint_save_copy_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(c.saveAsCopy, style = MaterialTheme.typography.labelLarge)
                    }
                    WodButton(
                        onClick = onCancelBlueprintEditing,
                        variant = WodButtonVariant.GHOST,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("blueprint_cancel_edit_button")
                    ) {
                        Text(c.cancelBlueprintEdit, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isTablet = maxWidth >= 720.dp
        val isNarrow = maxWidth < 380.dp

        val renderLeftPane: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header & Optional Title Card
                WodCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = c.customBuilderTitle,
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            color = WodColors.Ink
                        )
                        Text(
                            text = c.customBuilderSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = WodColors.InkMuted
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WodButton(
                                onClick = { pasteModalOpen = true },
                                variant = WodButtonVariant.SECONDARY,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("custom_paste_workout_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(c.pasteWorkoutButton, style = MaterialTheme.typography.labelMedium)
                            }
                            if (draft.exercises.isNotEmpty() || draft.buyIn != null) {
                                WodButton(
                                    onClick = onClearDraft,
                                    variant = WodButtonVariant.GHOST,
                                    minHeight = 48.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("custom_clear_draft_button")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(c.clearDraft, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = draft.title.orEmpty(),
                            onValueChange = { raw ->
                                val clipped = raw.take(WodStorage.MAX_TITLE_LEN)
                                onUpdateDraft { it.copy(title = clipped.ifBlank { null }) }
                            },
                            placeholder = { Text(c.workoutTitleHint, color = WodColors.InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                                .testTag("custom_title_input")
                        )
                    }
                }

                // Format / Split Parameters Card
                WodCard {
                    if (isStrength) {
                        StrengthCustomParams(draft = draft, ui = ui, c = c, isNarrow = isNarrow, onUpdateDraft = onUpdateDraft)
                    } else {
                        WodCustomParams(draft = draft, t = t, c = c, isNarrow = isNarrow, onUpdateDraft = onUpdateDraft)
                    }
                }

                // Optional Buy-In Card (WOD Continuous formats only, or visible if already attached)
                if (!isStrength && (draft.template !in WorkoutConfigConstants.INTERVAL_TEMPLATES || draft.buyIn != null)) {
                    val buyIn = draft.buyIn
                    WodCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ui.buyIn.uppercase(),
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = accent.primary
                            )
                            if (buyIn == null) {
                                WodButton(
                                    onClick = {
                                        pickerForBuyIn = true
                                        pickerOpen = true
                                    },
                                    variant = WodButtonVariant.SECONDARY,
                                    minHeight = 48.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("custom_add_buyin_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(c.addBuyIn, style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                IconButton(
                                    onClick = onClearBuyIn,
                                    modifier = Modifier.testTag("custom_remove_buyin_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = c.removeBuyIn, tint = WodColors.Coral, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (buyIn != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExerciseAnimationThumbnail(
                                    exerciseId = buyIn.exercise.id,
                                    size = 44.dp,
                                    cornerRadius = 8.dp,
                                    onClick = { onShowExerciseInfo(buyIn.exercise) },
                                    contentDescription = EngineUtils.getExerciseName(buyIn.exercise, lang)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = EngineUtils.getExerciseName(buyIn.exercise, lang),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WodColors.Ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ui.patternNames[buyIn.exercise.pattern] ?: buyIn.exercise.pattern} · ${ui.equipmentNames[buyIn.exercise.equipment] ?: buyIn.exercise.equipment}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WodColors.InkMuted
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            WodRepEditor(
                                exercise = buyIn.exercise,
                                reps = buyIn.reps,
                                template = "Chipper",
                                onChange = onUpdateBuyInReps
                            )
                        }
                    }
                }
            }
        }

        val renderRightPane: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (draft.exercises.isEmpty()) {
                    WodCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = c.emptyBuilderTitle,
                                fontFamily = DisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = WodColors.Ink
                            )
                            Text(
                                text = c.emptyBuilderHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.InkMuted
                            )
                            WodButton(
                                onClick = {
                                    pickerForBuyIn = false
                                    pickerOpen = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_add_first_movement_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(c.addMovement, style = MaterialTheme.typography.titleMedium)
                            }

                            WodButton(
                                onClick = { pasteModalOpen = true },
                                variant = WodButtonVariant.SECONDARY,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_empty_paste_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(c.pasteWorkoutButton, style = MaterialTheme.typography.labelLarge)
                            }

                            if (lastWorkout != null && lastWorkout.exercises.isNotEmpty()) {
                                WodButton(
                                    onClick = { onCloneWorkout(lastWorkout) },
                                    variant = WodButtonVariant.SECONDARY,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_clone_last_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(c.cloneCurrent, style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            HorizontalDivider(color = WodColors.Line)
                            Text(
                                text = c.starterLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = WodColors.InkMuted
                            )
                            val starters = if (isStrength) {
                                listOf("fullbody" to c.starterFullBody, "upper" to c.starterUpper, "lower" to c.starterLower)
                            } else {
                                listOf("couplet" to c.starterCouplet, "triplet" to c.starterTriplet, "emom" to c.starterEmom)
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                starters.forEach { (id, label) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = WodColors.Canvas,
                                        border = BorderStroke(1.dp, WodColors.LineStrong),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onApplyStarter(id) }
                                            .testTag("custom_starter_$id")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = WodColors.Ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    draft.exercises.forEachIndexed { index, slot ->
                        CustomMovementCard(
                            index = index,
                            total = draft.exercises.size,
                            slot = slot,
                            draft = draft,
                            isStrength = isStrength,
                            isNarrow = isNarrow,
                            lang = lang,
                            onMoveUp = { onMoveExercise(index, index - 1) },
                            onMoveDown = { onMoveExercise(index, index + 1) },
                            onRemove = { onRemoveExercise(index) },
                            onUpdate = { transform -> onUpdateExercise(index, transform) },
                            onShowInfo = { onShowExerciseInfo(slot.exercise) }
                        )
                    }

                    WodButton(
                        onClick = {
                            pickerForBuyIn = false
                            pickerOpen = true
                        },
                        variant = WodButtonVariant.SECONDARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_add_movement_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(c.addMovement, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        ThumbnailAnimationScope(
            paused = pickerOpen || pasteModalOpen || (draft.exercises.isEmpty() && draft.buyIn == null)
        ) {
            if (isTablet) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_builder_tablet_layout"),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(0.43f)) { renderLeftPane() }
                    Box(modifier = Modifier.weight(0.57f)) { renderRightPane() }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    renderLeftPane()
                    renderRightPane()
                }
            }
        }
    }
}

@Composable
private fun WodCustomParams(
    draft: Workout,
    t: com.wodgen.ultimate.data.AppLocale,
    c: com.wodgen.ultimate.data.CritiqueUiStrings,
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
private fun StrengthCustomParams(
    draft: Workout,
    ui: com.wodgen.ultimate.data.UiStrings,
    c: com.wodgen.ultimate.data.CritiqueUiStrings,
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
private fun CustomMovementCard(
    index: Int,
    total: Int,
    slot: WorkoutExercise,
    draft: Workout,
    isStrength: Boolean,
    isNarrow: Boolean,
    lang: String,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onUpdate: ((WorkoutExercise) -> WorkoutExercise) -> Unit,
    onShowInfo: () -> Unit
) {
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val ex = slot.exercise
    val name = EngineUtils.getExerciseName(ex, lang)

    WodCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExerciseAnimationThumbnail(
                exerciseId = ex.id,
                size = 44.dp,
                cornerRadius = 8.dp,
                onClick = onShowInfo,
                contentDescription = "$name ${ui.infoTitle}"
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = WodColors.Ink,
                    maxLines = if (isNarrow) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = ui.patternNames[ex.pattern] ?: ex.pattern,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = accent.primary
                    )
                    Text(
                        text = "· ${ui.equipmentNames[ex.equipment] ?: ex.equipment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!isNarrow) {
                if (index > 0) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.testTag("custom_move_up_$index")) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = c.moveUp, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    }
                }
                if (index < total - 1) {
                    IconButton(onClick = onMoveDown, modifier = Modifier.testTag("custom_move_down_$index")) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = c.moveDown, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = onRemove, modifier = Modifier.testTag("custom_remove_$index")) {
                    Icon(Icons.Default.Close, contentDescription = c.removeMove, tint = WodColors.Coral, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (isNarrow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (index > 0) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.testTag("custom_move_up_$index")) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = c.moveUp, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    }
                }
                if (index < total - 1) {
                    IconButton(onClick = onMoveDown, modifier = Modifier.testTag("custom_move_down_$index")) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = c.moveDown, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = onRemove, modifier = Modifier.testTag("custom_remove_$index")) {
                    Icon(Icons.Default.Close, contentDescription = c.removeMove, tint = WodColors.Coral, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Spacer(Modifier.height(10.dp))
        }

        if (isStrength) {
            StrengthSlotEditor(slot = slot, c = c, onUpdate = onUpdate)
        } else {
            when (draft.template) {
                "Tabata" -> Text(c.tabataLockedNote, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                "Death By" -> Text(c.deathByLockedNote, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                "Ladder" -> {
                    if (ScalingEngine.usesFixedPrescription(ex)) {
                        WodRepEditor(exercise = ex, reps = slot.reps, template = "RFT") { newReps ->
                            onUpdate { it.copy(reps = newReps) }
                        }
                    } else {
                        Text(
                            text = "${c.ladderSchemeLabel}: ${draft.ladderScheme ?: "21-15-9"}",
                            fontFamily = MonoFont,
                            fontSize = 12.sp,
                            color = accent.primary
                        )
                    }
                }
                else -> WodRepEditor(exercise = ex, reps = slot.reps, template = draft.template) { newReps ->
                    onUpdate { it.copy(reps = newReps) }
                }
            }
        }
    }
}

@Composable
private fun WodRepEditor(
    exercise: Exercise,
    reps: RepValue,
    template: String,
    onChange: (RepValue) -> Unit
) {
    val accent = LocalModeAccent.current
    val isCal = ScalingEngine.isCalorieMachine(exercise)
    val isRun = exercise.id in setOf("run", "shuttle_run")
    val isCarry = exercise.id in setOf("sled_drag", "sled_push", "farmers_walk", "bear_crawl")
    val isFeet = exercise.id == "hswalk"
    val isHold = reps is RepValue.Label && reps.text.endsWith("s")

    when {
        isRun -> PresetChipRow(DISTANCE_PRESETS, reps.asDisplay()) { onChange(RepValue.Label(it)) }
        isCarry -> PresetChipRow(CARRY_PRESETS, reps.asDisplay()) { onChange(RepValue.Label(it)) }
        isFeet -> PresetChipRow(FEET_PRESETS, reps.asDisplay()) { onChange(RepValue.Label(it)) }
        isHold -> PresetChipRow(HOLD_PRESETS, reps.asDisplay()) { onChange(RepValue.Label(it)) }
        isCal -> {
            val cur = (reps as? RepValue.Count)?.amount ?: 15
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CAL_PRESETS.forEach { cal ->
                    val active = cur == cal
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) accent.soft else WodColors.Canvas,
                        border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onChange(RepValue.Count(cal)) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text("$cal Cal", fontFamily = MonoFont, fontSize = 12.sp, color = if (active) accent.primary else WodColors.InkMuted)
                        }
                    }
                }
            }
        }
        else -> {
            val cur = (reps as? RepValue.Count)?.amount ?: 15
            val step = if (template == "Chipper" || cur >= 30) 5 else 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { onChange(RepValue.Count(maxOf(1, cur - step))) }
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "-$step", tint = WodColors.Ink, modifier = Modifier.size(18.dp))
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WodColors.Canvas,
                    border = BorderStroke(1.dp, accent.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(
                            text = "$cur reps",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = accent.primary
                        )
                    }
                }
                IconButton(
                    onClick = { onChange(RepValue.Count(minOf(300, cur + step))) }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "+$step", tint = WodColors.Ink, modifier = Modifier.size(18.dp))
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WodColors.Canvas,
                    border = BorderStroke(1.dp, WodColors.Line),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onChange(RepValue.Count(minOf(300, cur + 5))) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text("+5", fontFamily = MonoFont, fontSize = 12.sp, color = WodColors.InkMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun StrengthSlotEditor(
    slot: WorkoutExercise,
    c: com.wodgen.ultimate.data.CritiqueUiStrings,
    onUpdate: ((WorkoutExercise) -> WorkoutExercise) -> Unit
) {
    val accent = LocalModeAccent.current
    val sets = slot.sets ?: 3
    val repRange = slot.repRange ?: "8-12"
    val rest = slot.restSeconds ?: 90

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactNumberStepper(
                label = c.setsLabel,
                valueText = "$sets",
                onDecrement = {
                    val next = maxOf(1, sets - 1)
                    onUpdate { it.copy(sets = next, reps = RepValue.Label("$next × $repRange")) }
                },
                onIncrement = {
                    val next = minOf(12, sets + 1)
                    onUpdate { it.copy(sets = next, reps = RepValue.Label("$next × $repRange")) }
                },
                modifier = Modifier.weight(1f),
                tagPrefix = "str_sets_${slot.exercise.id}"
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(c.supersetLabel, style = MaterialTheme.typography.labelSmall, color = WodColors.InkMuted)
                Spacer(Modifier.height(4.dp))
                WodDropdown(
                    selected = slot.supersetGroup,
                    options = SUPERSET_OPTIONS.map { it to (it ?: c.supersetNone) },
                    onSelect = { group -> onUpdate { it.copy(supersetGroup = group) } }
                )
            }
        }

        // Rep range chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            STRENGTH_REP_CHIPS.forEach { chip ->
                val active = repRange == chip
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (active) accent.soft else WodColors.Canvas,
                    border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable {
                            onUpdate { it.copy(repRange = chip, reps = RepValue.Label("$sets × $chip")) }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(chip, fontFamily = MonoFont, fontSize = 12.sp, color = if (active) accent.primary else WodColors.InkMuted)
                    }
                }
            }
        }

        // Rest chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            STRENGTH_REST_CHIPS.forEach { sec ->
                val active = rest == sec
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (active) accent.soft else WodColors.Canvas,
                    border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onUpdate { it.copy(restSeconds = sec) } }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text("${c.restLabel} ${sec}s", fontFamily = MonoFont, fontSize = 11.sp, color = if (active) accent.primary else WodColors.InkMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChipRow(
    presets: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val accent = LocalModeAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { p ->
            val active = selected.equals(p, ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) accent.soft else WodColors.Canvas,
                border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(p) }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(p, fontFamily = MonoFont, fontSize = 12.sp, color = if (active) accent.primary else WodColors.InkMuted)
                }
            }
        }
    }
}

@Composable
private fun CompactNumberStepper(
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
