package com.wodgen.ultimate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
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
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

private val PICKER_PATTERNS = listOf("All", "Squat", "Hinge", "Push", "Pull", "Core", "Cardio")

@Composable
fun ExercisePickerModal(
    open: Boolean,
    allExercises: List<Exercise>,
    mode: TrainingMode,
    config: WorkoutConfig,
    isExerciseSafe: (Exercise) -> Boolean,
    existingIds: Set<String>,
    lang: String,
    titleOverride: String? = null,
    onSelect: (Exercise) -> Unit,
    onShowExerciseInfo: (Exercise) -> Unit,
    onSaveCustomExercise: ((Exercise) -> Unit)? = null,
    onDeleteCustomExercise: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (!open) return
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current

    var query by remember { mutableStateOf("") }
    var selectedPattern by remember { mutableStateOf("All") }
    var safeOnly by remember { mutableStateOf(true) }
    var customModalOpen by remember { mutableStateOf(false) }
    var editingCustom by remember { mutableStateOf<Exercise?>(null) }

    if (customModalOpen && onSaveCustomExercise != null) {
        CustomExerciseModal(
            open = true,
            editing = editingCustom,
            lang = lang,
            onSave = { created ->
                onSaveCustomExercise(created)
                if (editingCustom == null) {
                    onSelect(created)
                    onDismiss()
                }
            },
            onDelete = onDeleteCustomExercise,
            onDismiss = {
                customModalOpen = false
                editingCustom = null
            }
        )
    }

    val filtered = remember(allExercises, query, selectedPattern, safeOnly, mode, config, existingIds, lang) {
        val q = query.trim().lowercase()
        allExercises.filter { ex ->
            if (safeOnly) {
                if (!isExerciseSafe(ex)) return@filter false
                if (mode == TrainingMode.STRENGTH && StrengthGenerator.isMetconDrill(ex)) return@filter false
            }
            if (selectedPattern != "All" && ex.pattern != selectedPattern) return@filter false
            if (q.isNotEmpty()) {
                val locName = EngineUtils.getExerciseName(ex, lang).lowercase()
                val eqName = (ui.equipmentNames[ex.equipment] ?: ex.equipment).lowercase()
                val patName = (ui.patternNames[ex.pattern] ?: ex.pattern).lowercase()
                val hit = locName.contains(q) || ex.name.lowercase().contains(q) ||
                    eqName.contains(q) || patName.contains(q) ||
                    ex.muscles.any { it.contains(q) }
                if (!hit) return@filter false
            }
            true
        }.sortedWith(
            compareBy<Exercise> { it.id in existingIds }
                .thenBy { EngineUtils.getExerciseName(it, lang) }
        )
    }

    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = titleOverride ?: c.pickerTitle,
        subtitle = c.pickerSub,
        closeContentDescription = ui.close,
        scrollable = false
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(ui.guideSearchHint, color = WodColors.InkDim) },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = ui.close, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                    }
                }
            },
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
                .testTag("picker_search_input")
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PICKER_PATTERNS.forEach { pat ->
                val active = selectedPattern == pat
                val label = if (pat == "All") c.allPatterns else (ui.patternNames[pat] ?: pat)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) accent.soft else WodColors.Canvas,
                    border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedPattern = pat }
                        .testTag("picker_pattern_${pat.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) accent.primary else WodColors.InkMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = c.safeOnlyToggle,
                style = MaterialTheme.typography.bodySmall,
                color = WodColors.InkMuted,
                modifier = Modifier.weight(1f)
            )
            WodSwitch(
                checked = safeOnly,
                onCheckedChange = { safeOnly = it },
                label = c.safeOnlyToggle,
                modifier = Modifier.testTag("picker_safe_only_switch")
            )
        }

        if (onSaveCustomExercise != null) {
            Spacer(Modifier.height(8.dp))
            WodButton(
                onClick = {
                    editingCustom = null
                    customModalOpen = true
                },
                variant = WodButtonVariant.SECONDARY,
                minHeight = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("picker_new_custom_exercise_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(c.newCustomExercise, style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Text(
                text = ui.guideNoExerciseMatch,
                style = MaterialTheme.typography.bodyMedium,
                color = WodColors.InkMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            )
        } else {
            val listState = rememberLazyListState()
            ThumbnailAnimationScope(isScrolling = listState.isScrollInProgress) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                items(items = filtered, key = { it.id }) { ex ->
                    val name = EngineUtils.getExerciseName(ex, lang)
                    val safe = isExerciseSafe(ex)
                    val alreadyIn = ex.id in existingIds
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WodColors.Canvas,
                        border = BorderStroke(1.dp, if (!safe) WodColors.CoralBorder else WodColors.Line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(ex)
                                onDismiss()
                            }
                            .testTag("picker_exercise_${ex.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExerciseAnimationThumbnail(
                                exerciseId = ex.id,
                                size = 44.dp,
                                cornerRadius = 8.dp,
                                onClick = { onShowExerciseInfo(ex) },
                                contentDescription = "$name ${ui.infoTitle}"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (alreadyIn) WodColors.InkMuted else WodColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ex.isCustom) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = accent.soft,
                                            border = BorderStroke(1.dp, accent.border)
                                        ) {
                                            Text(
                                                text = c.customExerciseBadge,
                                                fontFamily = MonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = accent.primary,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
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
                                    if (!safe) {
                                        Text(
                                            text = "· !",
                                            fontFamily = MonoFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = WodColors.Coral
                                        )
                                    }
                                }
                            }
                            if (ex.isCustom && onSaveCustomExercise != null) {
                                IconButton(
                                    onClick = {
                                        editingCustom = ex
                                        customModalOpen = true
                                    },
                                    modifier = Modifier.testTag("picker_edit_custom_${ex.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = c.editCustomExercise,
                                        tint = WodColors.InkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = c.addMovement,
                                tint = accent.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            }
        }
    }
}
