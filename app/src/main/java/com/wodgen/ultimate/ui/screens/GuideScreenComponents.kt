package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.ui.components.ExerciseAnimationThumbnail
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

@Composable
internal fun CompactSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearDescription: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WodColors.Panel,
        border = BorderStroke(1.dp, if (isFocused) accent.border else WodColors.LineStrong),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = if (value.isNotEmpty()) 2.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = if (isFocused) accent.primary else WodColors.InkMuted,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WodColors.InkDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = WodColors.Ink),
                    cursorBrush = SolidColor(accent.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = clearDescription,
                        tint = WodColors.InkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun FilterChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (selected) accent.soft else WodColors.Canvas,
            border = BorderStroke(1.dp, if (selected) accent.border else WodColors.Line)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent.primary else WodColors.InkMuted,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
internal fun ActiveFilterPill(
    label: String,
    onClear: () -> Unit
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClear)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = accent.soft,
            border = BorderStroke(1.dp, accent.border)
        ) {
            Row(
                modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.primary,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
internal fun CompactResetPill(
    label: String,
    onClick: () -> Unit
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent.primary,
            maxLines = 1
        )
    }
}

@Composable
internal fun ExerciseCatalogCard(
    exercise: Exercise,
    summary: String,
    lang: String,
    onClick: () -> Unit,
    onEditCustom: (() -> Unit)? = null
) {
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val patternLabel = ui.patternNames[exercise.pattern] ?: exercise.pattern
    val equipLabel = ui.equipmentNames[exercise.equipment] ?: exercise.equipment
    val intensityLabel = ui.intensityNames[exercise.intensity] ?: exercise.intensity

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WodColors.Panel,
        border = BorderStroke(1.dp, if (exercise.isCustom) accent.border else WodColors.Line),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("guide_exercise_${exercise.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExerciseAnimationThumbnail(
                exerciseId = exercise.id,
                size = 66.dp,
                cornerRadius = 11.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = EngineUtils.getExerciseName(exercise, lang),
                        style = MaterialTheme.typography.titleMedium,
                        color = WodColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (exercise.isCustom) {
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
                    if ("skill" in exercise.tags) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = WodColors.Amber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, WodColors.Amber.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = ui.guideSkillBadge.uppercase(),
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = WodColors.Amber,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = WodColors.InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$patternLabel · $equipLabel",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = WodColors.InkDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text("·", color = WodColors.InkDim, fontSize = 11.sp)
                    Text(
                        text = intensityLabel,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = when (exercise.intensity) {
                            "VeryHigh" -> WodColors.Coral
                            "High" -> WodColors.Amber
                            else -> WodColors.InkDim
                        },
                        maxLines = 1
                    )
                }
            }

            if (onEditCustom != null) {
                IconButton(
                    onClick = onEditCustom,
                    modifier = Modifier.testTag("guide_edit_custom_${exercise.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = c.editCustomExercise,
                        tint = accent.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = ui.guideExerciseInfoLabel,
                    tint = WodColors.InkDim,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
