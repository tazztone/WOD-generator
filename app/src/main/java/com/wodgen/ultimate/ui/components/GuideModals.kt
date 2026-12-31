package com.wodgen.ultimate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseGuideEntry
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.WorkoutGuide
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.ui.animation3d.GltfManifestRepository
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseDetailModal(
    exercise: Exercise?,
    guideEntry: ExerciseGuideEntry?,
    lang: String,
    onShowTerm: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    if (exercise == null) return
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
    val displayName = EngineUtils.getExerciseName(exercise, lang)
    val patternLabel = ui.patternNames[exercise.pattern] ?: exercise.pattern
    val equipLabel = ui.equipmentNames[exercise.equipment] ?: exercise.equipment
    val intensityLabel = ui.intensityNames[exercise.intensity] ?: exercise.intensity
    val intensityColor = when (exercise.intensity) {
        "VeryHigh" -> WodColors.Coral
        "High" -> WodColors.Amber
        else -> WodColors.InkMuted
    }
    val jointLoadLabels = listOf("shoulders", "knees", "back")
        .filter { it in exercise.tags }
        .mapNotNull { t.parts[it] }

    WodModal(
        open = true,
        onDismiss = onDismiss,
        title = displayName,
        subtitle = if (lang == "de" && exercise.name_de.isNotEmpty() && exercise.name_de != exercise.name) {
            exercise.name
        } else {
            null
        },
        closeContentDescription = ui.close,
        scrollable = true
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TappableTermBadge(
                text = patternLabel,
                contentDescription = "$patternLabel ${ui.infoTitle}",
                onClick = { onShowTerm(TermId.PATTERNS) },
                textColor = accent.primary,
                bgColor = accent.soft,
                borderColor = accent.border,
                modifier = Modifier.testTag("exercise_detail_pattern_tip")
            )
            GuideBadge(text = equipLabel, textColor = WodColors.Ink, bgColor = WodColors.Canvas, borderColor = WodColors.LineStrong)
            GuideBadge(
                text = intensityLabel,
                textColor = intensityColor,
                bgColor = if (exercise.intensity == "VeryHigh") WodColors.CoralSoft else WodColors.Canvas,
                borderColor = if (exercise.intensity == "VeryHigh") WodColors.CoralBorder else WodColors.Line
            )
            if ("skill" in exercise.tags) {
                TappableTermBadge(
                    text = ui.guideSkillBadge,
                    contentDescription = "${ui.guideSkillBadge} ${ui.infoTitle}",
                    onClick = { onShowTerm(TermId.SKILL) },
                    textColor = WodColors.Amber,
                    bgColor = WodColors.Amber.copy(alpha = 0.14f),
                    borderColor = WodColors.Amber.copy(alpha = 0.35f),
                    modifier = Modifier.testTag("exercise_detail_skill_tip")
                )
            }
            jointLoadLabels.forEach { joint ->
                JointLoadBadge(text = joint)
            }
        }

        val context = androidx.compose.ui.platform.LocalContext.current
        val animationClip by androidx.compose.runtime.produceState(
            initialValue = GltfManifestRepository.getClipIfCached(exercise.id),
            key1 = exercise.id
        ) {
            if (value == null) {
                value = GltfManifestRepository.getClipAsync(context, exercise.id)
            }
        }
        var activePhaseIndex by remember(exercise.id) { mutableIntStateOf(0) }
        var seekTargetT by remember(exercise.id) { mutableStateOf<Float?>(null) }
        var seekNonce by remember(exercise.id) { mutableIntStateOf(0) }

        val clip = animationClip
        if (clip != null) {
            Spacer(Modifier.height(10.dp))
            ExerciseAnimationStage(
                clip = clip,
                exerciseName = displayName,
                lang = lang,
                targetMuscles = exercise.muscles,
                seekTargetT = seekTargetT,
                seekNonce = seekNonce,
                onPhaseChanged = { activePhaseIndex = it }
            )
        }

        if (guideEntry != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = guideEntry.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = WodColors.Ink
            )

            if (guideEntry.cues.isNotEmpty()) {
                val activeCueIndex = animationClip?.phases?.getOrNull(activePhaseIndex)?.cueIndex
                val hasSeekableCues = animationClip != null && guideEntry.cues.indices.any { animationClip?.inspectTForCue(it) != null }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = WodColors.Line)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ui.guideFormCues,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent.primary
                    )
                    if (hasSeekableCues) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = WodColors.InkDim,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = ui.cueTapToJumpHint,
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = WodColors.InkDim
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    guideEntry.cues.forEachIndexed { idx, cue ->
                        val inspectT = animationClip?.inspectTForCue(idx)
                        val isActive = inspectT != null && activeCueIndex == idx
                        if (inspectT != null) {
                            val bgColor by animateColorAsState(
                                targetValue = if (isActive) accent.soft else WodColors.Canvas.copy(alpha = 0.55f),
                                animationSpec = tween(150),
                                label = "cue_bg_$idx"
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (isActive) accent.border else WodColors.Line,
                                animationSpec = tween(150),
                                label = "cue_border_$idx"
                            )
                            val textColor by animateColorAsState(
                                targetValue = if (isActive) WodColors.Ink else WodColors.InkMuted,
                                animationSpec = tween(150),
                                label = "cue_text_$idx"
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = bgColor,
                                border = BorderStroke(1.dp, borderColor),
                                onClick = {
                                    seekTargetT = inspectT
                                    seekNonce++
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .semantics { selected = isActive }
                                    .testTag("form_cue_item_$idx")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = (idx + 1).toString().padStart(2, '0'),
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isActive) accent.primary else accent.primary.copy(alpha = 0.65f)
                                    )
                                    Text(
                                        text = cue,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        tint = if (isActive) accent.primary else WodColors.InkDim.copy(alpha = 0.65f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = (idx + 1).toString().padStart(2, '0'),
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = accent.primary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                                Text(
                                    text = cue,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WodColors.InkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StyleInfoModal(
    styleId: String?,
    lang: String,
    onDismiss: () -> Unit,
    onOpenStylesGuide: () -> Unit
) {
    if (styleId == null) return
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
    val guide = WorkoutGuide.get(lang)
    val styleItem = guide.styleById(styleId)

    WodModal(
        open = true,
        onDismiss = onDismiss,
        title = styleItem?.title ?: t.style,
        subtitle = styleItem?.badge,
        closeContentDescription = ui.close,
        scrollable = true
    ) {
        if (styleItem != null) {
            Text(
                text = styleItem.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = WodColors.Ink
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = WodColors.Canvas,
                border = BorderStroke(1.dp, WodColors.Line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = ui.guideHowItWorks,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent.primary
                    )
                    Text(
                        text = styleItem.howItWorks,
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted
                    )
                }
            }
        } else {
            Text(
                text = guide.randomSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = WodColors.Ink
            )
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                guide.styles.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WodColors.Canvas,
                        border = BorderStroke(1.dp, WodColors.Line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WodColors.Ink
                                )
                                Text(
                                    text = item.badge,
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    color = accent.primary
                                )
                            }
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.InkMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        WodButton(
            onClick = {
                onDismiss()
                onOpenStylesGuide()
            },
            variant = WodButtonVariant.SECONDARY,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_all_styles_guide_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(ui.guideOpenAllStyles, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun GuideBadge(
    text: String,
    textColor: Color,
    bgColor: Color,
    borderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun JointLoadBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = WodColors.CoralSoft.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, WodColors.CoralBorder.copy(alpha = 0.55f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = WodColors.Coral.copy(alpha = 0.85f),
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = text,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = WodColors.Coral.copy(alpha = 0.9f)
            )
        }
    }
}
