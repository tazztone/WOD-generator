package com.wodgen.ultimate.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.StrengthConfig
import com.wodgen.ultimate.data.StrengthSessionCheckpoint
import com.wodgen.ultimate.data.TermId
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.SplitProgram
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.BuildSubMode
import com.wodgen.ultimate.ui.ResumeCandidate
import com.wodgen.ultimate.ui.components.InfoTipButton
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.components.WodCard
import com.wodgen.ultimate.ui.components.WodDropdown
import com.wodgen.ultimate.ui.components.WodModal
import com.wodgen.ultimate.ui.components.WodSwitch
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.StrengthAccent
import com.wodgen.ultimate.ui.theme.WodAccent
import com.wodgen.ultimate.ui.theme.WodColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigScreen(
    config: WorkoutConfig,
    lang: String,
    validExercisesCount: Int,
    resumeCandidate: ResumeCandidate?,
    strengthResumeCandidate: StrengthSessionCheckpoint? = null,
    buildSubMode: BuildSubMode = BuildSubMode.AUTO,
    customDraft: Workout? = null,
    liveCustomCritique: WorkoutCritique? = null,
    allExercises: List<Exercise> = emptyList(),
    gymProfiles: List<EquipmentProfile> = EquipmentProfile.builtInDefaults(),
    suggestedNextSplitDays: Map<String, String> = emptyMap(),
    editingBlueprintId: String? = null,
    isExerciseSafe: (Exercise) -> Boolean = { true },
    lastWorkout: Workout? = null,
    onSelectMode: (TrainingMode) -> Unit,
    onSelectSubMode: (BuildSubMode) -> Unit = {},
    onUpdateConfig: ((WorkoutConfig) -> WorkoutConfig) -> Unit,
    onUpdateStrengthConfig: ((StrengthConfig) -> StrengthConfig) -> Unit,
    onSelectStrengthProgram: (SplitProgram) -> Unit = { prog -> onUpdateStrengthConfig { it.copy(split = prog.days.first()) } },
    onSelectStrengthSplit: (String) -> Unit = { split -> onUpdateStrengthConfig { it.copy(split = split) } },
    onSelectStrengthFocus: (String?) -> Unit = { area -> onUpdateStrengthConfig { it.copy(focusArea = area) } },
    onApplyEquipmentProfile: (String) -> Unit = {},
    onSaveNewEquipmentProfile: (String) -> Unit = {},
    onUpdateEquipmentProfile: (String) -> Unit = {},
    onDeleteEquipmentProfile: (String) -> Unit = {},
    onSaveCustomExercise: ((Exercise) -> Unit)? = null,
    onDeleteCustomExercise: ((String) -> Unit)? = null,
    onGenerate: () -> Unit,
    onReset: () -> Unit,
    onResumeWorkout: (Workout) -> Unit,
    onDismissCheckpoint: () -> Unit,
    onResumeStrengthSession: () -> Unit = {},
    onDismissStrengthCheckpoint: () -> Unit = {},
    onShowTerm: (String) -> Unit,
    onShowStyleInfo: (String) -> Unit,
    onShowExerciseInfo: (Exercise) -> Unit = {},
    onUpdateCustomDraft: ((Workout) -> Workout) -> Unit = {},
    onAddCustomExercise: (Exercise, Boolean) -> Unit = { _, _ -> },
    onRemoveCustomExercise: (Int) -> Unit = {},
    onClearCustomBuyIn: () -> Unit = {},
    onMoveCustomExercise: (Int, Int) -> Unit = { _, _ -> },
    onUpdateCustomExercise: (Int, (WorkoutExercise) -> WorkoutExercise) -> Unit = { _, _ -> },
    onUpdateCustomBuyInReps: (RepValue) -> Unit = {},
    onApplyCustomStarter: (String) -> Unit = {},
    onCloneWorkoutToCustom: (Workout) -> Unit = {},
    onClearCustomDraft: () -> Unit = {},
    onImportParsedWorkout: (ParsedWorkoutDraft, Boolean) -> Unit = { _, _ -> },
    onSaveEditingBlueprintInPlace: () -> Unit = {},
    onSaveEditingBlueprintAsCopy: () -> Unit = {},
    onCancelBlueprintEditing: () -> Unit = {},
    onInspectCustomCritique: () -> Unit = {},
    onPreviewCustomDraft: () -> Unit = {}
) {
    val t = Locales.get(lang)
    val ui = LocalesUi.get(lang)
    val c = LocalesCritique.get(lang)
    val accent = LocalModeAccent.current
    val activeMode = TrainingMode.fromId(config.mode)
    val canGenerate = validExercisesCount > 0
    val scrollState = rememberScrollState()
    var saveProfileModalOpen by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }
    var gearSafetyExpanded by rememberSaveable { mutableStateOf(false) }

    WodModal(
        open = saveProfileModalOpen,
        onDismiss = { saveProfileModalOpen = false },
        title = c.newProfileTitle,
        closeContentDescription = ui.close
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = newProfileName,
                onValueChange = { newProfileName = it.take(WodStorage.MAX_PROFILE_NAME_LEN) },
                placeholder = { Text(c.profileNameHint, color = WodColors.InkDim) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.border,
                    unfocusedBorderColor = WodColors.LineStrong,
                    focusedTextColor = WodColors.Ink,
                    unfocusedTextColor = WodColors.Ink,
                    cursorColor = accent.primary,
                    focusedContainerColor = WodColors.Canvas,
                    unfocusedContainerColor = WodColors.Canvas
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gym_profile_name_input")
            )
            WodButton(
                onClick = {
                    val trimmed = newProfileName.trim()
                    if (trimmed.isNotEmpty()) {
                        onSaveNewEquipmentProfile(trimmed)
                        newProfileName = ""
                        saveProfileModalOpen = false
                    }
                },
                enabled = newProfileName.trim().isNotEmpty(),
                minHeight = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gym_profile_confirm_save")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(c.saveProfileButton, style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    val contentMaxWidth = if (buildSubMode == BuildSubMode.CUSTOM) 1120.dp else 760.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = contentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Streamlined Mode + Auto/Custom header stack
            TrainingModeStrip(
                activeMode = activeMode,
                ui = ui,
                onSelectMode = onSelectMode
            )

            BuildSubModeStrip(
                activeSubMode = buildSubMode,
                autoLabel = c.subModeAuto,
                customLabel = c.subModeCustom,
                onSelectSubMode = onSelectSubMode
            )

            // Resumable WOD Timer Banner
            if (resumeCandidate != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = WodAccent.soft,
                    border = BorderStroke(1.dp, WodAccent.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ui.modeWod} · ${ui.sessionInProgress}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WodAccent.primary
                            )
                            Text(
                                text = "${resumeCandidate.workout.title ?: resumeCandidate.workout.template} · ${ui.roundWord} ${resumeCandidate.checkpoint.currentRound}",
                                style = MaterialTheme.typography.titleMedium,
                                color = WodColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        WodButton(
                            onClick = { onResumeWorkout(resumeCandidate.workout) },
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("resume_session_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(ui.resume, style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = onDismissCheckpoint) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = ui.dismissUnfinished,
                                tint = WodColors.InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Resumable Strength Session Banner
            if (strengthResumeCandidate != null) {
                val st = strengthResumeCandidate.state
                val splitLabel = ui.splitNames[st.split] ?: st.split
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StrengthAccent.soft,
                    border = BorderStroke(1.dp, StrengthAccent.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ui.modeStrength} · ${ui.sessionInProgress}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StrengthAccent.primary
                            )
                            Text(
                                text = "$splitLabel · ${String.format(ui.setsProgressFmt, st.completedSets, st.totalSets)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = WodColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        WodButton(
                            onClick = onResumeStrengthSession,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("resume_strength_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(ui.resume, style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = onDismissStrengthCheckpoint) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = ui.dismissUnfinished,
                                tint = WodColors.InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (buildSubMode == BuildSubMode.CUSTOM && customDraft != null) {
                CustomBuilderContent(
                    draft = customDraft,
                    config = config,
                    lang = lang,
                    allExercises = allExercises,
                    editingBlueprintId = editingBlueprintId,
                    isExerciseSafe = isExerciseSafe,
                    lastWorkout = lastWorkout,
                    onUpdateDraft = onUpdateCustomDraft,
                    onAddExercise = onAddCustomExercise,
                    onRemoveExercise = onRemoveCustomExercise,
                    onClearBuyIn = onClearCustomBuyIn,
                    onMoveExercise = onMoveCustomExercise,
                    onUpdateExercise = onUpdateCustomExercise,
                    onUpdateBuyInReps = onUpdateCustomBuyInReps,
                    onApplyStarter = onApplyCustomStarter,
                    onCloneWorkout = onCloneWorkoutToCustom,
                    onClearDraft = onClearCustomDraft,
                    onImportParsedWorkout = onImportParsedWorkout,
                    onSaveCustomExercise = onSaveCustomExercise,
                    onDeleteCustomExercise = onDeleteCustomExercise,
                    onSaveEditingBlueprintInPlace = onSaveEditingBlueprintInPlace,
                    onSaveEditingBlueprintAsCopy = onSaveEditingBlueprintAsCopy,
                    onCancelBlueprintEditing = onCancelBlueprintEditing,
                    onShowExerciseInfo = onShowExerciseInfo
                )
            } else {
                if (activeMode == TrainingMode.STRENGTH) {
                    StrengthConfigSection(
                        config = config,
                        t = t,
                        ui = ui,
                        suggestedNextSplitDays = suggestedNextSplitDays,
                        onUpdateConfig = onUpdateConfig,
                        onUpdateStrengthConfig = onUpdateStrengthConfig,
                        onSelectStrengthProgram = onSelectStrengthProgram,
                        onSelectStrengthSplit = onSelectStrengthSplit,
                        onSelectStrengthFocus = onSelectStrengthFocus,
                        onShowTerm = onShowTerm
                    )
                } else {
                    // WOD Mode: Duration & Movements sliders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WodCard(modifier = Modifier.weight(1f)) {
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
                                        fontSize = 24.sp,
                                        color = accent.primary
                                    )
                                    Text(
                                        text = " ${ui.minShort}",
                                        fontFamily = MonoFont,
                                        fontSize = 11.sp,
                                        color = WodColors.InkMuted,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            }
                            Slider(
                                value = config.duration.toFloat(),
                                onValueChange = { v ->
                                    val snapped = ((v / 5f).roundToInt() * 5).coerceIn(5, 120)
                                    onUpdateConfig { it.copy(duration = snapped) }
                                },
                                valueRange = 5f..120f,
                                colors = SliderDefaults.colors(
                                    thumbColor = accent.primary,
                                    activeTrackColor = accent.primary,
                                    inactiveTrackColor = WodColors.PanelHover
                                ),
                                modifier = Modifier
                                    .testTag("duration_slider")
                                    .semantics { contentDescription = "${t.duration}: ${config.duration} ${ui.minShort}" }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf("5m", "30m", "60m", "120m").forEach {
                                    Text(it, fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim)
                                }
                            }
                        }

                        WodCard(modifier = Modifier.weight(1f)) {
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
                                    fontSize = 24.sp,
                                    color = accent.primary
                                )
                            }
                            Slider(
                                value = config.numExercises.toFloat(),
                                onValueChange = { v ->
                                    onUpdateConfig { it.copy(numExercises = v.roundToInt().coerceIn(2, 12)) }
                                },
                                valueRange = 2f..12f,
                                steps = 9,
                                colors = SliderDefaults.colors(
                                    thumbColor = accent.primary,
                                    activeTrackColor = accent.primary,
                                    inactiveTrackColor = WodColors.PanelHover
                                ),
                                modifier = Modifier
                                    .testTag("movements_slider")
                                    .semantics { contentDescription = "${t.movements}: ${config.numExercises}" }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf("2", "5", "8", "12").forEach {
                                    Text(it, fontFamily = MonoFont, fontSize = 10.sp, color = WodColors.InkDim)
                                }
                            }
                        }
                    }

                    // Level, Workout Style & Focus
                    WodCard(contentPadding = PaddingValues(14.dp)) {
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

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.heightIn(min = 48.dp)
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.heightIn(min = 48.dp)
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
                                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                .padding(horizontal = 16.dp, vertical = 12.dp),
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

                // Collapsible Gym & Safety Summary Bar (Equipment Profiles + Gear Matrix + Injury Filters)
                val isGearExpanded = gearSafetyExpanded || !canGenerate
                val chevronRotation by animateFloatAsState(
                    targetValue = if (isGearExpanded) 180f else 0f,
                    label = "gearChevron"
                )
                val matchedProfile = gymProfiles.find { it.id == config.activeEquipmentProfileId && it.equipment == config.equipment }
                    ?: gymProfiles.find { it.equipment == config.equipment }
                val activeProfile = gymProfiles.find { it.id == config.activeEquipmentProfileId }
                val activeProfileModified = activeProfile != null && activeProfile.equipment != config.equipment
                val profileSummaryLabel = matchedProfile?.let { LocalesCritique.profileDisplayName(it, c) }
                    ?: "${config.equipment.enabledCount()}/${t.equip.size} ${t.gear}"

                WodCard(contentPadding = PaddingValues(0.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { gearSafetyExpanded = !gearSafetyExpanded }
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                            .testTag("gear_safety_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (config.avoid.isNotEmpty()) WodColors.CoralSoft else accent.soft)
                            ) {
                                Icon(
                                    imageVector = if (config.avoid.isNotEmpty()) Icons.Default.Shield else Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = if (config.avoid.isNotEmpty()) WodColors.Coral else accent.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = ui.gymAndSafetyLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WodColors.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$profileSummaryLabel · ${config.equipment.enabledCount()}/${t.equip.size}",
                                        fontFamily = MonoFont,
                                        fontSize = 11.sp,
                                        color = accent.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("·", color = WodColors.InkDim, fontSize = 11.sp)
                                    if (config.avoid.isEmpty()) {
                                        Text(
                                            text = ui.noJointFiltersLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WodColors.InkDim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        val protectedParts = config.avoid.joinToString(", ") { part ->
                                            t.parts[part.lowercase()] ?: part
                                        }
                                        Text(
                                            text = protectedParts,
                                            fontFamily = MonoFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = WodColors.Coral,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = ui.gymAndSafetyLabel,
                            tint = WodColors.InkMuted,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(chevronRotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = isGearExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                        ) {
                            HorizontalDivider(color = WodColors.Line)
                            Spacer(Modifier.height(6.dp))

                            // Injuries section
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.injuries, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                                    InfoTipButton(
                                        contentDescription = "${t.injuries} ${ui.infoTitle}",
                                        onClick = { onShowTerm(TermId.INJURIES) }
                                    )
                                }
                                if (config.avoid.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Shield, contentDescription = null, tint = WodColors.Coral, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "${config.avoid.size} ${ui.protectedLabel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WodColors.Coral
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Shoulders", "Knees", "Back").forEach { part ->
                                    val active = part in config.avoid
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .semantics {
                                                role = Role.Checkbox
                                                toggleableState = if (active) ToggleableState.On else ToggleableState.Off
                                            }
                                            .clickable {
                                                onUpdateConfig { cfg ->
                                                    val updated = if (part in cfg.avoid) cfg.avoid - part else cfg.avoid + part
                                                    cfg.copy(avoid = updated)
                                                }
                                            }
                                            .testTag("injury_chip_${part.lowercase()}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) WodColors.CoralSoft else WodColors.Canvas,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) WodColors.CoralBorder else WodColors.Line
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                            Text(
                                                text = t.parts[part.lowercase()] ?: part,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (active) WodColors.Coral else WodColors.InkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = WodColors.Line)
                            Spacer(Modifier.height(12.dp))

                            // Equipment Matrix + Gym Profiles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(t.gear, style = MaterialTheme.typography.labelMedium, color = WodColors.InkMuted)
                                Text(
                                    text = "${config.equipment.enabledCount()} / ${t.equip.size} ${ui.enabledLabel}",
                                    fontFamily = MonoFont,
                                    fontSize = 11.sp,
                                    color = WodColors.InkDim
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = c.gymProfilesLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = WodColors.InkDim
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                gymProfiles.forEach { profile ->
                                    val isExactMatch = profile.equipment == config.equipment
                                    val isSelected = (config.activeEquipmentProfileId == profile.id && isExactMatch) ||
                                        (config.activeEquipmentProfileId == null && isExactMatch)
                                    val label = LocalesCritique.profileDisplayName(profile, c)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) accent.soft else WodColors.Canvas,
                                        border = BorderStroke(1.dp, if (isSelected) accent.border else WodColors.Line),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onApplyEquipmentProfile(profile.id) }
                                            .testTag("gym_profile_${profile.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                start = 11.dp,
                                                end = if (!profile.isBuiltIn) 4.dp else 11.dp,
                                                top = 4.dp,
                                                bottom = 4.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isSelected) accent.primary else WodColors.InkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!profile.isBuiltIn) {
                                                IconButton(
                                                    onClick = { onDeleteEquipmentProfile(profile.id) },
                                                    modifier = Modifier.testTag("gym_profile_delete_${profile.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = c.deleteProfileLabel,
                                                        tint = WodColors.InkDim,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (activeProfile != null && !activeProfile.isBuiltIn && activeProfileModified) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = WodColors.Amber.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, WodColors.Amber.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onUpdateEquipmentProfile(activeProfile.id) }
                                            .testTag("gym_profile_update_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Save, contentDescription = null, tint = WodColors.Amber, modifier = Modifier.size(15.dp))
                                            Text(c.updateProfileButton, style = MaterialTheme.typography.labelMedium, color = WodColors.Amber)
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = WodColors.PanelHover,
                                    border = BorderStroke(1.dp, WodColors.LineStrong),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            newProfileName = ""
                                            saveProfileModalOpen = true
                                        }
                                        .testTag("gym_profile_save_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = accent.primary, modifier = Modifier.size(15.dp))
                                        Text(c.saveProfileButton, style = MaterialTheme.typography.labelMedium, color = WodColors.Ink)
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = WodColors.Line)
                            Spacer(Modifier.height(10.dp))
                            val equipEntries = t.equip.entries.toList()
                            equipEntries.chunked(2).forEachIndexed { idx, rowItems ->
                                if (idx > 0) Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { (key, label) ->
                                        val enabled = config.equipment.isEnabledByKey(key)
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .semantics {
                                                    role = Role.Checkbox
                                                    toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
                                                }
                                                .clickable {
                                                    onUpdateConfig { cfg ->
                                                        cfg.copy(equipment = cfg.equipment.toggleByKey(key))
                                                    }
                                                }
                                                .testTag("equipment_chip_${key.lowercase()}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (enabled) accent.soft else WodColors.Canvas,
                                            border = BorderStroke(
                                                1.dp,
                                                if (enabled) accent.border else WodColors.Line
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (enabled) WodColors.Ink else WodColors.InkDim,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (enabled) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = accent.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
            }
        }

        if (buildSubMode == BuildSubMode.CUSTOM && customDraft != null) {
            LiveCustomCritiqueDock(
                draft = customDraft,
                critique = liveCustomCritique,
                lang = lang,
                onInspectCritique = onInspectCustomCritique,
                onPreviewAndStart = onPreviewCustomDraft
            )
        } else {
            // Sticky Bottom Action Dock: Pool Status + Primary Generate + Reset
            Surface(
                color = WodColors.Canvas.copy(alpha = 0.96f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalDivider(color = WodColors.Line)
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!canGenerate) {
                            Text(
                                text = ui.noMatchingMovements,
                                style = MaterialTheme.typography.bodySmall,
                                color = WodColors.Coral,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WodButton(
                                onClick = onGenerate,
                                enabled = canGenerate,
                                minHeight = 50.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("generate_button")
                            ) {
                                Icon(
                                    imageVector = if (activeMode == TrainingMode.STRENGTH) Icons.Default.FitnessCenter else Icons.Default.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (activeMode == TrainingMode.STRENGTH) ui.generateStrength else t.generate,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = WodColors.Canvas.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "$validExercisesCount",
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (canGenerate) WodColors.Canvas else WodColors.Coral,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            WodButton(
                                onClick = onReset,
                                variant = WodButtonVariant.SECONDARY,
                                minHeight = 50.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier.testTag("reset_config_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = ui.resetConfig,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildSubModeStrip(
    activeSubMode: BuildSubMode,
    autoLabel: String,
    customLabel: String,
    onSelectSubMode: (BuildSubMode) -> Unit
) {
    val accent = LocalModeAccent.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WodColors.Panel,
        border = BorderStroke(1.dp, WodColors.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple(BuildSubMode.AUTO, autoLabel, Icons.Default.AutoFixHigh),
                Triple(BuildSubMode.CUSTOM, customLabel, Icons.Default.Analytics)
            ).forEach { (mode, label, icon) ->
                val isSelected = activeSubMode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable { onSelectSubMode(mode) }
                        .testTag(if (mode == BuildSubMode.AUTO) "build_submode_auto" else "build_submode_custom"),
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) accent.soft else androidx.compose.ui.graphics.Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, accent.border) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) accent.primary else WodColors.InkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) accent.primary else WodColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
