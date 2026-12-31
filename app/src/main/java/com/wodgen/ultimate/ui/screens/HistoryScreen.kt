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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.WeeklyLoadSummary
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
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

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    savedWorkouts: List<Workout>,
    weeklyLoadSummary: WeeklyLoadSummary = WeeklyLoadSummary(),
    activeMode: TrainingMode = TrainingMode.WOD,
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

    editingEntry?.let { entry ->
        EditHistoryEntryModal(
            entry = entry,
            t = t,
            ui = ui,
            onDismiss = { editingEntry = null },
            onSave = { score, notes, isPR ->
                onUpdateEntry(entry.id, score, notes, isPR)
                editingEntry = null
            }
        )
    }

    renamingWorkout?.let { w ->
        RenameSavedWorkoutModal(
            workout = w,
            t = t,
            ui = ui,
            onDismiss = { renamingWorkout = null },
            onSave = { title ->
                onRenameSaved(w.id, title)
                renamingWorkout = null
            }
        )
    }

    pendingDeleteEntry?.let { entry ->
        ConfirmDangerModal(
            open = true,
            title = ui.deleteConfirmTitle,
            subtitle = ui.deleteConfirmSub,
            confirmLabel = ui.delete,
            cancelLabel = t.cancel,
            closeDescription = ui.close,
            onConfirm = {
                onDeleteEntry(entry.id)
                pendingDeleteEntry = null
            },
            onDismiss = { pendingDeleteEntry = null }
        )
    }

    pendingDeleteSaved?.let { w ->
        ConfirmDangerModal(
            open = true,
            title = ui.deleteConfirmTitle,
            subtitle = ui.deleteConfirmSub,
            confirmLabel = ui.delete,
            cancelLabel = t.cancel,
            closeDescription = ui.close,
            onConfirm = {
                onDeleteSaved(w)
                pendingDeleteSaved = null
            },
            onDismiss = { pendingDeleteSaved = null }
        )
    }

    ConfirmDangerModal(
        open = showClearConfirm,
        title = ui.clearHistoryTitle,
        subtitle = t.confirmClear,
        confirmLabel = t.clear,
        cancelLabel = t.cancel,
        closeDescription = ui.close,
        onConfirm = {
            onClearHistory()
            showClearConfirm = false
        },
        onDismiss = { showClearConfirm = false }
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Single-Row 4-Stat Telemetry Bar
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
                            WodCard(contentPadding = PaddingValues(vertical = 28.dp, horizontal = 18.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(accent.soft)
                                            .border(1.dp, accent.border, CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = accent.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Text(
                                        text = t.noLogs,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WodColors.Ink,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            Icons.Default.Insights to ui.emptyLogbookWeeklyHint,
                                            Icons.Default.LocalFireDepartment to ui.emptyLogbookStreaksHint,
                                            Icons.Default.EmojiEvents to ui.emptyLogbookPrsHint
                                        ).forEach { (icon, label) ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = WodColors.Canvas,
                                                border = BorderStroke(1.dp, WodColors.Line),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = null,
                                                        tint = WodColors.InkMuted,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WodColors.InkMuted,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    WodButton(
                                        onClick = onBack,
                                        variant = WodButtonVariant.PRIMARY,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (activeMode == TrainingMode.STRENGTH) {
                                                ui.generateFirstStrength
                                            } else {
                                                ui.generateFirstWod
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                            HistoryEntryCard(
                                entry = entry,
                                lang = lang,
                                ui = ui,
                                c = c,
                                onEdit = { editingEntry = entry },
                                onDelete = { pendingDeleteEntry = entry },
                                onPreview = { onPreviewWorkout(entry.toWorkout()) },
                                onCritique = { onCritiqueWorkout(entry.toWorkout()) },
                                onStart = { onStartWorkout(entry.toWorkout()) }
                            )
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
                        SavedBlueprintCard(
                            workout = w,
                            lang = lang,
                            t = t,
                            ui = ui,
                            c = c,
                            onRename = { renamingWorkout = w },
                            onDelete = { pendingDeleteSaved = w },
                            onStart = { onStartWorkout(w) },
                            onEditBlueprint = { onEditBlueprint(w) },
                            onCritique = { onCritiqueWorkout(w) },
                            onPreview = { onPreviewWorkout(w) }
                        )
                    }
                }
            }

            // BACKUP TAB
            if (activeTab == "backup") {
                item(key = "backup_export") {
                    val stamp = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
                    BackupExportCard(
                        ui = ui,
                        hasHistory = history.isNotEmpty(),
                        onExportJson = { exportJsonLauncher.launch("wod-gen-backup-$stamp.json") },
                        onExportCsv = { exportCsvLauncher.launch("wod-gen-history-$stamp.csv") }
                    )
                }

                item(key = "backup_import") {
                    BackupImportCard(
                        ui = ui,
                        importError = importError,
                        onImportJson = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
