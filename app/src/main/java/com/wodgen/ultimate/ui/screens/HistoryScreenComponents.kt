package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.AppLocale
import com.wodgen.ultimate.data.CritiqueUiStrings
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.UiStrings
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.StrengthAccent
import com.wodgen.ultimate.ui.theme.WodAccent
import com.wodgen.ultimate.ui.theme.WodColors
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal fun formatShortDate(iso: String): String {
    if (iso.isBlank()) return ""
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(iso.take(19)) ?: return ""
        SimpleDateFormat.getDateInstance(SimpleDateFormat.SHORT).format(date)
    }.getOrDefault("")
}

internal fun formatSec(seconds: Int): String {
    if (seconds <= 0) return ""
    val m = seconds / 60
    val s = seconds % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryEntryCard(
    entry: HistoryEntry,
    lang: String,
    ui: UiStrings,
    c: CritiqueUiStrings,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPreview: () -> Unit,
    onCritique: () -> Unit,
    onStart: () -> Unit
) {
    val isStrengthEntry = TrainingMode.fromId(entry.mode) == TrainingMode.STRENGTH
    val entryAccent = if (isStrengthEntry) StrengthAccent else WodAccent
    val entryTitle = entry.title?.takeIf { it.isNotBlank() }
        ?: if (isStrengthEntry) {
            val splitKey = entry.strengthSplit ?: entry.template
            ui.splitNames[splitKey] ?: splitKey
        } else {
            entry.template
        }

    WodCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = entryAccent.soft,
                        border = BorderStroke(1.dp, entryAccent.border)
                    ) {
                        Text(
                            text = if (isStrengthEntry) ui.modeStrength.uppercase() else ui.modeWod,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = entryAccent.primary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = entryTitle,
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = entryAccent.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val entryFocusLabel = entry.strengthFocus?.let { ui.focusAreaNames[it] ?: it }
                    if (isStrengthEntry && entryFocusLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = entryAccent.soft,
                            border = BorderStroke(1.dp, entryAccent.border)
                        ) {
                            Text(
                                text = entryFocusLabel,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = entryAccent.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (entry.timeTaken > 0) {
                        Text("· ${formatSec(entry.timeTaken)}", fontFamily = MonoFont, fontSize = 12.sp, color = WodColors.InkMuted)
                    }
                    if (entry.isPR) {
                        Text("· PR", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = entryAccent.primary)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = entry.score,
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = WodColors.Ink
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatShortDate(entry.date.ifEmpty { entry.timestamp }),
                    style = MaterialTheme.typography.bodySmall,
                    color = WodColors.InkDim
                )
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = ui.editEntry, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = ui.deleteEntry, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                }
            }
        }
        val summary = entry.exercises.joinToString(" · ") {
            "${ScalingEngine.formatReps(it.reps, it.exercise)} ${EngineUtils.getExerciseName(it.exercise, lang)}"
        }
        if (summary.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = WodColors.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entry.notes.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = entry.notes,
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = WodColors.InkDim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = WodColors.Line)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WodButton(
                onClick = onPreview,
                variant = WodButtonVariant.GHOST,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(ui.view, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            WodButton(
                onClick = onCritique,
                variant = WodButtonVariant.GHOST,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("history_critique_${entry.id}")
            ) {
                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(c.critiqueButton, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            WodButton(
                onClick = onStart,
                variant = WodButtonVariant.SECONDARY,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(ui.runAgain, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun SavedBlueprintCard(
    workout: Workout,
    lang: String,
    t: AppLocale,
    ui: UiStrings,
    c: CritiqueUiStrings,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onStart: () -> Unit,
    onEditBlueprint: () -> Unit,
    onCritique: () -> Unit,
    onPreview: () -> Unit
) {
    val isSavedStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH
    val savedAccent = if (isSavedStrength) StrengthAccent else WodAccent
    val savedTitle = workout.title?.takeIf { it.isNotBlank() }
        ?: if (isSavedStrength) {
            val splitKey = workout.strengthSplit ?: workout.template
            ui.splitNames[splitKey] ?: splitKey
        } else {
            workout.template
        }

    WodCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = savedAccent.soft,
                        border = BorderStroke(1.dp, savedAccent.border)
                    ) {
                        Text(
                            text = if (isSavedStrength) ui.modeStrength.uppercase() else ui.modeWod,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = savedAccent.primary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = savedTitle,
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = WodColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildString {
                        if (isSavedStrength) {
                            val goalKey = workout.strengthGoal ?: workout.focus
                            append(ui.goalNames[goalKey] ?: goalKey)
                            workout.strengthFocus?.let { f ->
                                append(" · ${String.format(ui.focusBadgeFmt, ui.focusAreaNames[f] ?: f)}")
                            }
                            append(" · ${workout.timeCap} ${ui.minShort}")
                        } else {
                            append("${workout.template} · ${workout.timeCap} ${ui.minShort}")
                            if (workout.rounds != null) append(" · ${workout.rounds} ${t.rounds}")
                        }
                    },
                    fontFamily = MonoFont,
                    fontSize = 12.sp,
                    color = WodColors.InkMuted
                )
            }
            Row {
                IconButton(onClick = onRename) {
                    Icon(Icons.Default.Edit, contentDescription = ui.renameSavedWorkout, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = ui.deleteSaved, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = workout.exercises.joinToString(" · ") {
                "${ScalingEngine.formatReps(it.reps, it.exercise)} ${EngineUtils.getExerciseName(it.exercise, lang)}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = WodColors.InkMuted
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WodButton(
                onClick = onStart,
                variant = WodButtonVariant.SECONDARY,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = t.startWorkout,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            WodButton(
                onClick = onEditBlueprint,
                variant = WodButtonVariant.GHOST,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.testTag("saved_edit_blueprint_${workout.id}")
            ) {
                Icon(Icons.Default.Edit, contentDescription = c.editBlueprintAction, modifier = Modifier.size(18.dp))
            }
            WodButton(
                onClick = onCritique,
                variant = WodButtonVariant.GHOST,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.testTag("saved_critique_${workout.id}")
            ) {
                Icon(Icons.Default.Analytics, contentDescription = c.critiqueButton, modifier = Modifier.size(18.dp))
            }
            WodButton(
                onClick = onPreview,
                variant = WodButtonVariant.GHOST,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(Icons.Default.Visibility, contentDescription = ui.view, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun BackupExportCard(
    ui: UiStrings,
    hasHistory: Boolean,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit
) {
    WodCard {
        Text(ui.exportDataTitle, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = WodColors.Ink)
        Spacer(Modifier.height(4.dp))
        Text(
            text = ui.exportDataSub,
            style = MaterialTheme.typography.bodySmall,
            color = WodColors.InkMuted
        )
        Spacer(Modifier.height(14.dp))
        WodButton(
            onClick = onExportJson,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("export_json_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(ui.downloadJson)
        }
        Spacer(Modifier.height(10.dp))
        WodButton(
            onClick = onExportCsv,
            variant = WodButtonVariant.SECONDARY,
            enabled = hasHistory,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("export_csv_button")
        ) {
            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(ui.exportCsv)
        }
    }
}

@Composable
internal fun BackupImportCard(
    ui: UiStrings,
    importError: String?,
    onImportJson: () -> Unit
) {
    WodCard {
        Text(ui.restoreBackupTitle, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = WodColors.Ink)
        Spacer(Modifier.height(4.dp))
        Text(
            text = ui.restoreBackupSub,
            style = MaterialTheme.typography.bodySmall,
            color = WodColors.InkMuted
        )
        Spacer(Modifier.height(14.dp))
        WodButton(
            onClick = onImportJson,
            variant = WodButtonVariant.SECONDARY,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("import_json_button")
        ) {
            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(ui.chooseBackupFile)
        }
        importError?.let { err ->
            Spacer(Modifier.height(8.dp))
            Text(err, style = MaterialTheme.typography.bodySmall, color = WodColors.Coral)
        }
    }
}

@Composable
internal fun KpiMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val accent = LocalModeAccent.current
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            color = if (highlight) accent.primary else WodColors.Ink,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = WodColors.InkDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun KpiDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(WodColors.Line)
    )
}
