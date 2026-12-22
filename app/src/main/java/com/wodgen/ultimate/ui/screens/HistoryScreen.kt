package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.R
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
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

private fun computeStreakDays(history: List<HistoryEntry>): Int {
    if (history.isEmpty()) return 0
    val dayKeys = history.mapNotNull { entry ->
        val raw = entry.date.ifEmpty { entry.timestamp }
        if (raw.length >= 10) raw.take(10) else null
    }.toSet()
    if (dayKeys.isEmpty()) return 0

    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    if (fmt.format(cal.time) !in dayKeys) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    var streak = 0
    while (fmt.format(cal.time) in dayKeys) {
        streak++
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    return streak
}

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    savedWorkouts: List<Workout>,
    lang: String,
    exportJson: () -> String,
    exportCsv: () -> String,
    onImportJson: (String) -> Boolean,
    onUpdateEntry: (id: String, score: String, notes: String, isPR: Boolean) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onDeleteSaved: (Workout) -> Unit,
    onRenameSaved: (id: String, title: String) -> Unit,
    onPreviewWorkout: (Workout) -> Unit,
    onStartWorkout: (Workout) -> Unit,
    onClearHistory: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = Locales.get(lang)
    var activeTab by remember { mutableStateOf("history") }
    var searchQuery by remember { mutableStateOf("") }
    var templateFilter by remember { mutableStateOf("All") }
    var prOnly by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var renamingWorkout by remember { mutableStateOf<Workout?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }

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
                onNotify(if (ok) "JSON backup saved." else "Could not export backup.")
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
                onNotify(if (ok) "CSV history exported." else "Could not export CSV.")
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
                            readBoundedUtf8(stream, com.wodgen.ultimate.storage.WodStorage.MAX_BACKUP_BYTES)
                        }
                    }.getOrNull()
                }
                if (content == null) {
                    importError = "Unable to read file or file exceeds 5 MB limit."
                    return@launch
                }
                val ok = onImportJson(content)
                if (!ok) {
                    importError = "Invalid or empty backup file. Please select a JSON export created by WOD Gen."
                }
            }
        }
    }

    val totalMinutes = remember(history) { (history.sumOf { it.timeTaken } / 60.0).toInt() }
    val prCount = remember(history) { history.count { it.isPR } }
    val streakDays = remember(history) { computeStreakDays(history) }

    val filteredHistory = remember(history, searchQuery, templateFilter, prOnly, lang) {
        val q = searchQuery.trim().lowercase()
        history.filter { entry ->
            if (templateFilter != "All" && entry.template != templateFilter) return@filter false
            if (prOnly && !entry.isPR) return@filter false
            if (q.isEmpty()) return@filter true
            val exText = entry.exercises.joinToString(" ") { EngineUtils.getExerciseName(it.exercise, lang) }.lowercase()
            entry.template.lowercase().contains(q) ||
                entry.score.lowercase().contains(q) ||
                entry.notes.lowercase().contains(q) ||
                (entry.title?.lowercase()?.contains(q) == true) ||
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
            title = "Edit Logged Entry"
        ) {
            Text("Score", style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = scoreDraft,
                onValueChange = { scoreDraft = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont, color = WodColors.Ink),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WodColors.VoltBorder,
                    unfocusedBorderColor = WodColors.LineStrong,
                    focusedContainerColor = WodColors.Canvas,
                    unfocusedContainerColor = WodColors.Canvas,
                    cursorColor = WodColors.Volt
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Text("Notes", style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = notesDraft,
                onValueChange = { notesDraft = it },
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WodColors.VoltBorder,
                    unfocusedBorderColor = WodColors.Line,
                    focusedContainerColor = WodColors.Canvas,
                    unfocusedContainerColor = WodColors.Canvas,
                    focusedTextColor = WodColors.Ink,
                    unfocusedTextColor = WodColors.Ink,
                    cursorColor = WodColors.Volt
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
                    .clickable { prDraft = !prDraft },
                shape = RoundedCornerShape(12.dp),
                color = if (prDraft) WodColors.VoltSoft else WodColors.Canvas,
                border = BorderStroke(1.dp, if (prDraft) WodColors.VoltBorder else WodColors.Line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.personal_record), style = MaterialTheme.typography.labelLarge, color = if (prDraft) WodColors.Volt else WodColors.InkMuted)
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = if (prDraft) WodColors.Volt else WodColors.InkMuted, modifier = Modifier.size(16.dp))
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
                    Text(stringResource(R.string.save_changes))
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
            title = "Rename Saved Workout"
        ) {
            OutlinedTextField(
                value = titleDraft,
                onValueChange = { if (it.length <= 60) titleDraft = it },
                placeholder = { Text("e.g. Hero Chipper", color = WodColors.InkDim) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WodColors.VoltBorder,
                    unfocusedBorderColor = WodColors.LineStrong,
                    focusedContainerColor = WodColors.Canvas,
                    unfocusedContainerColor = WodColors.Canvas,
                    focusedTextColor = WodColors.Ink,
                    unfocusedTextColor = WodColors.Ink,
                    cursorColor = WodColors.Volt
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
                    Text(stringResource(R.string.save_name))
                }
            }
        }
    }

    // Clear history confirm
    WodModal(
        open = showClearConfirm,
        onDismiss = { showClearConfirm = false },
        title = "Clear Workout History",
        subtitle = t.confirmClear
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
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(t.logbook, style = MaterialTheme.typography.displayMedium, color = WodColors.Ink)
                    Text(stringResource(R.string.logbook_subtitle), style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
                }
                if (activeTab == "history" && history.isNotEmpty()) {
                    IconButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = t.clear, tint = WodColors.Coral, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // KPI Strip
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile("Sessions", history.size.toString(), Modifier.weight(1f))
                    KpiTile("Minutes", totalMinutes.toString(), Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile("Personal Records", prCount.toString(), Modifier.weight(1f))
                    KpiTile("Day Streak", streakDays.toString(), Modifier.weight(1f))
                }
            }

            // Segmented tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WodColors.Panel)
                    .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "history" to t.history,
                    "saved" to "${t.saved} (${savedWorkouts.size})",
                    "backup" to "Backup"
                ).forEach { (id, label) ->
                    val active = activeTab == id
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { activeTab = id },
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) WodColors.PanelHover else WodColors.Panel,
                        border = if (active) BorderStroke(1.dp, WodColors.VoltBorder) else null
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) WodColors.Volt else WodColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // HISTORY TAB
            if (activeTab == "history") {
                if (history.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search movement, score, or notes...", color = WodColors.InkDim) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = WodColors.InkDim, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WodColors.VoltBorder,
                            unfocusedBorderColor = WodColors.Line,
                            focusedContainerColor = WodColors.Panel,
                            unfocusedContainerColor = WodColors.Panel,
                            focusedTextColor = WodColors.Ink,
                            unfocusedTextColor = WodColors.Ink,
                            cursorColor = WodColors.Volt
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WodDropdown(
                            selected = templateFilter,
                            options = TEMPLATE_FILTERS.map { it to (if (it == "All") "All Templates" else it) },
                            onSelect = { templateFilter = it },
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { prOnly = !prOnly },
                            shape = RoundedCornerShape(12.dp),
                            color = if (prOnly) WodColors.VoltSoft else WodColors.Panel,
                            border = BorderStroke(1.dp, if (prOnly) WodColors.VoltBorder else WodColors.Line)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = if (prOnly) WodColors.Volt else WodColors.InkMuted, modifier = Modifier.size(16.dp))
                                Text("PRs Only", style = MaterialTheme.typography.labelMedium, color = if (prOnly) WodColors.Volt else WodColors.InkMuted)
                            }
                        }
                    }
                }

                when {
                    history.isEmpty() -> {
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
                                    Text("Generate your first WOD")
                                }
                            }
                        }
                    }
                    filteredHistory.isEmpty() -> {
                        WodCard(contentPadding = PaddingValues(vertical = 30.dp, horizontal = 20.dp)) {
                            Text(
                                text = "No logged workouts match your filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WodColors.InkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    else -> {
                        filteredHistory.forEach { entry ->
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
                                            Text(
                                                text = entry.title?.takeIf { it.isNotBlank() } ?: entry.template,
                                                fontFamily = MonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = WodColors.Volt
                                            )
                                            if (entry.timeTaken > 0) {
                                                Text("· ${formatSec(entry.timeTaken)}", fontFamily = MonoFont, fontSize = 12.sp, color = WodColors.InkMuted)
                                            }
                                            if (entry.isPR) {
                                                Text("· PR", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = WodColors.Volt)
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
                                            Icon(Icons.Default.Edit, contentDescription = "Edit entry", tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete entry", tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WodButton(
                                        onClick = { onPreviewWorkout(entry.toWorkout()) },
                                        variant = WodButtonVariant.GHOST,
                                        minHeight = 40.dp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("View", style = MaterialTheme.typography.labelMedium)
                                    }
                                    WodButton(
                                        onClick = { onStartWorkout(entry.toWorkout()) },
                                        variant = WodButtonVariant.SECONDARY,
                                        minHeight = 40.dp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("Run Again", style = MaterialTheme.typography.labelMedium)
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
                } else {
                    savedWorkouts.forEach { w ->
                        WodCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = w.title?.takeIf { it.isNotBlank() } ?: w.template,
                                        fontFamily = DisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp,
                                        color = WodColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${w.template} · ${w.timeCap} min")
                                            if (w.rounds != null) append(" · ${w.rounds} rds")
                                        },
                                        fontFamily = MonoFont,
                                        fontSize = 12.sp,
                                        color = WodColors.InkMuted
                                    )
                                }
                                Row {
                                    IconButton(onClick = { renamingWorkout = w }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename saved workout", tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteSaved(w) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete saved workout", tint = WodColors.InkDim, modifier = Modifier.size(18.dp))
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WodButton(
                                    onClick = { onStartWorkout(w) },
                                    variant = WodButtonVariant.SECONDARY,
                                    minHeight = 44.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(t.startWorkout, style = MaterialTheme.typography.labelMedium)
                                }
                                WodButton(
                                    onClick = { onPreviewWorkout(w) },
                                    variant = WodButtonVariant.GHOST,
                                    minHeight = 44.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = "View workout", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // BACKUP TAB
            if (activeTab == "backup") {
                val stamp = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
                WodCard {
                    Text("Export Local Data", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = WodColors.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Save a complete JSON snapshot of your config, history, saved workouts, and lift PRs, or export your logbook as a spreadsheet-ready CSV.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted
                    )
                    Spacer(Modifier.height(14.dp))
                    WodButton(
                        onClick = { exportJsonLauncher.launch("wod-gen-backup-$stamp.json") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Download JSON Backup")
                    }
                    Spacer(Modifier.height(10.dp))
                    WodButton(
                        onClick = { exportCsvLauncher.launch("wod-gen-history-$stamp.csv") },
                        variant = WodButtonVariant.SECONDARY,
                        enabled = history.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Export History CSV")
                    }
                }

                WodCard {
                    Text("Restore JSON Backup", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = WodColors.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Import a previously exported WOD Gen JSON file to restore settings, saved blueprints, history logs, and PR records on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted
                    )
                    Spacer(Modifier.height(14.dp))
                    WodButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        variant = WodButtonVariant.SECONDARY,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Choose Backup File")
                    }
                    importError?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = WodColors.Coral)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun KpiTile(label: String, value: String, modifier: Modifier = Modifier) {
    WodCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = WodColors.InkMuted)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = WodColors.Ink
        )
    }
}
