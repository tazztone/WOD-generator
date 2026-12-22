package com.wodgen.ultimate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.R
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt

@Composable
fun PreferencesDialog(
    open: Boolean,
    onDismiss: () -> Unit,
    lang: String,
    onSelectLang: (String) -> Unit,
    unit: String,
    onSelectUnit: (String) -> Unit,
    config: WorkoutConfig,
    onToggleAudio: (String) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    val t = Locales.get(lang)
    WodModal(
        open = open,
        onDismiss = onDismiss,
        title = stringResource(R.string.action_preferences),
        subtitle = stringResource(R.string.preferences_subtitle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Language grid (all 5 complete locales)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Language",
                    style = MaterialTheme.typography.labelMedium,
                    color = WodColors.InkMuted
                )
                Locales.languageOptions.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (code, label) ->
                            val active = lang == code
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectLang(code) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) WodColors.VoltSoft else WodColors.Canvas,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) WodColors.VoltBorder else WodColors.Line
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) WodColors.Volt else WodColors.InkMuted
                                    )
                                    Text(
                                        text = code.uppercase(),
                                        fontFamily = MonoFont,
                                        fontSize = 11.sp,
                                        color = if (active) WodColors.Volt.copy(alpha = 0.8f) else WodColors.InkDim
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Weight Unit
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Weight Unit",
                    style = MaterialTheme.typography.labelMedium,
                    color = WodColors.InkMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WodColors.Canvas)
                        .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("kg" to "Kilograms (kg)", "lbs" to "Pounds (lbs)").forEach { (code, label) ->
                        val active = unit == code
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onSelectUnit(code) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) WodColors.PanelHover else WodColors.Canvas,
                            border = if (active) BorderStroke(1.dp, WodColors.VoltBorder) else null
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) WodColors.Volt else WodColors.InkMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Audio Coach
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.audio_coach),
                    style = MaterialTheme.typography.labelMedium,
                    color = WodColors.InkMuted
                )
                t.audioSettings.forEach { (key, label) ->
                    val checked = config.audioSettings.isEnabled(key)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleAudio(key) },
                        shape = RoundedCornerShape(12.dp),
                        color = WodColors.Canvas,
                        border = BorderStroke(1.dp, WodColors.Line)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (checked) WodColors.Ink else WodColors.InkMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            WodSwitch(
                                checked = checked,
                                onCheckedChange = { onToggleAudio(key) },
                                label = label
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = null,
                        tint = WodColors.InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = config.volume,
                        onValueChange = { onVolumeChange((it * 10f).roundToInt() / 10f) },
                        valueRange = 0f..1f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = WodColors.Volt,
                            activeTrackColor = WodColors.Volt,
                            inactiveTrackColor = WodColors.PanelHover
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = WodColors.Volt,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${(config.volume * 100).roundToInt()}%",
                        fontFamily = MonoFont,
                        fontSize = 12.sp,
                        color = WodColors.InkMuted,
                        modifier = Modifier.width(38.dp),
                        textAlign = TextAlign.End
                    )
                }
            }

            HorizontalDivider(color = WodColors.Line)
            Text(
                text = stringResource(R.string.local_data_note),
                style = MaterialTheme.typography.bodySmall,
                color = WodColors.InkDim
            )
        }
    }
}
