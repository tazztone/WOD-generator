package com.wodgen.ultimate.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseGuideEntry
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.WorkoutGuide
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.animation.ExerciseAnimationCatalog
import com.wodgen.ultimate.ui.components.GuideBadge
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

@Composable
fun GuideScreen(
    exercises: List<Exercise>,
    exerciseGuides: Map<String, ExerciseGuideEntry>,
    lang: String,
    activeTab: GuideTab,
    onSelectTab: (GuideTab) -> Unit,
    onSelectExercise: (Exercise) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val ui = LocalesUi.get(lang)
    val accent = LocalModeAccent.current
    val workoutGuide = remember(lang) { WorkoutGuide.get(lang) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedMode by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPattern by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedEquipment by rememberSaveable { mutableStateOf<String?>(null) }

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

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = ui.guideTitle,
                style = MaterialTheme.typography.displayMedium,
                color = WodColors.Ink
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = ui.guideSub,
                style = MaterialTheme.typography.bodyMedium,
                color = WodColors.InkMuted
            )
            Spacer(Modifier.height(14.dp))

            // Segmented switcher: Exercises vs Styles & Terms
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
                    GuideTab.EXERCISES to ui.guideExercisesTab,
                    GuideTab.STYLES to ui.guideStylesTab
                ).forEach { (tab, label) ->
                    val active = activeTab == tab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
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

            Spacer(Modifier.height(14.dp))

            if (activeTab == GuideTab.EXERCISES) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(ui.guideSearchHint, color = WodColors.InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = WodColors.InkMuted, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = ui.close, tint = WodColors.InkMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent.border,
                        unfocusedBorderColor = WodColors.LineStrong,
                        focusedTextColor = WodColors.Ink,
                        unfocusedTextColor = WodColors.Ink,
                        cursorColor = accent.primary,
                        focusedContainerColor = WodColors.Panel,
                        unfocusedContainerColor = WodColors.Panel
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guide_search_input")
                )

                Spacer(Modifier.height(10.dp))

                // Mode filter chips (All / WOD / Strength)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                }

                Spacer(Modifier.height(8.dp))

                // Pattern chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                Spacer(Modifier.height(8.dp))

                // Equipment chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredExercises.size} ${ui.movementsCount}",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = WodColors.InkDim
                    )
                    if (searchQuery.isNotEmpty() || selectedMode != null || selectedPattern != null || selectedEquipment != null) {
                        WodButton(
                            onClick = {
                                searchQuery = ""
                                selectedMode = null
                                selectedPattern = null
                                selectedEquipment = null
                            },
                            variant = WodButtonVariant.GHOST,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(ui.guideResetFilters, style = MaterialTheme.typography.labelMedium, color = accent.primary)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (filteredExercises.isEmpty()) {
                    WodCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = ui.guideNoExerciseMatch,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WodColors.InkMuted
                            )
                            WodButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedMode = null
                                    selectedPattern = null
                                    selectedEquipment = null
                                },
                                variant = WodButtonVariant.SECONDARY
                            ) {
                                Text(ui.guideResetFilters, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredExercises, key = { it.id }) { ex ->
                            val entry = exerciseGuides[ex.id]
                            ExerciseCatalogCard(
                                exercise = ex,
                                summary = entry?.summary.orEmpty(),
                                lang = lang,
                                onClick = { onSelectExercise(ex) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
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
                                    fontSize = 26.sp,
                                    color = WodColors.Ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                GuideBadge(
                                    text = style.badge,
                                    textColor = WodColors.Volt,
                                    bgColor = WodColors.VoltSoft,
                                    borderColor = WodColors.VoltBorder
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = style.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WodColors.Ink
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WodColors.Canvas,
                                border = BorderStroke(1.dp, WodColors.Line),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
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

                    item(key = "terms_header") {
                        Column(modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) {
                            HorizontalDivider(color = WodColors.Line)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = ui.guideCoreTermsTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = WodColors.Ink
                            )
                        }
                    }

                    items(workoutGuide.terms, key = { it.id }) { term ->
                        WodCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = term.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WodColors.Ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                GuideBadge(
                                    text = term.badge,
                                    textColor = WodColors.InkMuted,
                                    bgColor = WodColors.Canvas,
                                    borderColor = WodColors.LineStrong
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = term.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.InkMuted
                            )
                        }
                    }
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
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.soft else WodColors.Panel,
        border = BorderStroke(1.dp, if (selected) accent.border else WodColors.Line),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent.primary else WodColors.InkMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ExerciseCatalogCard(
    exercise: Exercise,
    summary: String,
    lang: String,
    onClick: () -> Unit
) {
    val ui = LocalesUi.get(lang)
    val patternLabel = ui.patternNames[exercise.pattern] ?: exercise.pattern
    val equipLabel = ui.equipmentNames[exercise.equipment] ?: exercise.equipment
    val intensityLabel = ui.intensityNames[exercise.intensity] ?: exercise.intensity

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WodColors.Panel,
        border = BorderStroke(1.dp, WodColors.Line),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("guide_exercise_${exercise.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = EngineUtils.getExerciseName(exercise, lang),
                        style = MaterialTheme.typography.titleMedium,
                        color = WodColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (ExerciseAnimationCatalog.hasAnimation(exercise.id)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = WodColors.VoltSoft,
                            border = BorderStroke(1.dp, WodColors.VoltBorder),
                            modifier = Modifier.testTag("guide_anim_indicator_${exercise.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = ui.animDemoBadge,
                                tint = WodColors.Volt,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                    if ("skill" in exercise.tags) {
                        Text(
                            text = ui.guideSkillBadge.uppercase(),
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = WodColors.Amber
                        )
                    }
                }
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = WodColors.InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$patternLabel · $equipLabel",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = WodColors.InkDim
                    )
                    Text("·", color = WodColors.InkDim)
                    Text(
                        text = intensityLabel,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = when (exercise.intensity) {
                            "VeryHigh" -> WodColors.Coral
                            "High" -> WodColors.Amber
                            else -> WodColors.InkDim
                        }
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = ui.guideExerciseInfoLabel,
                tint = WodColors.InkDim,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
