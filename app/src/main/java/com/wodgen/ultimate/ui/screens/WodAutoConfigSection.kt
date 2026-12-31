package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.ui.components.InfoTipButton
import com.wodgen.ultimate.ui.components.ProportionalSliderTicks
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodSlider
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt

@Composable
internal fun WodAutoConfigSection(
    config: WorkoutConfig,
    t: AppLocale,
    ui: UiStrings,
    onUpdateConfig: ((WorkoutConfig) -> WorkoutConfig) -> Unit,
    onShowTerm: (String) -> Unit,
    onShowStyleInfo: (String) -> Unit
) {
    val accent = LocalModeAccent.current

    // WOD Mode: Duration & Movements sliders
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WodCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(t.duration, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${config.duration}",
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = accent.primary
                    )
                    Text(
                        text = " ${ui.minShort}",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = WodColors.InkMuted,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
            WodSlider(
                value = config.duration.toFloat(),
                onValueChange = { v ->
                    val snapped = ((v / 5f).roundToInt() * 5).coerceIn(5, 120)
                    onUpdateConfig { it.copy(duration = snapped) }
                },
                valueRange = 5f..120f,
                modifier = Modifier
                    .testTag("duration_slider")
                    .semantics { contentDescription = "${t.duration}: ${config.duration} ${ui.minShort}" }
            )
            ProportionalSliderTicks(
                valueRange = 5f..120f,
                ticks = listOf(5f to "5m", 30f to "30m", 60f to "60m", 120f to "120m")
            )
        }

        WodCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(t.movements, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                Text(
                    text = "${config.numExercises}",
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = accent.primary
                )
            }
            WodSlider(
                value = config.numExercises.toFloat(),
                onValueChange = { v ->
                    onUpdateConfig { it.copy(numExercises = v.roundToInt().coerceIn(2, 12)) }
                },
                valueRange = 2f..12f,
                steps = 9,
                modifier = Modifier
                    .testTag("movements_slider")
                    .semantics { contentDescription = "${t.movements}: ${config.numExercises}" }
            )
            ProportionalSliderTicks(
                valueRange = 2f..12f,
                ticks = listOf(2f to "2", 5f to "5", 8f to "8", 12f to "12")
            )
        }
    }

    // Level, Workout Style & Focus
    WodCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Text(t.level, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            InfoTipButton(
                contentDescription = "${t.level} ${ui.infoTitle}",
                onClick = { onShowTerm(TermId.DIFFICULTY) }
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(WodColors.Canvas)
                .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Rx" to t.rx, "Scaled" to t.scaled, "Beginner" to t.beginner).forEach { (value, label) ->
                val active = config.difficulty == value
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .semantics {
                            role = Role.RadioButton
                            selected = active
                        }
                        .clickable { onUpdateConfig { it.copy(difficulty = value) } },
                    shape = RoundedCornerShape(9.dp),
                    color = if (active) WodColors.PanelHover else WodColors.Canvas,
                    border = if (active) BorderStroke(1.dp, accent.border) else null
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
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
        }

        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(t.style, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    InfoTipButton(
                        contentDescription = "${t.style} ${ui.infoTitle}",
                        onClick = { onShowStyleInfo(config.templateType) }
                    )
                }
                WodDropdown(
                    selected = config.templateType,
                    options = listOf(
                        "Random" to t.random,
                        "AMRAP" to "AMRAP",
                        "RFT" to "RFT (Time)",
                        "EMOM" to "EMOM",
                        "Chipper" to t.chipper,
                        "Tabata" to t.tabata,
                        "Ladder" to t.ladder,
                        "Death By" to t.deathBy
                    ),
                    onSelect = { tpl -> onUpdateConfig { it.copy(templateType = tpl) } },
                    modifier = Modifier.testTag("style_dropdown")
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(t.focus, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                    InfoTipButton(
                        contentDescription = "${t.focus} ${ui.infoTitle}",
                        onClick = { onShowTerm(TermId.WOD_FOCUS) }
                    )
                }
                val focusKey = config.focus.lowercase().ifEmpty { "balanced" }
                WodDropdown(
                    selected = focusKey,
                    options = t.focusTypes.entries.map { it.key to it.value },
                    onSelect = { key ->
                        val titleCase = key.replaceFirstChar { it.uppercaseChar() }
                        onUpdateConfig { it.copy(focus = titleCase) }
                    },
                    modifier = Modifier.testTag("focus_dropdown")
                )
            }
        }
    }

    // Session Options Card (Partner Edition, Warmup, Part A — all with inline tooltips)
    WodCard(contentPadding = PaddingValues(0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.partnerMode, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                    InfoTipButton(
                        contentDescription = "${t.partnerMode} ${ui.infoTitle}",
                        onClick = { onShowTerm(TermId.PARTNER) }
                    )
                }
                Text(t.partnerSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
            }
            WodSwitch(
                checked = config.isPartner,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(isPartner = checked) } },
                label = t.partnerMode,
                modifier = Modifier.testTag("partner_switch")
            )
        }

        HorizontalDivider(color = WodColors.Line)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.includeWarmup, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                        InfoTipButton(
                            contentDescription = "${t.includeWarmup} ${ui.infoTitle}",
                            onClick = { onShowTerm(TermId.WARMUP) }
                        )
                    }
                    Text(t.warmupSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                }
                WodSwitch(
                    checked = config.includeWarmup,
                    onCheckedChange = { checked -> onUpdateConfig { it.copy(includeWarmup = checked) } },
                    label = t.includeWarmup,
                    modifier = Modifier.testTag("warmup_switch")
                )
            }
            if (config.includeWarmup) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WodDropdown(
                        selected = config.warmupDuration,
                        options = listOf(
                            3 to "3 ${t.min}",
                            5 to "5 ${t.min}",
                            10 to "10 ${t.min}"
                        ),
                        onSelect = { d -> onUpdateConfig { it.copy(warmupDuration = d) } },
                        modifier = Modifier.weight(1f)
                    )
                    WodDropdown(
                        selected = config.warmupIntensity,
                        options = listOf(
                            "Easy" to t.easy,
                            "Moderate" to t.moderate,
                            "Hard" to t.hard
                        ),
                        onSelect = { lvl -> onUpdateConfig { it.copy(warmupIntensity = lvl) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider(color = WodColors.Line)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.includeStrength, style = MaterialTheme.typography.titleMedium, color = WodColors.Ink)
                    InfoTipButton(
                        contentDescription = "${t.includeStrength} ${ui.infoTitle}",
                        onClick = { onShowTerm(TermId.PART_A) }
                    )
                }
                Text(t.strengthSub, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
            }
            WodSwitch(
                checked = config.includeStrength,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(includeStrength = checked) } },
                label = t.includeStrength,
                modifier = Modifier.testTag("strength_switch")
            )
        }
    }
}
