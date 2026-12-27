package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.Calculator
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.engine.WeeklyLoadSummary
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.StrengthAccent
import com.wodgen.ultimate.ui.theme.WodAccent
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val TEMPLATE_FILTERS = listOf("All", "AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")

private fun formatShortDate(iso: String): String {
    if (iso.isBlank()) return ""
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(iso.take(19)) ?: return ""
        SimpleDateFormat.getDateInstance(SimpleDateFormat.SHORT).format(date)
    }.getOrDefault("")
}

private fun formatSec(seconds: Int): String {
    if (seconds <= 0) return ""
    val m = seconds / 60
    val s = seconds % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

private fun readBoundedUtf8(stream: InputStream, maxBytes: Int): String? {
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = stream.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
}

internal fun computeStreakDays(
    history: List<HistoryEntry>,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): Int {
    if (history.isEmpty()) return 0
    val utcParser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        this.timeZone = TimeZone.getTimeZone("UTC")
    }
    val localDayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        this.timeZone = timeZone
    }
    val dayKeys = history.mapNotNull { entry ->
        val raw = entry.date.ifEmpty { entry.timestamp }.trim()
        if (raw.length >= 19 && raw[10] == 'T') {
            runCatching {
                utcParser.parse(raw.take(19))?.let { localDayFmt.format(it) }
            }.getOrNull()
        } else if (raw.length >= 10) {
            raw.take(10)
        } else {
            null
        }
    }.toSet()
    if (dayKeys.isEmpty()) return 0

    val cal = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
    }
    if (localDayFmt.format(cal.time) !in dayKeys) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    var streak = 0
    while (localDayFmt.format(cal.time) in dayKeys) {
        streak++
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    return streak
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    savedWorkouts: List<Workout>,
    weeklyLoadSummary: WeeklyLoadSummary = WeeklyLoadSummary(),
    lang: String,
    exportJson: () -> String,
    exportCsv: () -> String,
    onImportJson: (String) -> Boolean,
    onUpdateEntry: (id: String, score: String, notes: String, isPR: Boolean) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onDeleteSaved: (Workout) -> Unit,
    onRenameSaved: (id: String, title: String) -> Unit,
    onEditBlueprint: (Workout) -> Unit = {},
    onPreviewWorkout: (Workout) -> Unit,
    onStartWorkout: (Workout) -> Unit,
    onCritiqueWorkout: (Workout) -> Unit = {},
    onClearHistory: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    var activeTab by rememberSaveable { mutableStateOf("history") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var modeFilter by rememberSaveable { mutableStateOf("all") }
    var templateFilter by rememberSaveable { mutableStateOf("All") }
    var prOnly by rememberSaveable { mutableStateOf(false) }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var renamingWorkout by remember { mutableStateOf<Workout?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var pendingDeleteSaved by remember { mutableStateOf<Workout?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    val activeHistoryFilterCount = (if (modeFilter != "all") 1 else 0) +
        (if (templateFilter != "All") 1 else 0) +
        (if (prOnly) 1 else 0)

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val payload = exportJson()
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                            it.write(payload)
                        } ?: error("Missing output stream")
                    }.isSuccess
                }
                onNotify(if (ok) ui.backupSaved else ui.backupExportFailed)
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val payload = exportCsv()
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                            it.write(payload)
                        } ?: error("Missing output stream")
                    }.isSuccess
                }
                onNotify(if (ok) ui.csvExported else ui.csvExportFailed)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importError = null
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            readBoundedUtf8(stream, WodStorage.MAX_BACKUP_BYTES)
                        }
                    }.getOrNull()
                }
                if (content == null) {
                    importError = ui.backupReadError
                    return@launch
                }
                val ok = onImportJson(content)
                if (!ok) {
                    importError = ui.backupInvalidError
                }
            }
        }
    }

    val totalMinutes = remember(history) { (history.sumOf { it.timeTaken } / 60.0).toInt() }
    val prCount = remember(history) { history.count { it.isPR } }
    val streakDays = remember(history) { computeStreakDays(history) }

    val filteredHistory = remember(history, searchQuery, modeFilter, templateFilter, prOnly, lang) {
        val q = searchQuery.trim().lowercase()
        history.filter { entry ->
            if (modeFilter != "all" && TrainingMode.fromId(entry.mode).id != modeFilter) return@filter false
            if (templateFilter != "All" && entry.template != templateFilter) return@filter false
            if (prOnly && !entry.isPR) return@filter false
            if (q.isEmpty()) return@filter true
            val exText = entry.exercises.joinToString(" ") { EngineUtils.getExerciseName(it.exercise, lang) }.lowercase()
            val focusLocalized = entry.strengthFocus?.let { ui.focusAreaNames[it] }
            entry.template.lowercase().contains(q) ||
                entry.score.lowercase().contains(q) ||
                entry.notes.lowercase().contains(q) ||
                (entry.title?.lowercase()?.contains(q) == true) ||
                (entry.strengthSplit?.lowercase()?.contains(q) == true) ||
                (entry.strengthGoal?.lowercase()?.contains(q) == true) ||
                (entry.strengthFocus?.lowercase()?.contains(q) == true) ||
                (focusLocalized?.lowercase()?.contains(q) == true) ||
                exText.contains(q)
        }
    }

    // Edit entry modal
    editingEntry?.let { entry ->
        var scoreDraft by remember(entry.id) { mutableStateOf(entry.score) }
        var notesDraft by remember(entry.id) { mutableStateOf(entry.notes) }
        var prDraft by remember(entry.id) { mutableStateOf(entry.isPR) }

        WodModal(
            open = true,
            onDismiss = { editingEntry = null },
            title = ui.editEntry,
            closeContentDescription = ui.close
        ) {
            Text(ui.scoreLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = scoreDraft,
                onValueChange = { if (it.length <= WodStorage.MAX_SCORE_LEN) scoreDraft = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont, color = WodColors.Ink),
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
            Spacer(Modifier.height(12.dp))
            Text(ui.notesLabel, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = notesDraft,
                onValueChange = { if (it.length <= WodStorage.MAX_NOTES_LEN) notesDraft = it },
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
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .semantics {
                        role = Role.Checkbox
                        toggleableState = if (prDraft) ToggleableState.On else ToggleableState.Off
                    }
                    .clickable { prDraft = !prDraft },
                shape = RoundedCornerShape(12.dp),
                color = if (prDraft) accent.soft else WodColors.Canvas,
                border = BorderStroke(1.dp, if (prDraft) accent.border else WodColors.Line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        ui.personalRecord,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (prDraft) accent.primary else WodColors.InkMuted
                    )
                    Icon(
                        Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = if (prDraft) accent.primary else WodColors.InkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                WodButton(onClick = { editingEntry = null }, variant = WodButtonVariant.GHOST) {
                    Text(t.cancel)
                }
                Spacer(Modifier.width(8.dp))
                WodButton(onClick = {
                    onUpdateEntry(entry.id, scoreDraft, notesDraft, prDraft)
                    editingEntry = null
                }) {
                    Text(ui.saveChanges)
                }
            }
        }
    }

    // Rename saved workout modal
    renamingWorkout?.let { w ->
        var titleDraft by remember(w.id) { mutableStateOf(w.title.orEmpty()) }
        WodModal(
            open = true,
            onDismiss = { renamingWorkout = null },
            title = ui.renameSavedWorkout,
            closeContentDescription = ui.close
        ) {
            OutlinedTextField(
                value = titleDraft,
                onValueChange = { if (it.length <= WodStorage.MAX_TITLE_LEN) titleDraft = it },
                placeholder = { Text(ui.nameWorkoutHint, color = WodColors.InkDim) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.border,
                    unfocusedBorderColor = WodColors.LineStrong,
                    focusedContainerColor = WodColors.Canvas,
                    unfocusedContainerColor = WodColors.Canvas,
                    focusedTextColor = WodColors.Ink,
                    unfocusedTextColor = WodColors.Ink,
                    cursorColor = accent.primary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                WodButton(onClick = { renamingWorkout = null }, variant = WodButtonVariant.GHOST) {
                    Text(t.cancel)
                }
                Spacer(Modifier.width(8.dp))
                WodButton(onClick = {
                    onRenameSaved(w.id, titleDraft)
                    renamingWorkout = null
                }) {
                    Text(ui.saveName)
                }
            }
        }
    }

    // Delete single history entry confirm
    pendingDeleteEntry?.let { entry ->
        WodModal(
            open = true,
            onDismiss = { pendingDeleteEntry = null },
            title = ui.deleteConfirmTitle,
            subtitle = ui.deleteConfirmSub,
            closeContentDescription = ui.close
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WodButton(
                    onClick = {
                        onDeleteEntry(entry.id)
                        pendingDeleteEntry = null
                    },
                    variant = WodButtonVariant.DANGER,
                    minHeight = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(ui.delete)
                }
                WodButton(
                    onClick = { pendingDeleteEntry = null },
                    variant = WodButtonVariant.GHOST,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t.cancel)
                }
            }
        }
    }

    // Delete single saved workout confirm
    pendingDeleteSaved?.let { w ->
        WodModal(
            open = true,
            onDismiss = { pendingDeleteSaved = null },
            title = ui.deleteConfirmTitle,
            subtitle = ui.deleteConfirmSub,
            closeContentDescription = ui.close
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WodButton(
                    onClick = {
                        onDeleteSaved(w)
                        pendingDeleteSaved = null
                    },
                    variant = WodButtonVariant.DANGER,
                    minHeight = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(ui.delete)
                }
                WodButton(
                    onClick = { pendingDeleteSaved = null },
                    variant = WodButtonVariant.GHOST,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t.cancel)
                }
            }
        }
    }

    // Clear history confirm
    WodModal(
        open = showClearConfirm,
        onDismiss = { showClearConfirm = false },
        title = ui.clearHistoryTitle,
        subtitle = t.confirmClear,
        closeContentDescription = ui.close
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WodButton(
                onClick = {
                    onClearHistory()
                    showClearConfirm = false
                },
                variant = WodButtonVariant.DANGER,
                minHeight = 48.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t.clear)
            }
            WodButton(
                onClick = { showClearConfirm = false },
                variant = WodButtonVariant.GHOST,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t.cancel)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Single-Row 4-Stat Telemetry Bar (+ optional clear button)
            item(key = "kpi") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WodColors.Panel,
                    border = BorderStroke(1.dp, WodColors.Line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KpiMetricCell(ui.sessions, history.size.toString(), Modifier.weight(1f))
                        KpiDivider()
                        KpiMetricCell(ui.minutes, totalMinutes.toString(), Modifier.weight(1f))
                        KpiDivider()
                        KpiMetricCell(ui.personalRecords, prCount.toString(), Modifier.weight(1f), highlight = prCount > 0)
                        KpiDivider()
                        KpiMetricCell(ui.dayStreak, streakDays.toString(), Modifier.weight(1f), highlight = streakDays > 0)
                    }
                }
            }

            // Segmented tabs + optional clear history button
            item(key = "tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WodColors.Panel)
                            .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        listOf(
                            "history" to t.history,
                            "saved" to "${t.saved} (${savedWorkouts.size})",
                            "backup" to ui.backupTab
                        ).forEach { (id, label) ->
                            val active = activeTab == id
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .semantics {
                                        role = Role.RadioButton
                                        selected = active
                                    }
                                    .clickable { activeTab = id }
                                    .testTag("history_tab_$id"),
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) WodColors.PanelHover else WodColors.Panel,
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
                    if (activeTab == "history" && history.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = t.clear, tint = WodColors.Coral, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // HISTORY TAB
            if (activeTab == "history") {
                if (weeklyLoadSummary.sessionsLast7 > 0) {
                    item(key = "logbook_weekly_load") {
                        WeeklyLoadTelemetryCard(
                            summary = weeklyLoadSummary,
                            lang = lang,
                            titleOverride = c.logbookWeeklyTitle,
                            modifier = Modifier.testTag("logbook_weekly_load_card")
                        )
                    }
                }
                if (history.isNotEmpty()) {
                    item(key = "history_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompactSearchBar(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = ui.searchHint,
                                    clearDescription = ui.close,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("history_search_input")
                                )
                                val filterHighlighted = filtersExpanded || activeHistoryFilterCount > 0
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (filterHighlighted) accent.soft else WodColors.Panel,
                                    border = BorderStroke(
                                        1.dp,
                                        if (filterHighlighted) accent.border else WodColors.LineStrong
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .semantics {
                                            role = Role.Button
                                            selected = filtersExpanded
                                        }
                                        .clickable { filtersExpanded = !filtersExpanded }
                                        .testTag("history_filter_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterList,
                                            contentDescription = "Filters",
                                            tint = if (filterHighlighted) accent.primary else WodColors.InkMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        if (activeHistoryFilterCount > 0) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.primary)
                                            ) {
                                                Text(
                                                    text = "$activeHistoryFilterCount",
                                                    fontFamily = MonoFont,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    color = WodColors.Canvas
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = filtersExpanded,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = WodColors.Panel,
                                    border = BorderStroke(1.dp, WodColors.LineStrong),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(
                                                "all" to ui.allModes,
                                                TrainingMode.WOD.id to ui.modeWod,
                                                TrainingMode.STRENGTH.id to ui.modeStrength
                                            ).forEach { (id, label) ->
                                                val selectedMode = modeFilter == id
                                                val chipAccent = when (id) {
                                                    TrainingMode.STRENGTH.id -> StrengthAccent
                                                    TrainingMode.WOD.id -> WodAccent
                                                    else -> accent
                                                }
                                                Surface(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .semantics {
                                                            role = Role.RadioButton
                                                            selected = selectedMode
                                                        }
                                                        .clickable {
                                                            modeFilter = id
                                                            if (id == TrainingMode.STRENGTH.id) templateFilter = "All"
                                                        }
                                                        .testTag("history_mode_$id"),
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (selectedMode) chipAccent.soft else WodColors.Canvas,
                                                    border = BorderStroke(1.dp, if (selectedMode) chipAccent.border else WodColors.Line)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                                        Text(
                                                            text = label,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (selectedMode) chipAccent.primary else WodColors.InkMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (modeFilter != TrainingMode.STRENGTH.id) {
                                                WodDropdown(
                                                    selected = templateFilter,
                                                    options = TEMPLATE_FILTERS.map { it to (if (it == "All") ui.allTemplates else it) },
                                                    onSelect = { templateFilter = it },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .semantics {
                                                        role = Role.Checkbox
                                                        toggleableState = if (prOnly) ToggleableState.On else ToggleableState.Off
                                                    }
                                                    .clickable { prOnly = !prOnly }
                                                    .testTag("history_pr_filter"),
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (prOnly) accent.soft else WodColors.Canvas,
                                                border = BorderStroke(1.dp, if (prOnly) accent.border else WodColors.Line)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.EmojiEvents,
                                                        contentDescription = null,
                                                        tint = if (prOnly) accent.primary else WodColors.InkMuted,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        ui.prsOnly,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (prOnly) accent.primary else WodColors.InkMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                when {
                    history.isEmpty() -> {
                        item(key = "history_empty") {
                            WodCard(contentPadding = PaddingValues(vertical = 40.dp, horizontal = 20.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = WodColors.InkDim, modifier = Modifier.size(38.dp))
                                    Text(t.noLogs, style = MaterialTheme.typography.bodyMedium, color = WodColors.InkMuted, textAlign = TextAlign.Center)
                                    Spacer(Modifier.height(4.dp))
                                    WodButton(onClick = onBack, variant = WodButtonVariant.SECONDARY) {
                                        Text(ui.generateFirstWod)
                                    }
                                }
                            }
                        }
                    }
                    filteredHistory.isEmpty() -> {
                        item(key = "history_no_match") {
                            WodCard(contentPadding = PaddingValues(vertical = 30.dp, horizontal = 20.dp)) {
                                Text(
                                    text = ui.noFilterMatch,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WodColors.InkMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    else -> {
                        items(items = filteredHistory, key = { it.id }) { entry ->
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
                                        IconButton(onClick = { editingEntry = entry }) {
                                            Icon(Icons.Default.Edit, contentDescription = ui.editEntry, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { pendingDeleteEntry = entry }) {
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
                                        onClick = { onPreviewWorkout(entry.toWorkout()) },
                                        variant = WodButtonVariant.GHOST,
                                        minHeight = 48.dp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(ui.view, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    WodButton(
                                        onClick = { onCritiqueWorkout(entry.toWorkout()) },
                                        variant = WodButtonVariant.GHOST,
                                        minHeight = 48.dp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("history_critique_${entry.id}")
                                    ) {
                                        Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(c.critiqueButton, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    WodButton(
                                        onClick = { onStartWorkout(entry.toWorkout()) },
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
                    }
                }
            }

            // SAVED TAB
            if (activeTab == "saved") {
                if (savedWorkouts.isEmpty()) {
                    item(key = "saved_empty") {
                        WodCard(contentPadding = PaddingValues(vertical = 40.dp, horizontal = 20.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = WodColors.InkDim, modifier = Modifier.size(38.dp))
                                Text(t.noSaved, style = MaterialTheme.typography.bodyMedium, color = WodColors.InkMuted, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    items(items = savedWorkouts, key = { it.id }) { w ->
                        val isSavedStrength = TrainingMode.fromId(w.mode) == TrainingMode.STRENGTH
                        val savedAccent = if (isSavedStrength) StrengthAccent else WodAccent
                        val savedTitle = w.title?.takeIf { it.isNotBlank() }
                            ?: if (isSavedStrength) {
                                val splitKey = w.strengthSplit ?: w.template
                                ui.splitNames[splitKey] ?: splitKey
                            } else {
                                w.template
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
                                                val goalKey = w.strengthGoal ?: w.focus
                                                append(ui.goalNames[goalKey] ?: goalKey)
                                                w.strengthFocus?.let { f ->
                                                    append(" · ${String.format(ui.focusBadgeFmt, ui.focusAreaNames[f] ?: f)}")
                                                }
                                                append(" · ${w.timeCap} ${ui.minShort}")
                                            } else {
                                                append("${w.template} · ${w.timeCap} ${ui.minShort}")
                                                if (w.rounds != null) append(" · ${w.rounds} ${t.rounds}")
                                            }
                                        },
                                        fontFamily = MonoFont,
                                        fontSize = 12.sp,
                                        color = WodColors.InkMuted
                                    )
                                }
                                Row {
                                    IconButton(onClick = { renamingWorkout = w }) {
                                        Icon(Icons.Default.Edit, contentDescription = ui.renameSavedWorkout, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { pendingDeleteSaved = w }) {
                                        Icon(Icons.Default.Delete, contentDescription = ui.deleteSaved, tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = w.exercises.joinToString(" · ") {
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
                                    onClick = { onStartWorkout(w) },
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
                                    onClick = { onEditBlueprint(w) },
                                    variant = WodButtonVariant.GHOST,
                                    minHeight = 48.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.testTag("saved_edit_blueprint_${w.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = c.editBlueprintAction, modifier = Modifier.size(18.dp))
                                }
                                WodButton(
                                    onClick = { onCritiqueWorkout(w) },
                                    variant = WodButtonVariant.GHOST,
                                    minHeight = 48.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.testTag("saved_critique_${w.id}")
                                ) {
                                    Icon(Icons.Default.Analytics, contentDescription = c.critiqueButton, modifier = Modifier.size(18.dp))
                                }
                                WodButton(
                                    onClick = { onPreviewWorkout(w) },
                                    variant = WodButtonVariant.GHOST,
                                    minHeight = 48.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = ui.view, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // BACKUP TAB
            if (activeTab == "backup") {
                item(key = "backup_export") {
                    val stamp = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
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
                            onClick = { exportJsonLauncher.launch("wod-gen-backup-$stamp.json") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_json_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(ui.downloadJson)
                        }
                        Spacer(Modifier.height(10.dp))
                        WodButton(
                            onClick = { exportCsvLauncher.launch("wod-gen-history-$stamp.csv") },
                            variant = WodButtonVariant.SECONDARY,
                            enabled = history.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(ui.exportCsv)
                        }
                    }
                }

                item(key = "backup_import") {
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
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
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
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun KpiMetricCell(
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
private fun KpiDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(WodColors.Line)
    )
}
