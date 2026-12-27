package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.animation.ExerciseAnimationCatalog
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToLong

@Composable
internal fun StrengthPreviewCard(
    workout: Workout,
    lang: String,
    unit: String,
    liftPRs: List<LiftPR>,
    t: AppLocale,
    ui: UiStrings,
    onSwapClick: (Int) -> Unit,
    onShowExerciseInfo: (Exercise) -> Unit,
    onStart: () -> Unit
) {
    val accent = LocalModeAccent.current
    val splitKey = workout.strengthSplit ?: workout.template
    val goalKey = workout.strengthGoal ?: workout.focus
    val splitLabel = ui.splitNames[splitKey] ?: splitKey
    val goalLabel = ui.goalNames[goalKey] ?: goalKey

    WodCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = ui.modeStrength.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent.primary
                )
            }
            Text(
                text = workout.difficulty,
                fontFamily = MonoFont,
                fontSize = 11.sp,
                color = WodColors.InkMuted
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = workout.title?.takeIf { it.isNotBlank() } ?: splitLabel,
            style = MaterialTheme.typography.displayLarge,
            color = WodColors.Ink
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = goalLabel,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = accent.primary
            )
            Text("·", color = WodColors.InkDim)
            Text(
                text = "${workout.timeCap} ${t.min}",
                fontFamily = MonoFont,
                fontSize = 13.sp,
                color = WodColors.InkMuted
            )
            Text("·", color = WodColors.InkDim)
            Text(
                text = "${workout.exercises.size} ${ui.movementsCount}",
                fontFamily = MonoFont,
                fontSize = 13.sp,
                color = WodColors.InkMuted
            )
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = WodColors.Line)

        workout.exercises.forEachIndexed { idx, item ->
            val displayName = EngineUtils.getExerciseName(item.exercise, lang)
            val roleLabel = item.role?.let { ui.roleNames[it] ?: it }
            val sets = item.sets ?: 3
            val repRange = item.repRange ?: item.reps.asDisplay()
            val restSec = item.restSeconds ?: 90
            val suggestedWeight = findPrWorkingWeightHint(displayName, item.exercise.name, unit, liftPRs)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSwapClick(idx) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Role + Superset badges row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.supersetGroup != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accent.soft,
                                    border = BorderStroke(1.dp, accent.border)
                                ) {
                                    Text(
                                        text = String.format(ui.supersetBadgeFmt, item.supersetGroup),
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = accent.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (roleLabel != null) {
                                Text(
                                    text = roleLabel.uppercase(),
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (item.role == "primary") accent.primary else WodColors.InkDim
                                )
                            }
                            if (item.rpeTarget != null) {
                                Text("·", color = WodColors.InkDim, fontSize = 10.sp)
                                Text(
                                    text = item.rpeTarget,
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    color = WodColors.InkMuted
                                )
                            }
                        }

                        // Exercise name + 3D anim indicator
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = WodColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (ExerciseAnimationCatalog.hasAnimation(item.exercise.id)) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = accent.soft,
                                    border = BorderStroke(1.dp, accent.border),
                                    modifier = Modifier.testTag("preview_anim_indicator_${item.exercise.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = ui.animDemoBadge,
                                        tint = accent.primary,
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                            .size(11.dp)
                                    )
                                }
                            }
                        }

                        // Prescription line: sets x reps, rest, optional suggested weight
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$sets × $repRange",
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = accent.primary
                            )
                            Text("·", color = WodColors.InkDim)
                            Text(
                                text = String.format(ui.restShortFmt, restSec),
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = WodColors.Rest
                            )
                            if (suggestedWeight != null) {
                                Text("·", color = WodColors.InkDim)
                                Text(
                                    text = "~${Calculator.formatPlateWeight(suggestedWeight)} $unit",
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = WodColors.InkMuted
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { onShowExerciseInfo(item.exercise) },
                            modifier = Modifier.testTag("preview_exercise_info_${item.exercise.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "$displayName ${ui.infoTitle}",
                                tint = WodColors.InkDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(ui.swap, style = MaterialTheme.typography.labelSmall, color = WodColors.InkDim)
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = ui.swap,
                            tint = WodColors.InkDim,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = WodColors.Line)
        }

        Spacer(Modifier.height(18.dp))
        WodButton(
            onClick = onStart,
            minHeight = 52.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("start_session_button")
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(ui.startSession, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

private fun findPrWorkingWeightHint(
    displayName: String,
    englishName: String,
    targetUnit: String,
    liftPRs: List<LiftPR>
): Double? {
    val pr = liftPRs.firstOrNull {
        it.lift.equals(displayName, ignoreCase = true) || it.lift.equals(englishName, ignoreCase = true)
    } ?: return null
    if (pr.estimated1RM <= 0) return null
    val base = if (pr.unit == targetUnit) {
        pr.estimated1RM.toDouble()
    } else {
        Calculator.convertWeight(pr.estimated1RM.toDouble(), pr.unit, targetUnit)
    }
    val step = if (targetUnit == "lbs") 5.0 else 2.5
    return (((base * 0.75) / step).roundToLong() * step).takeIf { it > 0.0 }
}
