package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val LIFT_OPTIONS = listOf(
    "Back Squat", "Front Squat", "Deadlift", "Bench Press",
    "Strict Press", "Push Press", "Power Clean", "Snatch"
)

private fun formatPrDate(iso: String): String {
    if (iso.isBlank()) return ""
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(iso.take(19)) ?: return ""
        SimpleDateFormat.getDateInstance(SimpleDateFormat.SHORT).format(date)
    }.getOrDefault("")
}

@Composable
fun OneRepMaxScreen(
    lang: String,
    unit: String,
    liftPRs: List<LiftPR>,
    onSavePR: (lift: String, weight: Double, reps: Int, unit: String, estimated1RM: Int) -> Unit,
    onDeletePR: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    var weightText by rememberSaveable { mutableStateOf("") }
    var repsText by rememberSaveable { mutableStateOf("") }
    var liftName by rememberSaveable { mutableStateOf("Back Squat") }
    var plateTargetText by rememberSaveable { mutableStateOf("") }
    var lastUnit by rememberSaveable { mutableStateOf(unit) }
    var useWomensBar by rememberSaveable { mutableStateOf(false) }
    var pendingDeletePr by remember { mutableStateOf<LiftPR?>(null) }

    LaunchedEffect(unit) {
        if (unit != lastUnit) {
            Calculator.parseDecimal(weightText)?.takeIf { it > 0.0 }?.let { w ->
                weightText = Calculator.formatPlateWeight(Calculator.convertWeight(w, lastUnit, unit))
            }
            Calculator.parseDecimal(plateTargetText)?.takeIf { it > 0.0 }?.let { target ->
                plateTargetText = Calculator.formatPlateWeight(Calculator.convertWeight(target, lastUnit, unit))
            }
            lastUnit = unit
        }
    }

    val oneRepMax = remember(weightText, repsText) {
        val w = Calculator.parseDecimal(weightText) ?: 0.0
        val r = Calculator.parseDecimal(repsText)
            ?.takeIf { it >= 1.0 }
            ?.roundToInt()
            ?.coerceIn(1, Calculator.MAX_REPS_INPUT.toInt())
            ?.toDouble()
            ?: 0.0
        Calculator.calculateOneRepMax(w, r)
    }

    val percentages = remember(oneRepMax) { Calculator.calculatePercentages(oneRepMax) }
    val otherUnit = if (unit == "kg") "lbs" else "kg"
    val converted = remember(oneRepMax, unit, otherUnit) {
        if (oneRepMax > 0) Calculator.convertWeight(oneRepMax.toDouble(), unit, otherUnit) else 0.0
    }

    val selectedBarWeight = when {
        unit == "lbs" && useWomensBar -> 35.0
        unit == "lbs" -> 45.0
        useWomensBar -> 15.0
        else -> 20.0
    }
    val effectiveTarget = Calculator.parseDecimal(plateTargetText) ?: oneRepMax.toDouble()
    val plateBreakdown = remember(effectiveTarget, unit, selectedBarWeight) {
        Calculator.calculateBarbellPlates(effectiveTarget, unit, customBarWeight = selectedBarWeight)
    }

    pendingDeletePr?.let { pr ->
        WodModal(
            open = true,
            onDismiss = { pendingDeletePr = null },
            title = ui.deleteConfirmTitle,
            subtitle = "${ui.liftNames[pr.lift] ?: pr.lift} · ${pr.estimated1RM} ${pr.unit}",
            closeContentDescription = ui.close
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WodButton(
                    onClick = {
                        onDeletePR(pr.id)
                        pendingDeletePr = null
                    },
                    variant = WodButtonVariant.DANGER,
                    minHeight = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(ui.delete)
                }
                WodButton(
                    onClick = { pendingDeletePr = null },
                    variant = WodButtonVariant.GHOST,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t.cancel)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t.calculator, style = MaterialTheme.typography.displayMedium, color = WodColors.Ink)
                Text(ui.calcSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
            }

            // Weight & Reps Inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WodCard(modifier = Modifier.weight(1f)) {
                    Text("${t.weight} ($unit)", style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        placeholder = { Text("0", fontFamily = MonoFont, fontSize = 26.sp, color = WodColors.InkDim) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = WodColors.Volt
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WodColors.VoltBorder,
                            unfocusedBorderColor = WodColors.Line,
                            focusedContainerColor = WodColors.Canvas,
                            unfocusedContainerColor = WodColors.Canvas,
                            cursorColor = WodColors.Volt
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weight_input")
                    )
                }
                WodCard(modifier = Modifier.weight(1f)) {
                    Text(t.reps, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it },
                        placeholder = { Text("0", fontFamily = MonoFont, fontSize = 26.sp, color = WodColors.InkDim) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = WodColors.Volt
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WodColors.VoltBorder,
                            unfocusedBorderColor = WodColors.Line,
                            focusedContainerColor = WodColors.Canvas,
                            unfocusedContainerColor = WodColors.Canvas,
                            cursorColor = WodColors.Volt
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reps_input")
                    )
                }
            }

            // Estimated 1RM Result Card
            if (oneRepMax > 0) {
                WodCard(
                    containerColor = WodColors.VoltSoft,
                    borderColor = WodColors.VoltBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(t.estimated1RM, style = MaterialTheme.typography.labelMedium, color = WodColors.Volt)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "$oneRepMax",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 54.sp,
                                    color = WodColors.Ink,
                                    lineHeight = 56.sp
                                )
                                Text(
                                    text = unit,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = WodColors.Volt,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = WodColors.InkMuted, modifier = Modifier.size(14.dp))
                            Text(
                                text = "$converted $otherUnit",
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = WodColors.InkMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = WodColors.VoltBorder.copy(alpha = 0.5f))
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WodDropdown(
                            selected = liftName,
                            options = LIFT_OPTIONS.map { it to (ui.liftNames[it] ?: it) },
                            onSelect = { liftName = it },
                            modifier = Modifier.weight(1f)
                        )
                        WodButton(
                            onClick = {
                                val w = Calculator.parseDecimal(weightText) ?: return@WodButton
                                val r = Calculator.parseDecimal(repsText)
                                    ?.takeIf { it > 0.0 }
                                    ?.roundToInt()
                                    ?.coerceIn(1, Calculator.MAX_REPS_INPUT.toInt())
                                    ?: return@WodButton
                                onSavePR(liftName, w.coerceIn(0.0, Calculator.MAX_WEIGHT_INPUT), r, unit, oneRepMax)
                            },
                            modifier = Modifier.testTag("log_pr_button")
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(ui.logPr)
                        }
                    }
                }
            }

            // Olympic Barbell Plate Loader
            WodCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ui.plateLoader,
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = WodColors.Ink
                        )
                        Text(
                            text = String.format(ui.standardBarSide, Calculator.formatPlateWeight(plateBreakdown.barWeight), unit),
                            style = MaterialTheme.typography.bodySmall,
                            color = WodColors.InkMuted
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (plateTargetText.isNotBlank()) {
                        IconButton(
                            onClick = { plateTargetText = "" },
                            modifier = Modifier.testTag("reset_plate_target_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = ui.resetTarget,
                                tint = WodColors.InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = plateTargetText,
                        onValueChange = { plateTargetText = it },
                        placeholder = {
                            Text(
                                text = if (oneRepMax > 0) oneRepMax.toString() else ui.targetPlaceholder,
                                fontFamily = MonoFont,
                                fontSize = 14.sp,
                                color = WodColors.InkDim
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            color = WodColors.Ink,
                            textAlign = TextAlign.End
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WodColors.VoltBorder,
                            unfocusedBorderColor = WodColors.Line,
                            focusedContainerColor = WodColors.Canvas,
                            unfocusedContainerColor = WodColors.Canvas,
                            cursorColor = WodColors.Volt
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .width(112.dp)
                            .testTag("plate_target_input")
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val mensBar = if (unit == "lbs") "45 $unit" else "20 $unit"
                    val womensBar = if (unit == "lbs") "35 $unit" else "15 $unit"
                    listOf(false to mensBar, true to womensBar).forEach { (isWomens, label) ->
                        val active = useWomensBar == isWomens
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) WodColors.VoltSoft else WodColors.Canvas,
                            border = BorderStroke(1.dp, if (active) WodColors.VoltBorder else WodColors.Line),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { useWomensBar = isWomens }
                                .testTag(if (isWomens) "bar_weight_womens" else "bar_weight_mens")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (active) WodColors.Volt else WodColors.InkMuted
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (effectiveTarget > plateBreakdown.barWeight && plateBreakdown.perSide.isNotEmpty()) {
                    plateBreakdown.perSide.chunked(3).forEachIndexed { rowIdx, plates ->
                        if (rowIdx > 0) Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            plates.forEach { p ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = WodColors.Canvas,
                                    border = BorderStroke(1.dp, WodColors.Line)
                                ) {
                                    Text(
                                        text = "${p.count}× ${Calculator.formatPlateWeight(p.weight)} $unit",
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = WodColors.Ink,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = buildString {
                            append("${ui.loadedTotal}: ${Calculator.formatPlateWeight(plateBreakdown.totalLoaded)} $unit")
                            if (plateBreakdown.remainder > 0.0) {
                                append(" · ${Calculator.formatPlateWeight(plateBreakdown.remainder)} $unit ${ui.remainderLabel}")
                            }
                        },
                        fontFamily = MonoFont,
                        fontSize = 12.sp,
                        color = WodColors.InkMuted
                    )
                } else {
                    Text(
                        text = String.format(ui.enterTargetHint, Calculator.formatPlateWeight(plateBreakdown.barWeight), unit),
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkDim
                    )
                }
            }

            // Percentage grid
            if (oneRepMax > 0) {
                WodCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t.percentages, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = WodColors.Ink)
                        Text(ui.tapToLoadPlates, style = MaterialTheme.typography.bodySmall, color = WodColors.InkDim)
                    }
                    Spacer(Modifier.height(12.dp))
                    percentages.chunked(4).forEachIndexed { rowIdx, items ->
                        if (rowIdx > 0) Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items.forEach { row ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { plateTargetText = row.value.toString() },
                                    shape = RoundedCornerShape(12.dp),
                                    color = WodColors.Canvas,
                                    border = BorderStroke(1.dp, WodColors.Line)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Text("${row.percentage}%", fontFamily = MonoFont, fontSize = 11.sp, color = WodColors.InkDim)
                                        Text("${row.value}", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = WodColors.Ink)
                                    }
                                }
                            }
                            repeat(4 - items.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            // Lift PR Log
            WodCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ui.liftPrLog,
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = WodColors.Ink
                    )
                    Text("${liftPRs.size} ${ui.savedCount}", fontFamily = MonoFont, fontSize = 12.sp, color = WodColors.InkDim)
                }

                if (liftPRs.isEmpty()) {
                    Text(
                        text = ui.noPrsHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WodColors.InkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp)
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    liftPRs.forEachIndexed { idx, pr ->
                        if (idx > 0) HorizontalDivider(color = WodColors.Line)
                        val localizedLift = ui.liftNames[pr.lift] ?: pr.lift
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = localizedLift,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WodColors.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Calculator.formatPlateWeight(pr.weight)} ${pr.unit} × ${pr.reps} · ${formatPrDate(pr.date)}",
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = WodColors.InkDim
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${pr.estimated1RM} ${pr.unit}",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = WodColors.Volt
                                )
                                IconButton(onClick = { pendingDeletePr = pr }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = String.format(ui.deletePrLabel, localizedLift),
                                        tint = WodColors.InkDim,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
