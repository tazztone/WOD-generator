package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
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
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseGuideEntry
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.WorkoutGuide
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.ui.components.CustomExerciseModal
import com.wodgen.ultimate.ui.components.ExerciseAnimationThumbnail
import com.wodgen.ultimate.ui.components.GuideBadge
import com.wodgen.ultimate.ui.components.TappableTermBadge
import com.wodgen.ultimate.ui.components.ThumbnailAnimationScope
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.theme.DisplayFont
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

enum class GuideTab { EXERCISES, STYLES }

private val PATTERN_ORDER = listOf("Squat", "Hinge", "Push", "Pull", "Core", "Cardio")
private val EQUIPMENT_ORDER = listOf("Bodyweight", "Barbell", "Dumbbell", "Kettlebell", "PullupBar", "Rings", "Box", "JumpRope", "Machine")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuideScreen(
    exercises: List<Exercise>,
    exerciseGuides: Map<String, ExerciseGuideEntry>,
    lang: String,
    activeTab: GuideTab,
    onSelectTab: (GuideTab) -> Unit,
    onSelectExercise: (Exercise) -> Unit,
    onShowTerm: (String) -> Unit = {},
    onSaveCustomExercise: ((Exercise) -> Unit)? = null,
    onDeleteCustomExercise: ((String) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val workoutGuide = remember(lang) { WorkoutGuide.get(lang) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedMode by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPattern by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedEquipment by rememberSaveable { mutableStateOf<String?>(null) }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var customModalOpen by remember { mutableStateOf(false) }
    var editingCustom by remember { mutableStateOf<Exercise?>(null) }

    if (customModalOpen && onSaveCustomExercise != null) {
        CustomExerciseModal(
            open = true,
            editing = editingCustom,
            lang = lang,
            onSave = onSaveCustomExercise,
            onDelete = onDeleteCustomExercise,
            onDismiss = {
                customModalOpen = false
                editingCustom = null
            }
        )
    }

    val activeFilterCount = (if (selectedMode != null) 1 else 0) +
        (if (selectedPattern != null) 1 else 0) +
        (if (selectedEquipment != null) 1 else 0)
    val hasAnyFilter = activeFilterCount > 0 || searchQuery.isNotBlank()

    val clearAllFilters: () -> Unit = {
        searchQuery = ""
        selectedMode = null
        selectedPattern = null
        selectedEquipment = null
    }

    val filteredExercises = remember(exercises, exerciseGuides, lang, searchQuery, selectedMode, selectedPattern, selectedEquipment) {
        val q = searchQuery.trim().lowercase()
        exercises.filter { ex ->
            if (selectedMode != null && selectedMode !in ex.modes) return@filter false
            if (selectedPattern != null && ex.pattern != selectedPattern) return@filter false
            if (selectedEquipment != null && ex.equipment != selectedEquipment) return@filter false
            if (q.isEmpty()) return@filter true
            val localizedName = EngineUtils.getExerciseName(ex, lang).lowercase()
            val enName = ex.name.lowercase()
            val pat = (ui.patternNames[ex.pattern] ?: ex.pattern).lowercase()
            val eq = (ui.equipmentNames[ex.equipment] ?: ex.equipment).lowercase()
            val summary = exerciseGuides[ex.id]?.summary?.lowercase().orEmpty()
            q in localizedName || q in enName || q in pat || q in eq || q in summary
        }.sortedBy { EngineUtils.getExerciseName(it, lang).lowercase() }
    }

    val exerciseListState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Compact segmented switcher: Exercises (count) | Styles & Terms
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WodColors.Panel)
                    .border(1.dp, WodColors.Line, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    GuideTab.EXERCISES to "${ui.guideExercisesTab} (${filteredExercises.size})",
                    GuideTab.STYLES to ui.guideStylesTab
                ).forEach { (tab, label) ->
                    val active = activeTab == tab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .semantics {
                                role = Role.Tab
                                selected = active
                            }
                            .clickable { onSelectTab(tab) }
                            .testTag("guide_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) WodColors.PanelHover else WodColors.Panel,
                        border = if (active) BorderStroke(1.dp, accent.border) else null
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) accent.primary else WodColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (activeTab == GuideTab.EXERCISES) {
                // Unified compact Search + Filter Toggle row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactSearchBar(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = ui.guideSearchHint,
                        clearDescription = ui.close,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("guide_search_input")
                    )

                    val filterHighlighted = filtersExpanded || activeFilterCount > 0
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
                                contentDescription = "Filters"
                            }
                            .clickable { filtersExpanded = !filtersExpanded }
                            .testTag("guide_filter_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = if (filterHighlighted) accent.primary else WodColors.InkMuted,
                                modifier = Modifier.size(19.dp)
                            )
                            if (activeFilterCount > 0) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(accent.primary)
                                ) {
                                    Text(
                                        text = "$activeFilterCount",
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = WodColors.Canvas
                                    )
                                }
                            }
                        }
                    }

                    if (onSaveCustomExercise != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.soft,
                            border = BorderStroke(1.dp, accent.border),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .semantics {
                                    role = Role.Button
                                    contentDescription = c.newCustomExercise
                                }
                                .clickable {
                                    editingCustom = null
                                    customModalOpen = true
                                }
                                .testTag("guide_new_custom_exercise_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = c.newCustomExercise,
                                    tint = accent.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Expandable compact Filter Tray (Mode + Pattern + Equipment)
                AnimatedVisibility(
                    visible = filtersExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WodColors.Panel,
                        border = BorderStroke(1.dp, WodColors.LineStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Mode row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChipItem(
                                    label = ui.allModes,
                                    selected = selectedMode == null,
                                    onClick = { selectedMode = null },
                                    tag = "guide_mode_all"
                                )
                                FilterChipItem(
                                    label = ui.modeWod,
                                    selected = selectedMode == "wod",
                                    onClick = { selectedMode = if (selectedMode == "wod") null else "wod" },
                                    tag = "guide_mode_wod"
                                )
                                FilterChipItem(
                                    label = ui.modeStrength,
                                    selected = selectedMode == "strength",
                                    onClick = { selectedMode = if (selectedMode == "strength") null else "strength" },
                                    tag = "guide_mode_strength"
                                )
                                if (hasAnyFilter) {
                                    Spacer(Modifier.width(4.dp))
                                    CompactResetPill(
                                        label = ui.guideResetFilters,
                                        onClick = clearAllFilters
                                    )
                                }
                            }

                            // Pattern row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChipItem(
                                    label = ui.guideAllFilter,
                                    selected = selectedPattern == null,
                                    onClick = { selectedPattern = null },
                                    tag = "guide_pattern_all"
                                )
                                PATTERN_ORDER.forEach { pattern ->
                                    FilterChipItem(
                                        label = ui.patternNames[pattern] ?: pattern,
                                        selected = selectedPattern == pattern,
                                        onClick = { selectedPattern = if (selectedPattern == pattern) null else pattern },
                                        tag = "guide_pattern_${pattern.lowercase()}"
                                    )
                                }
                            }

                            // Equipment row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChipItem(
                                    label = ui.guideAllFilter,
                                    selected = selectedEquipment == null,
                                    onClick = { selectedEquipment = null },
                                    tag = "guide_equipment_all"
                                )
                                EQUIPMENT_ORDER.forEach { equip ->
                                    FilterChipItem(
                                        label = ui.equipmentNames[equip] ?: equip,
                                        selected = selectedEquipment == equip,
                                        onClick = { selectedEquipment = if (selectedEquipment == equip) null else equip },
                                        tag = "guide_equipment_${equip.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Active-filter summary strip (shown only when collapsed and filtered)
                AnimatedVisibility(
                    visible = !filtersExpanded && activeFilterCount > 0,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            selectedMode?.let { mode ->
                                ActiveFilterPill(
                                    label = if (mode == "strength") ui.modeStrength else ui.modeWod,
                                    onClear = { selectedMode = null }
                                )
                            }
                            selectedPattern?.let { pattern ->
                                ActiveFilterPill(
                                    label = ui.patternNames[pattern] ?: pattern,
                                    onClear = { selectedPattern = null }
                                )
                            }
                            selectedEquipment?.let { equip ->
                                ActiveFilterPill(
                                    label = ui.equipmentNames[equip] ?: equip,
                                    onClear = { selectedEquipment = null }
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        CompactResetPill(
                            label = ui.guideResetFilters,
                            onClick = clearAllFilters
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (filteredExercises.isEmpty()) {
                    WodCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = ui.guideNoExerciseMatch,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WodColors.InkMuted
                            )
                            WodButton(
                                onClick = clearAllFilters,
                                variant = WodButtonVariant.SECONDARY
                            ) {
                                Text(ui.guideResetFilters, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else {
                    ThumbnailAnimationScope(isScrolling = exerciseListState.isScrollInProgress) {
                        LazyColumn(
                            state = exerciseListState,
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 20.dp)
                        ) {
                            items(filteredExercises, key = { it.id }) { ex ->
                                val entry = exerciseGuides[ex.id]
                                ExerciseCatalogCard(
                                    exercise = ex,
                                    summary = entry?.summary.orEmpty(),
                                    lang = lang,
                                    onClick = { onSelectExercise(ex) },
                                    onEditCustom = if (ex.isCustom && onSaveCustomExercise != null) {
                                        {
                                            editingCustom = ex
                                            customModalOpen = true
                                        }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(workoutGuide.styles, key = { it.id }) { style ->
                        WodCard(modifier = Modifier.testTag("guide_style_${style.id.lowercase().replace(" ", "_")}")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = style.title,
                                    fontFamily = DisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = WodColors.Ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                GuideBadge(
                                    text = style.badge,
                                    textColor = accent.primary,
                                    bgColor = accent.soft,
                                    borderColor = accent.border
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = style.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WodColors.Ink
                            )
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WodColors.Canvas,
                                border = BorderStroke(1.dp, WodColors.Line),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = ui.guideHowItWorks,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WodColors.Rest
                                    )
                                    Text(
                                        text = style.howItWorks,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WodColors.InkMuted
                                    )
                                }
                            }
                        }
                    }

                    item(key = "strength_quick_reference") {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = WodColors.Line)
                            WodCard(modifier = Modifier.testTag("guide_strength_quick_card")) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ui.guideStrengthQuickTitle,
                                        fontFamily = DisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                        color = WodColors.Ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TappableTermBadge(
                                        text = ui.goalLabel,
                                        contentDescription = "${ui.goalLabel} ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.STRENGTH_GOALS) },
                                        textColor = accent.primary,
                                        bgColor = accent.soft,
                                        borderColor = accent.border
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StrengthGenerator.GOALS.forEach { goalKey ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = WodColors.Canvas,
                                            border = BorderStroke(1.dp, WodColors.Line),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = ui.goalShortNames[goalKey] ?: goalKey,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = WodColors.Ink
                                                )
                                                Text(
                                                    text = ui.goalSubtitles[goalKey].orEmpty(),
                                                    fontFamily = MonoFont,
                                                    fontSize = 11.sp,
                                                    color = WodColors.InkMuted
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TappableTermBadge(
                                        text = ui.splitLabel,
                                        contentDescription = "${ui.splitLabel} ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.STRENGTH_SPLITS) },
                                        textColor = WodColors.InkMuted,
                                        bgColor = WodColors.Canvas,
                                        borderColor = WodColors.LineStrong
                                    )
                                    TappableTermBadge(
                                        text = "RPE",
                                        contentDescription = "RPE ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.RPE) },
                                        textColor = WodColors.InkMuted,
                                        bgColor = WodColors.Canvas,
                                        borderColor = WodColors.LineStrong
                                    )
                                    TappableTermBadge(
                                        text = ui.supersetAccessories,
                                        contentDescription = "${ui.supersetAccessories} ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.SUPERSETS) },
                                        textColor = WodColors.InkMuted,
                                        bgColor = WodColors.Canvas,
                                        borderColor = WodColors.LineStrong
                                    )
                                    TappableTermBadge(
                                        text = ui.optionalEmphasisLabel,
                                        contentDescription = "${ui.optionalEmphasisLabel} ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.MUSCLE_EMPHASIS) },
                                        textColor = WodColors.InkMuted,
                                        bgColor = WodColors.Canvas,
                                        borderColor = WodColors.LineStrong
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

@Composable
internal fun CompactSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearDescription: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalModeAccent.current
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WodColors.Panel,
        border = BorderStroke(1.dp, if (isFocused) accent.border else WodColors.LineStrong),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = if (value.isNotEmpty()) 2.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = if (isFocused) accent.primary else WodColors.InkMuted,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WodColors.InkDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = WodColors.Ink),
                    cursorBrush = SolidColor(accent.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = clearDescription,
                        tint = WodColors.InkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (selected) accent.soft else WodColors.Canvas,
            border = BorderStroke(1.dp, if (selected) accent.border else WodColors.Line)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent.primary else WodColors.InkMuted,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ActiveFilterPill(
    label: String,
    onClear: () -> Unit
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClear)
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = accent.soft,
            border = BorderStroke(1.dp, accent.border)
        ) {
            Row(
                modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.primary,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactResetPill(
    label: String,
    onClick: () -> Unit
) {
    val accent = LocalModeAccent.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent.primary,
            maxLines = 1
        )
    }
}

@Composable
private fun ExerciseCatalogCard(
    exercise: Exercise,
    summary: String,
    lang: String,
    onClick: () -> Unit,
    onEditCustom: (() -> Unit)? = null
) {
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val patternLabel = ui.patternNames[exercise.pattern] ?: exercise.pattern
    val equipLabel = ui.equipmentNames[exercise.equipment] ?: exercise.equipment
    val intensityLabel = ui.intensityNames[exercise.intensity] ?: exercise.intensity

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WodColors.Panel,
        border = BorderStroke(1.dp, if (exercise.isCustom) accent.border else WodColors.Line),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("guide_exercise_${exercise.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExerciseAnimationThumbnail(
                exerciseId = exercise.id,
                size = 66.dp,
                cornerRadius = 11.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = EngineUtils.getExerciseName(exercise, lang),
                        style = MaterialTheme.typography.titleMedium,
                        color = WodColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (exercise.isCustom) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = accent.soft,
                            border = BorderStroke(1.dp, accent.border)
                        ) {
                            Text(
                                text = c.customExerciseBadge,
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = accent.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if ("skill" in exercise.tags) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = WodColors.Amber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, WodColors.Amber.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = ui.guideSkillBadge.uppercase(),
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = WodColors.Amber,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$patternLabel · $equipLabel",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = WodColors.InkDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text("·", color = WodColors.InkDim, fontSize = 11.sp)
                    Text(
                        text = intensityLabel,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = when (exercise.intensity) {
                            "VeryHigh" -> WodColors.Coral
                            "High" -> WodColors.Amber
                            else -> WodColors.InkDim
                        },
                        maxLines = 1
                    )
                }
            }

            if (onEditCustom != null) {
                IconButton(
                    onClick = onEditCustom,
                    modifier = Modifier.testTag("guide_edit_custom_${exercise.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = c.editCustomExercise,
                        tint = accent.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = ui.guideExerciseInfoLabel,
                    tint = WodColors.InkDim,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
