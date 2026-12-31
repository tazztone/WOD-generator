package com.wodgen.ultimate.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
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
import com.wodgen.ultimate.data.CritiqueUiStrings
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.ui.components.ExerciseAnimationThumbnail
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

private val STRENGTH_REP_CHIPS = listOf("3-5", "5-8", "6-10", "8-12", "10-15", "15-20", "45s")
private val STRENGTH_REST_CHIPS = listOf(45, 60, 90, 120, 180)
private val SUPERSET_OPTIONS = listOf(null, "A1", "A2", "B1", "B2", "C1", "C2")
private val DISTANCE_PRESETS = listOf("100m", "200m", "400m", "600m", "800m", "1000m")
private val CARRY_PRESETS = listOf("15m", "20m", "30m", "40m", "50m", "60m")
private val FEET_PRESETS = listOf("25ft", "50ft", "75ft", "100ft")
private val HOLD_PRESETS = listOf("15s", "20s", "30s", "45s", "60s")
private val CAL_PRESETS = listOf(10, 15, 20, 25, 30, 40, 50)

@Composable
internal fun CustomMovementCard(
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
internal fun WodRepEditor(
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
internal fun StrengthSlotEditor(
    slot: WorkoutExercise,
    c: CritiqueUiStrings,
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
