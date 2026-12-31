package com.wodgen.ultimate.ui

import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.FlowRules
import com.wodgen.ultimate.engine.ParsedWorkoutDraft
import com.wodgen.ultimate.engine.StrengthGenerator
import com.wodgen.ultimate.engine.WorkoutAnalyzer
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.engine.WorkoutFixer
import com.wodgen.ultimate.engine.WorkoutGenerator
import com.wodgen.ultimate.engine.WorkoutTextParser
import com.wodgen.ultimate.storage.WodStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Coordinates Custom Workout Builder drafts, text-paste imports, in-place blueprint editing,
 * gym equipment profiles, custom exercises, and preview preparation.
 */
internal class CustomBuilderCoordinator(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<WodUiState>,
    private val storage: WodStorage,
    private val injuryMap: Map<String, List<String>>,
    private val allExercises: () -> List<Exercise>,
    private val customExercises: () -> List<Exercise>,
    private val rebuildExerciseCatalog: (List<Exercise>) -> Unit,
    private val countValidExercises: (WorkoutConfig) -> Int,
    private val evaluateWorkout: (Workout, WorkoutConfig, CritiqueOptions, List<HistoryEntry>) -> WorkoutCritique,
    private val updateConfig: ((WorkoutConfig) -> WorkoutConfig) -> Unit,
    private val showNotice: (String) -> Unit
) {
    private var draftSaveJob: Job? = null

    fun defaultCustomDraft(mode: TrainingMode, cfg: WorkoutConfig): Workout =
        if (mode == TrainingMode.STRENGTH) {
            Workout(
                id = "custom-str-${UUID.randomUUID()}",
                mode = TrainingMode.STRENGTH.id,
                template = cfg.strengthConfig.split,
                timeCap = cfg.strengthConfig.duration,
                difficulty = cfg.difficulty,
                focus = cfg.strengthConfig.goal,
                strengthSplit = cfg.strengthConfig.split,
                strengthGoal = cfg.strengthConfig.goal,
                strengthFocus = cfg.strengthConfig.focusArea
            )
        } else {
            val tpl = cfg.templateType.takeIf { it != "Random" } ?: "AMRAP"
            Workout(
                id = "custom-wod-${UUID.randomUUID()}",
                mode = TrainingMode.WOD.id,
                template = tpl,
                timeCap = cfg.duration,
                rounds = when (tpl) {
                    "RFT" -> 4
                    "EMOM", "Death By" -> cfg.duration
                    "Tabata" -> cfg.duration.coerceIn(4, 20) * 2
                    "Chipper" -> 1
                    "Ladder" -> 3
                    else -> null
                },
                ladderScheme = if (tpl == "Ladder") "21-15-9" else null,
                isPartner = cfg.isPartner,
                difficulty = cfg.difficulty,
                focus = cfg.focus
            )
        }

    fun scheduleDraftSave(mode: TrainingMode, draft: Workout) {
        draftSaveJob?.cancel()
        draftSaveJob = scope.launch(Dispatchers.IO) {
            delay(200L)
            storage.saveCustomDraft(mode, draft)
        }
    }

    fun flushOnCleared() {
        draftSaveJob?.cancel()
        storage.saveCustomDraft(TrainingMode.WOD, uiState.value.customWodDraft)
        storage.saveCustomDraft(TrainingMode.STRENGTH, uiState.value.customStrengthDraft)
    }

    fun setBuildSubMode(subMode: BuildSubMode) {
        uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                buildSubMode = subMode,
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, state.history)
            )
        }
    }

    fun updateCustomDraft(transform: (Workout) -> Workout) {
        val state = uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val current = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        val updated = transform(current)
        val live = evaluateWorkout(updated, state.config, state.critiqueOptions, state.history)
        uiState.update { s ->
            if (mode == TrainingMode.STRENGTH) {
                s.copy(customStrengthDraft = updated, liveCustomCritique = live)
            } else {
                s.copy(customWodDraft = updated, liveCustomCritique = live)
            }
        }
        scheduleDraftSave(mode, updated)
    }

    fun addExerciseToCustomDraft(exercise: Exercise, asBuyIn: Boolean = false) {
        updateCustomDraft { draft ->
            val mode = TrainingMode.fromId(draft.mode)
            if (asBuyIn && mode == TrainingMode.WOD) {
                val buyInReps = WorkoutFixer.defaultBuyInReps(
                    exercise, draft.difficulty, draft.timeCap, draft.isPartner
                )
                draft.copy(buyIn = WorkoutExercise(exercise = exercise, reps = buyInReps))
            } else {
                val slot = WorkoutAnalyzer.makeCustomWorkoutExercise(
                    exercise = exercise,
                    mode = mode,
                    template = draft.template,
                    difficulty = draft.difficulty,
                    duration = draft.timeCap,
                    isPartner = draft.isPartner,
                    ladderScheme = draft.ladderScheme,
                    strengthGoal = draft.strengthGoal ?: "Hypertrophy",
                    index = draft.exercises.size
                )
                draft.copy(exercises = draft.exercises + slot)
            }
        }
    }

    fun removeExerciseFromCustomDraft(index: Int) {
        updateCustomDraft { draft ->
            if (index !in draft.exercises.indices) draft
            else draft.copy(exercises = draft.exercises.toMutableList().apply { removeAt(index) }.toList())
        }
    }

    fun clearBuyInFromCustomDraft() {
        updateCustomDraft { it.copy(buyIn = null) }
    }

    fun moveCustomExercise(fromIndex: Int, toIndex: Int) {
        updateCustomDraft { draft ->
            if (fromIndex !in draft.exercises.indices || toIndex !in draft.exercises.indices || fromIndex == toIndex) {
                draft
            } else {
                val list = draft.exercises.toMutableList()
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
                draft.copy(exercises = list.toList())
            }
        }
    }

    fun updateCustomExercise(index: Int, transform: (WorkoutExercise) -> WorkoutExercise) {
        updateCustomDraft { draft ->
            if (index !in draft.exercises.indices) draft
            else {
                val list = draft.exercises.toMutableList()
                list[index] = transform(list[index])
                draft.copy(exercises = list.toList())
            }
        }
    }

    fun updateCustomBuyInReps(reps: RepValue) {
        updateCustomDraft { draft ->
            val cur = draft.buyIn ?: return@updateCustomDraft draft
            draft.copy(buyIn = cur.copy(reps = reps))
        }
    }

    fun applyStarterCustomDraft(presetId: String) {
        val state = uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val starter = WorkoutAnalyzer.buildStarterWorkout(presetId, mode, state.config, allExercises(), injuryMap)
        updateCustomDraft { starter }
    }

    fun clearCustomDraft() {
        val state = uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val fresh = defaultCustomDraft(mode, state.config)
        storage.clearCustomDraft(mode)
        uiState.update { it.copy(editingBlueprintId = null) }
        updateCustomDraft { fresh }
        showNotice(LocalesCritique.get(state.lang).draftClearedNotice)
    }

    fun importParsedWorkout(parsed: ParsedWorkoutDraft, appendToExisting: Boolean = false) {
        val state = uiState.value
        val targetMode = parsed.mode
        val existing = if (targetMode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        val imported = WorkoutTextParser.toWorkout(
            parsed = parsed,
            config = state.config,
            existingDraft = existing,
            appendToExisting = appendToExisting
        )
        val importedCount = parsed.matchedActiveCount
        if (importedCount == 0) {
            showNotice(LocalesCritique.get(state.lang).pasteNoMovesDetected)
            return
        }
        val nextCfg = if (TrainingMode.fromId(state.config.mode) != targetMode) {
            state.config.copy(mode = targetMode.id)
        } else {
            state.config
        }
        val live = evaluateWorkout(imported, nextCfg, state.critiqueOptions, state.history)
        uiState.update { s ->
            val preserveEditId = if (appendToExisting) s.editingBlueprintId else null
            if (targetMode == TrainingMode.STRENGTH) {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customStrengthDraft = imported,
                    liveCustomCritique = live,
                    editingBlueprintId = preserveEditId,
                    buildSubMode = BuildSubMode.CUSTOM
                )
            } else {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customWodDraft = imported,
                    liveCustomCritique = live,
                    editingBlueprintId = preserveEditId,
                    buildSubMode = BuildSubMode.CUSTOM
                )
            }
        }
        scheduleDraftSave(targetMode, imported)
        showNotice(String.format(LocalesCritique.get(state.lang).pasteImportedNoticeFmt, importedCount))
    }

    // ---- In-Place Blueprint Editing ----

    fun openBlueprintForEditing(blueprint: Workout) {
        val targetMode = TrainingMode.fromId(blueprint.mode)
        val state = uiState.value
        val nextCfg = if (TrainingMode.fromId(state.config.mode) != targetMode) {
            state.config.copy(mode = targetMode.id)
        } else {
            state.config
        }
        val live = evaluateWorkout(blueprint, nextCfg, state.critiqueOptions, state.history)
        uiState.update { s ->
            if (targetMode == TrainingMode.STRENGTH) {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customStrengthDraft = blueprint,
                    liveCustomCritique = live,
                    editingBlueprintId = blueprint.id,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            } else {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customWodDraft = blueprint,
                    liveCustomCritique = live,
                    editingBlueprintId = blueprint.id,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            }
        }
        scheduleDraftSave(targetMode, blueprint)
    }

    fun saveEditingBlueprintInPlace() {
        val state = uiState.value
        val editId = state.editingBlueprintId ?: return
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        if (draft.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        val existingSaved = state.savedWorkouts.find { it.id == editId }
        val updatedBlueprint = draft.copy(
            id = editId,
            savedAt = existingSaved?.savedAt ?: draft.savedAt ?: WorkoutGenerator.nowIso()
        )
        val updatedSaved = if (existingSaved != null) {
            state.savedWorkouts.map { if (it.id == editId) updatedBlueprint else it }
        } else {
            listOf(updatedBlueprint) + state.savedWorkouts
        }
        storage.saveSavedWorkouts(updatedSaved)
        val detachedDraft = updatedBlueprint.copy(
            id = if (mode == TrainingMode.STRENGTH) "custom-str-${UUID.randomUUID()}" else "custom-wod-${UUID.randomUUID()}"
        )
        uiState.update { s ->
            val syncedPreview = if (s.workout?.id == editId) updatedBlueprint else s.workout
            val syncedCritiqueTarget = if (s.critiqueTarget?.id == editId) updatedBlueprint else s.critiqueTarget
            val syncedCritiqueResult = syncedCritiqueTarget?.let {
                evaluateWorkout(it, s.config, s.critiqueOptions, s.history)
            }
            s.copy(
                savedWorkouts = updatedSaved,
                editingBlueprintId = null,
                workout = syncedPreview,
                critiqueTarget = syncedCritiqueTarget,
                critiqueResult = syncedCritiqueResult,
                customWodDraft = if (mode == TrainingMode.WOD) detachedDraft else s.customWodDraft,
                customStrengthDraft = if (mode == TrainingMode.STRENGTH) detachedDraft else s.customStrengthDraft
            )
        }
        scheduleDraftSave(mode, detachedDraft)
        showNotice(LocalesCritique.get(state.lang).blueprintUpdatedNotice)
    }

    fun saveEditingBlueprintAsCopy() {
        val state = uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        if (draft.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        if (state.savedWorkouts.size >= WodStorage.MAX_SAVED_WORKOUTS) {
            showNotice(Locales.get(state.lang).maxSavedMsg)
            return
        }
        val copyWorkout = draft.copy(
            id = "bp-${UUID.randomUUID()}",
            savedAt = WorkoutGenerator.nowIso()
        )
        val updatedSaved = listOf(copyWorkout) + state.savedWorkouts
        storage.saveSavedWorkouts(updatedSaved)
        val detachedDraft = copyWorkout.copy(
            id = if (mode == TrainingMode.STRENGTH) "custom-str-${UUID.randomUUID()}" else "custom-wod-${UUID.randomUUID()}"
        )
        uiState.update { s ->
            s.copy(
                savedWorkouts = updatedSaved,
                editingBlueprintId = null,
                customWodDraft = if (mode == TrainingMode.WOD) detachedDraft else s.customWodDraft,
                customStrengthDraft = if (mode == TrainingMode.STRENGTH) detachedDraft else s.customStrengthDraft
            )
        }
        scheduleDraftSave(mode, detachedDraft)
        showNotice(LocalesCritique.get(state.lang).blueprintCopiedNotice)
    }

    fun cancelBlueprintEditing() {
        val state = uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        val detached = draft.copy(
            id = if (mode == TrainingMode.STRENGTH) "custom-str-${UUID.randomUUID()}" else "custom-wod-${UUID.randomUUID()}"
        )
        uiState.update { s ->
            s.copy(
                editingBlueprintId = null,
                customWodDraft = if (mode == TrainingMode.WOD) detached else s.customWodDraft,
                customStrengthDraft = if (mode == TrainingMode.STRENGTH) detached else s.customStrengthDraft
            )
        }
        scheduleDraftSave(mode, detached)
    }

    // ---- Gym Equipment Profiles ----

    fun applyEquipmentProfile(profileId: String) {
        val profile = uiState.value.gymProfiles.find { it.id == profileId } ?: return
        val c = LocalesCritique.get(uiState.value.lang)
        updateConfig { cfg ->
            cfg.copy(
                equipment = profile.equipment,
                activeEquipmentProfileId = profile.id
            )
        }
        showNotice(String.format(c.profileAppliedNoticeFmt, LocalesCritique.profileDisplayName(profile, c)))
    }

    fun saveNewEquipmentProfile(name: String) {
        val cleanName = name.trim().take(WodStorage.MAX_PROFILE_NAME_LEN)
        if (cleanName.isEmpty()) return
        val state = uiState.value
        val customProfiles = state.gymProfiles.filter { !it.isBuiltIn }
        val newProfile = WodStorage.sanitizeEquipmentProfile(
            EquipmentProfile(
                id = "profile-${UUID.randomUUID()}",
                name = cleanName,
                equipment = state.config.equipment,
                isBuiltIn = false
            )
        )
        val updatedCustoms = (customProfiles + newProfile).take(WodStorage.MAX_GYM_PROFILES)
        storage.saveCustomGymProfiles(updatedCustoms)
        val allProfiles = EquipmentProfile.builtInDefaults() + updatedCustoms
        uiState.update { it.copy(gymProfiles = allProfiles) }
        updateConfig { it.copy(activeEquipmentProfileId = newProfile.id) }
        showNotice(String.format(LocalesCritique.get(state.lang).profileSavedNoticeFmt, newProfile.name))
    }

    fun updateEquipmentProfile(profileId: String) {
        val state = uiState.value
        val target = state.gymProfiles.find { it.id == profileId && !it.isBuiltIn } ?: return
        val updatedCustoms = state.gymProfiles
            .filter { !it.isBuiltIn }
            .map { if (it.id == profileId) it.copy(equipment = state.config.equipment) else it }
        storage.saveCustomGymProfiles(updatedCustoms)
        val allProfiles = EquipmentProfile.builtInDefaults() + updatedCustoms
        uiState.update { it.copy(gymProfiles = allProfiles) }
        showNotice(String.format(LocalesCritique.get(state.lang).profileUpdatedNoticeFmt, target.name))
    }

    fun deleteEquipmentProfile(profileId: String) {
        val state = uiState.value
        val updatedCustoms = state.gymProfiles.filter { !it.isBuiltIn && it.id != profileId }
        storage.saveCustomGymProfiles(updatedCustoms)
        val allProfiles = EquipmentProfile.builtInDefaults() + updatedCustoms
        uiState.update { it.copy(gymProfiles = allProfiles) }
        if (state.config.activeEquipmentProfileId == profileId) {
            val matching = allProfiles.find { it.equipment == state.config.equipment }?.id
            updateConfig { it.copy(activeEquipmentProfileId = matching) }
        }
    }

    // ---- Custom Exercises ----

    fun saveCustomExercise(exercise: Exercise) {
        val sanitized = WodStorage.sanitizeCustomExercise(exercise)
        val currentCustoms = customExercises()
        val exists = currentCustoms.any { it.id == sanitized.id }
        val updatedCustoms = if (exists) {
            currentCustoms.map { if (it.id == sanitized.id) sanitized else it }
        } else {
            (listOf(sanitized) + currentCustoms).take(WodStorage.MAX_CUSTOM_EXERCISES)
        }
        storage.saveCustomExercises(updatedCustoms)
        rebuildExerciseCatalog(updatedCustoms)
        uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                allExercises = allExercises(),
                customExercises = customExercises(),
                validExercisesCount = countValidExercises(state.config),
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, state.critiqueOptions, state.history) }
            )
        }
        showNotice(LocalesCritique.get(uiState.value.lang).customExerciseSavedNotice)
    }

    fun deleteCustomExercise(exerciseId: String) {
        val currentCustoms = customExercises()
        val updatedCustoms = currentCustoms.filterNot { it.id == exerciseId }
        if (updatedCustoms.size == currentCustoms.size) return
        storage.saveCustomExercises(updatedCustoms)
        rebuildExerciseCatalog(updatedCustoms)
        uiState.update { state ->
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                allExercises = allExercises(),
                customExercises = customExercises(),
                validExercisesCount = countValidExercises(state.config),
                liveCustomCritique = evaluateWorkout(draft, state.config, state.critiqueOptions, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, state.critiqueOptions, state.history) }
            )
        }
        showNotice(LocalesCritique.get(uiState.value.lang).customExerciseDeletedNotice)
    }

    fun cloneWorkoutToCustomDraft(workout: Workout) {
        val targetMode = TrainingMode.fromId(workout.mode)
        val cloned = workout.copy(id = "custom-${UUID.randomUUID()}")
        val state = uiState.value
        val nextCfg = if (TrainingMode.fromId(state.config.mode) != targetMode) {
            state.config.copy(mode = targetMode.id)
        } else {
            state.config
        }
        val live = evaluateWorkout(cloned, nextCfg, state.critiqueOptions, state.history)
        uiState.update { s ->
            if (targetMode == TrainingMode.STRENGTH) {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customStrengthDraft = cloned,
                    liveCustomCritique = live,
                    editingBlueprintId = null,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            } else {
                s.copy(
                    config = nextCfg,
                    validExercisesCount = countValidExercises(nextCfg),
                    customWodDraft = cloned,
                    liveCustomCritique = live,
                    editingBlueprintId = null,
                    buildSubMode = BuildSubMode.CUSTOM,
                    screen = Screen.Config
                )
            }
        }
        scheduleDraftSave(targetMode, cloned)
        showNotice(LocalesCritique.get(state.lang).clonedToBuilderNotice)
    }

    fun previewCustomDraft() {
        val state = uiState.value
        val mode = TrainingMode.fromId(state.config.mode)
        val draft = if (mode == TrainingMode.STRENGTH) state.customStrengthDraft else state.customWodDraft
        if (draft.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        val prepared = prepareWorkoutForPreview(draft, state.config)
        uiState.update { it.copy(workout = prepared, screen = Screen.Preview) }
    }

    fun prepareWorkoutForPreview(source: Workout, cfg: WorkoutConfig): Workout {
        val forbidden = EngineUtils.buildForbiddenTags(cfg.avoid, injuryMap)
        val isStrength = TrainingMode.fromId(source.mode) == TrainingMode.STRENGTH
        val warmup = if (source.warmup.isNotEmpty()) {
            source.warmup
        } else if (isStrength && cfg.strengthConfig.includeWarmup) {
            StrengthGenerator.buildWarmupForWorkout(
                source.strengthSplit ?: source.template,
                source.strengthFocus,
                source.exercises,
                forbidden
            )
        } else if (!isStrength && cfg.includeWarmup) {
            FlowRules.generateWarmupLogic(source.exercises, cfg, forbidden)
        } else {
            emptyList()
        }
        val strengthBlock = if (!isStrength && source.strength == null && cfg.includeStrength) {
            FlowRules.generateStrengthLogic(source.exercises, cfg, forbidden)
        } else {
            source.strength
        }
        return source.copy(
            generatedAt = source.generatedAt.ifEmpty { WorkoutGenerator.nowIso() },
            warmup = warmup,
            strength = strengthBlock
        )
    }
}
