package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.wodgen.ultimate.data.PlateCount
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.ui.components.InfoTipButton
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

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

private fun plateSpec(weight: Double, unit: String): Triple<Color, Float, Float> {
    // Returns (color, relativeHeight 0..1, widthDp)
    return if (unit == "lbs") {
        when {
            weight >= 45.0 -> Triple(Color(0xFF3B82F6), 0.96f, 15f)
            weight >= 35.0 -> Triple(Color(0xFFF59E0B), 0.88f, 13f)
            weight >= 25.0 -> Triple(Color(0xFF22C55E), 0.80f, 12f)
            weight >= 15.0 -> Triple(Color(0xFF94A3B8), 0.70f, 10f)
            weight >= 10.0 -> Triple(Color(0xFFE2E8F0), 0.62f, 9f)
            weight >= 5.0 -> Triple(Color(0xFF64748B), 0.48f, 7f)
            else -> Triple(Color(0xFF475569), 0.38f, 6f)
        }
    } else {
        when {
            weight >= 25.0 -> Triple(Color(0xFFEF4444), 0.96f, 16f)
            weight >= 20.0 -> Triple(Color(0xFF3B82F6), 0.92f, 14f)
            weight >= 15.0 -> Triple(Color(0xFFF59E0B), 0.84f, 12f)
            weight >= 10.0 -> Triple(Color(0xFF22C55E), 0.76f, 11f)
            weight >= 5.0 -> Triple(Color(0xFFE2E8F0), 0.58f, 9f)
            weight >= 2.5 -> Triple(Color(0xFFEF4444), 0.46f, 7f)
            else -> Triple(Color(0xFF94A3B8), 0.36f, 6f)
        }
    }
}

@Composable
fun OneRepMaxScreen(
    lang: String,
    unit: String,
    liftPRs: List<LiftPR>,
    onSavePR: (lift: String, weight: Double, reps: Int, unit: String, estimated1RM: Int) -> Unit,
    onDeletePR: (String) -> Unit,
    onShowTerm: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Unified Weight & Reps Workbench Card
            WodCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t.estimated1RM,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent.primary
                    )
                    InfoTipButton(
                        contentDescription = "${t.estimated1RM} ${ui.infoTitle}",
                        onClick = { onShowTerm(TermId.ONE_RM) },
                        modifier = Modifier.testTag("one_rm_info_tip")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${t.weight} ($unit)", style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            placeholder = {
                                Text(
                                    text = "--",
                                    fontFamily = MonoFont,
                                    fontSize = 24.sp,
                                    color = WodColors.InkDim.copy(alpha = 0.45f)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = accent.primary
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent.border,
                                unfocusedBorderColor = WodColors.Line,
                                focusedContainerColor = WodColors.Canvas,
                                unfocusedContainerColor = WodColors.Canvas,
                                cursorColor = accent.primary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weight_input")
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(t.reps, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                        OutlinedTextField(
                            value = repsText,
                            onValueChange = { repsText = it },
                            placeholder = {
                                Text(
                                    text = "--",
                                    fontFamily = MonoFont,
                                    fontSize = 24.sp,
                                    color = WodColors.InkDim.copy(alpha = 0.45f)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = accent.primary
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent.border,
                                unfocusedBorderColor = WodColors.Line,
                                focusedContainerColor = WodColors.Canvas,
                                unfocusedContainerColor = WodColors.Canvas,
                                cursorColor = accent.primary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reps_input")
                        )
                    }
                }
                if (oneRepMax <= 0) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WodColors.Canvas,
                        border = BorderStroke(1.dp, WodColors.Line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ui.emptyOneRmHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.InkDim,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "-- $unit",
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = WodColors.InkDim
                            )
                        }
                    }
                }
            }

            // Estimated 1RM Result Card
            if (oneRepMax > 0) {
                WodCard(
                    containerColor = accent.soft,
                    borderColor = accent.border
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(t.estimated1RM, style = MaterialTheme.typography.labelMedium, color = accent.primary)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "$oneRepMax",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 48.sp,
                                    color = WodColors.Ink,
                                    lineHeight = 50.sp
                                )
                                Text(
                                    text = unit,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent.primary,
                                    modifier = Modifier.padding(bottom = 7.dp)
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

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = accent.border.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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

            // Olympic Barbell Plate Loader with Visual Sleeve Diagram
            WodCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = ui.plateLoader,
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = WodColors.Ink
                    )
                    Text(
                        text = String.format(ui.standardBarSide, Calculator.formatPlateWeight(plateBreakdown.barWeight), unit),
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val mensBar = if (unit == "lbs") "45 $unit" else "20 $unit"
                    val womensBar = if (unit == "lbs") "35 $unit" else "15 $unit"
                    listOf(false to mensBar, true to womensBar).forEach { (isWomens, label) ->
                        val active = useWomensBar == isWomens
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) accent.soft else WodColors.Canvas,
                            border = BorderStroke(1.dp, if (active) accent.border else WodColors.Line),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { useWomensBar = isWomens }
                                .testTag(if (isWomens) "bar_weight_womens" else "bar_weight_mens")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (active) accent.primary else WodColors.InkMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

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
                        suffix = {
                            Text(
                                text = unit,
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = WodColors.InkMuted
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
                            focusedBorderColor = accent.border,
                            unfocusedBorderColor = WodColors.Line,
                            focusedContainerColor = WodColors.Canvas,
                            unfocusedContainerColor = WodColors.Canvas,
                            cursorColor = accent.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .width(126.dp)
                            .testTag("plate_target_input")
                    )
                }

                Spacer(Modifier.height(10.dp))
                val hasLoadedPlates = effectiveTarget > plateBreakdown.barWeight && plateBreakdown.perSide.isNotEmpty()
                // Always-visible Olympic Barbell Sleeve Visualization (empty sleeve preview before target is entered)
                BarbellPlateSleeveCanvas(
                    plates = if (hasLoadedPlates) plateBreakdown.perSide else emptyList(),
                    unit = unit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )
                Spacer(Modifier.height(8.dp))
                if (hasLoadedPlates) {
                    plateBreakdown.perSide.chunked(3).forEachIndexed { rowIdx, plates ->
                        if (rowIdx > 0) Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            plates.forEach { p ->
                                val plateColor = plateSpec(p.weight, unit).first
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = WodColors.Canvas,
                                    border = BorderStroke(1.dp, plateColor.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${p.count}× ${Calculator.formatPlateWeight(p.weight)} $unit",
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = WodColors.Ink,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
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
                        Text(t.percentages, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = WodColors.Ink)
                        Text(ui.tapToLoadPlates, style = MaterialTheme.typography.bodySmall, color = WodColors.InkDim)
                    }
                    Spacer(Modifier.height(10.dp))
                    percentages.chunked(4).forEachIndexed { rowIdx, items ->
                        if (rowIdx > 0) Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items.forEach { row ->
                                val isLoaded = plateTargetText.trim() == row.value.toString()
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { plateTargetText = row.value.toString() },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isLoaded) accent.soft else WodColors.Canvas,
                                    border = BorderStroke(1.dp, if (isLoaded) accent.border else WodColors.Line)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            "${row.percentage}%",
                                            fontFamily = MonoFont,
                                            fontSize = 10.sp,
                                            color = if (isLoaded) accent.primary else WodColors.InkDim
                                        )
                                        Text(
                                            "${row.value}",
                                            fontFamily = MonoFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = if (isLoaded) accent.primary else WodColors.Ink
                                        )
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
                        fontSize = 22.sp,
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
                            .padding(vertical = 16.dp)
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    liftPRs.forEachIndexed { idx, pr ->
                        if (idx > 0) HorizontalDivider(color = WodColors.Line)
                        val localizedLift = ui.liftNames[pr.lift] ?: pr.lift
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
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
                                    fontSize = 16.sp,
                                    color = accent.primary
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

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BarbellPlateSleeveCanvas(
    plates: List<PlateCount>,
    unit: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WodColors.Canvas,
        border = BorderStroke(1.dp, WodColors.Line),
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
            val midY = size.height / 2f
            val shaftHeight = 7.dp.toPx()
            val sleeveHeight = 11.dp.toPx()
            val collarWidth = 9.dp.toPx()
            val collarHeight = 20.dp.toPx()
            val collarX = size.width * 0.14f

            // Inner barbell shaft
            drawRoundRect(
                color = Color(0xFF64748B),
                topLeft = Offset(0f, midY - shaftHeight / 2f),
                size = Size(collarX + 2.dp.toPx(), shaftHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            // Outer barbell sleeve
            drawRoundRect(
                color = Color(0xFF94A3B8),
                topLeft = Offset(collarX + collarWidth - 1.dp.toPx(), midY - sleeveHeight / 2f),
                size = Size((size.width - collarX - collarWidth).coerceAtLeast(16f), sleeveHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            // Collar shoulder
            drawRoundRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(collarX, midY - collarHeight / 2f),
                size = Size(collarWidth, collarHeight),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )

            // Expand plates (heaviest nearest the collar)
            val expanded = buildList {
                plates.forEach { p ->
                    repeat(p.count.coerceAtMost(8)) { add(p.weight) }
                }
            }

            val availSleeve = (size.width - (collarX + collarWidth + 10.dp.toPx())).coerceAtLeast(24f)
            val gap = 2.5.dp.toPx()
            val rawTotal = expanded.sumOf { plateSpec(it, unit).third.dp.toPx().toDouble() }.toFloat() +
                (expanded.size * gap)
            val widthScale = if (rawTotal > availSleeve && rawTotal > 0f) availSleeve / rawTotal else 1f

            var cursorX = collarX + collarWidth + 3.dp.toPx()
            expanded.forEach { w ->
                val (color, heightRatio, baseWidthDp) = plateSpec(w, unit)
                val pw = (baseWidthDp.dp.toPx() * widthScale).coerceAtLeast(4.dp.toPx())
                val ph = (size.height * heightRatio).coerceAtLeast(18.dp.toPx())
                val topY = midY - ph / 2f

                // Plate body
                drawRoundRect(
                    color = color,
                    topLeft = Offset(cursorX, topY),
                    size = Size(pw, ph),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                // Specular rim highlight
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(cursorX + 1.dp.toPx(), topY + 2.dp.toPx()),
                    size = Size((pw * 0.28f).coerceAtLeast(1.5.dp.toPx()), (ph - 4.dp.toPx()).coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                cursorX += pw + gap * widthScale
            }

            // End clamp / spring collar
            if (expanded.isNotEmpty() && cursorX + 5.dp.toPx() < size.width) {
                val clampH = 16.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF475569),
                    topLeft = Offset(cursorX + 1.dp.toPx(), midY - clampH / 2f),
                    size = Size(5.dp.toPx(), clampH),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}
