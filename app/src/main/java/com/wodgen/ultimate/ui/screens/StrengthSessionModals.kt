package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.DetectedPr
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.StrengthSessionState
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.engine.StrengthSessionEngine
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt

@Composable
internal fun StrengthFinishedView(
    session: StrengthSessionState,
    detectedPrs: List<DetectedPr>,
    t: AppLocale,
    ui: UiStrings,
    onSaveSession: (notes: String, selectedPrs: List<DetectedPr>) -> Unit,
    onExitDiscard: () -> Unit
) {
    val accent = LocalModeAccent.current
    var notes by rememberSaveable(session.workoutId) { mutableStateOf("") }
    var selectedPrIds by remember(session.workoutId, detectedPrs) {
        mutableStateOf(detectedPrs.map { it.exerciseId }.toSet())
    }
    val volume = remember(session.exercises) { StrengthSessionEngine.computeTotalVolume(session.exercises) }
    val splitLabel = ui.splitNames[session.split] ?: session.split
    val focusLabel = session.focusArea?.let { ui.focusAreaNames[it] ?: it }
    val finishedMeta = listOfNotNull(splitLabel, focusLabel, formatStrengthClock(session.elapsedSeconds))
        .joinToString(" · ")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WodColors.Canvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = accent.soft,
                border = BorderStroke(1.dp, accent.border),
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = t.greatJob,
                    style = MaterialTheme.typography.displayLarge,
                    color = WodColors.Ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = finishedMeta,
                    fontFamily = MonoFont,
                    fontSize = 14.sp,
                    color = WodColors.InkMuted
                )
            }

            // Session summary KPIs
            WodCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = ui.setCol,
                            style = MaterialTheme.typography.labelSmall,
                            color = WodColors.InkDim
                        )
                        Text(
                            text = String.format(ui.setsProgressFmt, session.completedSets, session.totalSets),
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = accent.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = ui.totalVolume.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = WodColors.InkDim
                        )
                        Text(
                            text = "${Calculator.formatPlateWeight(volume)} ${session.unit}",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = WodColors.Ink
                        )
                    }
                }
            }

            // New Estimated 1RM PRs section
            if (detectedPrs.isNotEmpty()) {
                WodCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = ui.newPrsDetected,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent.primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ui.saveSelectedPrs,
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        detectedPrs.forEach { pr ->
                            val checked = pr.exerciseId in selectedPrIds
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) accent.soft else WodColors.Canvas,
                                border = BorderStroke(1.dp, if (checked) accent.border else WodColors.Line),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .semantics {
                                        role = Role.Checkbox
                                        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                                    }
                                    .clickable {
                                        selectedPrIds = if (checked) selectedPrIds - pr.exerciseId else selectedPrIds + pr.exerciseId
                                    }
                                    .testTag("pr_detect_${pr.exerciseId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pr.liftName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = WodColors.Ink
                                        )
                                        Text(
                                            text = "${Calculator.formatPlateWeight(pr.weight)} ${pr.unit} × ${pr.reps} → Est. 1RM ${pr.estimated1RM} ${pr.unit}",
                                            fontFamily = MonoFont,
                                            fontSize = 11.sp,
                                            color = accent.primary
                                        )
                                    }
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = accent.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Optional notes
            WodCard {
                Text(ui.notesOptional, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= WodStorage.MAX_NOTES_LEN) notes = it },
                    placeholder = { Text(ui.notesHint, color = WodColors.InkDim) },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent.border,
                        unfocusedBorderColor = WodColors.Line,
                        focusedContainerColor = WodColors.Canvas,
                        unfocusedContainerColor = WodColors.Canvas,
                        focusedTextColor = WodColors.Ink,
                        unfocusedTextColor = WodColors.Ink,
                        cursorColor = accent.primary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WodButton(
                    onClick = {
                        val chosenPrs = detectedPrs.filter { it.exerciseId in selectedPrIds }
                        onSaveSession(notes, chosenPrs)
                    },
                    minHeight = 52.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_strength_session_button")
                ) {
                    Text(ui.saveSession, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                WodButton(
                    onClick = onExitDiscard,
                    variant = WodButtonVariant.GHOST,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t.cancel)
                }
            }
        }
    }
}

@Composable
internal fun InlinePlateLoaderModal(
    open: Boolean,
    initialWeight: Double?,
    unit: String,
    ui: UiStrings,
    onDismiss: () -> Unit
) {
    val accent = LocalModeAccent.current
    var weightInput by remember(open, initialWeight) {
        mutableStateOf(initialWeight?.takeIf { it > 0.0 }?.let { Calculator.formatPlateWeight(it) }.orEmpty())
    }
    val parsed = Calculator.parseDecimal(weightInput) ?: 0.0
    val barWeight = if (unit == "lbs") 45.0 else 20.0
    val breakdown = remember(parsed, unit) { Calculator.calculateBarbellPlates(parsed, unit) }

    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = ui.plateLoader,
        subtitle = String.format(ui.standardBarSide, Calculator.formatPlateWeight(barWeight), unit),
        closeContentDescription = ui.close
    ) {
        OutlinedTextField(
            value = weightInput,
            onValueChange = { if (it.length <= 8) weightInput = it },
            placeholder = { Text("${ui.targetPlaceholder} ($unit)", color = WodColors.InkDim) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, color = WodColors.Ink),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.border,
                unfocusedBorderColor = WodColors.LineStrong,
                focusedContainerColor = WodColors.Canvas,
                unfocusedContainerColor = WodColors.Canvas,
                cursorColor = accent.primary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        if (breakdown.perSide.isEmpty()) {
            Text(
                text = String.format(ui.enterTargetHint, Calculator.formatPlateWeight(barWeight), unit),
                style = MaterialTheme.typography.bodySmall,
                color = WodColors.InkMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                breakdown.perSide.forEach { pc ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${Calculator.formatPlateWeight(pc.weight)} $unit",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = WodColors.Ink
                        )
                        Text(
                            text = "× ${pc.count} / side",
                            fontFamily = MonoFont,
                            fontSize = 13.sp,
                            color = accent.primary
                        )
                    }
                }
                HorizontalDivider(color = WodColors.Line)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(ui.loadedTotal, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    Text(
                        text = "${Calculator.formatPlateWeight(breakdown.totalLoaded)} $unit",
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = accent.primary
                    )
                }
                if (breakdown.remainder > 0.0) {
                    Text(
                        text = "${ui.remainderLabel}: ${Calculator.formatPlateWeight(breakdown.remainder)} $unit",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = WodColors.InkDim
                    )
                }
            }
        }
    }
}

@Composable
internal fun StrengthAudioModal(
    open: Boolean,
    config: WorkoutConfig,
    t: AppLocale,
    ui: UiStrings,
    onToggleAudio: (String) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalModeAccent.current
    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = ui.audioCoach,
        subtitle = ui.audioCoachSub,
        closeContentDescription = ui.close,
        scrollable = true
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            t.audioSettings.forEach { (key, label) ->
                val checked = config.audioSettings.isEnabled(key)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(
                            value = checked,
                            role = Role.Switch,
                            onValueChange = { onToggleAudio(key) }
                        ),
                    shape = RoundedCornerShape(12.dp),
                    color = WodColors.Canvas,
                    border = BorderStroke(1.dp, WodColors.Line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (checked) WodColors.Ink else WodColors.InkMuted, modifier = Modifier.weight(1f))
                        WodSwitch(checked = checked, onCheckedChange = {}, label = label, interactive = false)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                Slider(
                    value = config.volume,
                    onValueChange = { onVolumeChange((it * 10f).roundToInt() / 10f) },
                    valueRange = 0f..1f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = WodColors.PanelHover
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "${ui.audioCoach} ${(config.volume * 100).roundToInt()}%"
                        }
                )
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun StrengthExitConfirmModal(
    open: Boolean,
    t: AppLocale,
    ui: UiStrings,
    onConfirmDiscard: () -> Unit,
    onDismiss: () -> Unit
) {
    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = t.confirmExit,
        subtitle = ui.discardStrengthWarning,
        closeContentDescription = ui.close
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WodButton(
                onClick = onConfirmDiscard,
                variant = WodButtonVariant.DANGER,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t.yesExit, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            WodButton(
                onClick = onDismiss,
                variant = WodButtonVariant.GHOST,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t.noStay)
            }
        }
    }
}

internal fun formatStrengthClock(seconds: Int): String {
    val safe = maxOf(0, seconds)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else "$m:${s.toString().padStart(2, '0')}"
}
