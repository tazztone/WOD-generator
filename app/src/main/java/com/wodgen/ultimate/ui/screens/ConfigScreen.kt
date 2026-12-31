package com.wodgen.ultimate.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.SplitProgram
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.ui.BuildSubMode
import com.wodgen.ultimate.ui.ResumeCandidate
import com.wodgen.ultimate.ui.components.WodButton
import com.wodgen.ultimate.ui.components.WodButtonVariant
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors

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
    val activeMode = TrainingMode.fromId(config.mode)
    val accent = LocalModeAccent.current
    val canGenerate = validExercisesCount > 0
    val scrollState = rememberScrollState()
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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

            ConfigResumeBanners(
                resumeCandidate = resumeCandidate,
                strengthResumeCandidate = strengthResumeCandidate,
                ui = ui,
                onResumeWorkout = onResumeWorkout,
                onDismissCheckpoint = onDismissCheckpoint,
                onResumeStrengthSession = onResumeStrengthSession,
                onDismissStrengthCheckpoint = onDismissStrengthCheckpoint
            )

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
                    WodAutoConfigSection(
                        config = config,
                        t = t,
                        ui = ui,
                        onUpdateConfig = onUpdateConfig,
                        onShowTerm = onShowTerm,
                        onShowStyleInfo = onShowStyleInfo
                    )
                }

                GymAndSafetySection(
                    config = config,
                    gymProfiles = gymProfiles,
                    canGenerate = canGenerate,
                    t = t,
                    ui = ui,
                    c = c,
                    onUpdateConfig = onUpdateConfig,
                    onApplyEquipmentProfile = onApplyEquipmentProfile,
                    onSaveNewEquipmentProfile = onSaveNewEquipmentProfile,
                    onUpdateEquipmentProfile = onUpdateEquipmentProfile,
                    onDeleteEquipmentProfile = onDeleteEquipmentProfile,
                    onShowTerm = onShowTerm
                )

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
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (canGenerate) WodColors.Canvas else WodColors.Canvas.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = "$validExercisesCount",
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (canGenerate) accent.primary else WodColors.Coral,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
