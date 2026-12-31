package com.wodgen.ultimate.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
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
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.ExerciseAnimationThumbnail
import com.wodgen.ultimate.ui.components.ExercisePickerModal
import com.wodgen.ultimate.ui.components.PasteWorkoutModal
import com.wodgen.ultimate.ui.components.ThumbnailAnimationScope
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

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
