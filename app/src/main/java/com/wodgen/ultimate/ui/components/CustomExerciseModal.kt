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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.WodColors
import java.util.UUID

private val CUSTOM_PATTERNS = listOf("Squat", "Hinge", "Push", "Pull", "Core", "Cardio")
private val CUSTOM_EQUIPMENT = listOf(
    "Bodyweight", "Barbell", "Dumbbell", "Kettlebell", "PullupBar", "Rings", "Box", "JumpRope", "Machine"
)
private val CUSTOM_INTENSITIES = listOf("Low", "Medium", "High", "VeryHigh")
private val CUSTOM_ROLES = listOf("compound_primary", "compound_secondary", "accessory", "core")
private val CUSTOM_TAGS = listOf("shoulders", "overhead", "knees", "back", "grip", "legs", "core", "bench")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomExerciseModal(
    open: Boolean,
    editing: Exercise? = null,
    lang: String,
    onSave: (Exercise) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (!open) return

    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current

    var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var pattern by remember(editing?.id) { mutableStateOf(editing?.pattern ?: "Push") }
    var equipment by remember(editing?.id) { mutableStateOf(editing?.equipment ?: "Dumbbell") }
    var intensity by remember(editing?.id) { mutableStateOf(editing?.intensity ?: "Medium") }
    var includeWod by remember(editing?.id) { mutableStateOf(editing == null || "wod" in editing.modes) }
    var includeStrength by remember(editing?.id) { mutableStateOf(editing == null || "strength" in editing.modes) }
    var role by remember(editing?.id) { mutableStateOf(editing?.role ?: "accessory") }
    var selectedTags by remember(editing?.id) { mutableStateOf(editing?.tags?.toSet() ?: emptySet()) }

    val canSave = name.trim().isNotEmpty() && (includeWod || includeStrength)

    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = if (editing != null) c.editCustomExercise else c.newCustomExercise,
        closeContentDescription = ui.close,
        scrollable = true
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.exerciseNameLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(WodStorage.MAX_EXERCISE_NAME_LEN) },
                    placeholder = { Text(c.exerciseNameHint, color = WodColors.InkDim) },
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
                        .testTag("custom_ex_name_input")
                )
            }

            // Pattern
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.patternLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CUSTOM_PATTERNS.forEach { pat ->
                        val active = pattern == pat
                        SelectChip(
                            label = ui.patternNames[pat] ?: pat,
                            active = active,
                            onClick = { pattern = pat },
                            tag = "custom_ex_pattern_${pat.lowercase()}"
                        )
                    }
                }
            }

            // Equipment
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.equipmentLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CUSTOM_EQUIPMENT.forEach { eq ->
                        val active = equipment == eq
                        SelectChip(
                            label = ui.equipmentNames[eq] ?: eq,
                            active = active,
                            onClick = { equipment = eq },
                            tag = "custom_ex_equip_${eq.lowercase()}"
                        )
                    }
                }
            }

            // Intensity
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.intensityLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CUSTOM_INTENSITIES.forEach { lvl ->
                        SelectChip(
                            label = ui.intensityNames[lvl] ?: lvl,
                            active = intensity == lvl,
                            onClick = { intensity = lvl },
                            tag = "custom_ex_intensity_${lvl.lowercase()}"
                        )
                    }
                }
            }

            // Modes
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.modesLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectChip(
                        label = ui.modeWod,
                        active = includeWod,
                        onClick = { includeWod = !includeWod },
                        tag = "custom_ex_mode_wod",
                        modifier = Modifier.weight(1f)
                    )
                    SelectChip(
                        label = ui.modeStrength,
                        active = includeStrength,
                        onClick = { includeStrength = !includeStrength },
                        tag = "custom_ex_mode_strength",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Strength role (when strength mode enabled)
            if (includeStrength) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(c.roleLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CUSTOM_ROLES.forEach { r ->
                            val label = r.replace("_", " ").replaceFirstChar { it.uppercaseChar() }
                            SelectChip(
                                label = label,
                                active = role == r,
                                onClick = { role = r },
                                tag = "custom_ex_role_$r"
                            )
                        }
                    }
                }
            }

            // Joint & Fatigue Tags
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.tagsLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CUSTOM_TAGS.forEach { tag ->
                        val active = tag in selectedTags
                        SelectChip(
                            label = tag.replaceFirstChar { it.uppercaseChar() },
                            active = active,
                            onClick = {
                                selectedTags = if (active) selectedTags - tag else selectedTags + tag
                            },
                            tag = "custom_ex_tag_$tag"
                        )
                    }
                }
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (editing != null && editing.isCustom && onDelete != null) {
                    WodButton(
                        onClick = {
                            onDelete(editing.id)
                            onDismiss()
                        },
                        variant = WodButtonVariant.DANGER,
                        minHeight = 50.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("custom_ex_delete_button")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(c.deleteExerciseButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
                WodButton(
                    onClick = {
                        val modes = buildList {
                            if (includeWod) add("wod")
                            if (includeStrength) add("strength")
                        }
                        val nextExercise = Exercise(
                            id = editing?.id ?: "custom_ex_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            pattern = pattern,
                            equipment = equipment,
                            tags = selectedTags.toList(),
                            intensity = intensity,
                            modes = modes,
                            role = if (includeStrength) role else "compound",
                            muscles = WodStorage.defaultMusclesForPattern(pattern),
                            isCustom = true
                        )
                        onSave(nextExercise)
                        onDismiss()
                    },
                    enabled = canSave,
                    minHeight = 50.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_ex_save_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = c.saveExerciseButton,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.soft else WodColors.Canvas,
        border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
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
