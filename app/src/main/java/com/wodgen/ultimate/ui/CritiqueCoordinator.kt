package com.wodgen.ultimate.ui

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LocalesCritique
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.CritiqueFix
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.WorkoutAnalyzer
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.storage.WodStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Coordinates offline Workout Critique state, fix application, undo stack, and cross-screen syncing.
 */
internal class CritiqueCoordinator(
    private val uiState: MutableStateFlow<WodUiState>,
    private val storage: WodStorage,
    private val injuryMap: Map<String, List<String>>,
    private val allExercises: () -> List<Exercise>,
    private val scheduleDraftSave: (TrainingMode, Workout) -> Unit,
    private val prepareWorkoutForPreview: (Workout, WorkoutConfig) -> Workout,
    private val openBlueprintForEditing: (Workout) -> Unit,
    private val cloneWorkoutToCustomDraft: (Workout) -> Unit,
    private val showNotice: (String) -> Unit
) {
    private var critiqueReturnScreen: Screen = Screen.Config
    private val critiqueUndoStack = ArrayDeque<Workout>()

    fun recentSessionsForMode(mode: TrainingMode, history: List<HistoryEntry>): List<List<String>> =
        history.filter { TrainingMode.fromId(it.mode) == mode }
            .take(3)
            .map { h -> h.exercises.map { it.exercise.id } + listOfNotNull(h.buyIn?.exercise?.id) }

    fun evaluateWorkout(
        workout: Workout,
        config: WorkoutConfig,
        options: CritiqueOptions,
        history: List<HistoryEntry>
    ): WorkoutCritique {
        val recent = recentSessionsForMode(TrainingMode.fromId(workout.mode), history)
        return WorkoutAnalyzer.analyze(
            workout = workout,
            config = config,
            options = options,
            allExercises = allExercises(),
            injuryMap = injuryMap,
            recentExerciseIds = recent,
            history = history
        )
    }

    fun openCritique(workout: Workout, returnScreen: Screen, originIsCustom: Boolean = false) {
        val state = uiState.value
        if (workout.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        critiqueReturnScreen = returnScreen
        critiqueUndoStack.clear()
        val result = evaluateWorkout(workout, state.config, state.critiqueOptions, state.history)
        uiState.update {
            it.copy(
                critiqueTarget = workout,
                critiqueResult = result,
                critiqueCanUndo = false,
                critiqueOriginIsCustom = originIsCustom,
                screen = Screen.Critique
            )
        }
    }

    fun closeCritique() {
        val dest = critiqueReturnScreen
        uiState.update { it.copy(screen = dest) }
    }

    fun toggleCritiqueProfileCheck() {
        uiState.update { state ->
            val nextOpts = state.critiqueOptions.copy(
                checkEquipmentAndInjuries = !state.critiqueOptions.checkEquipmentAndInjuries
            )
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                critiqueOptions = nextOpts,
                liveCustomCritique = evaluateWorkout(draft, state.config, nextOpts, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, nextOpts, state.history) }
            )
        }
    }

    fun toggleCritiqueRecoveryCheck() {
        uiState.update { state ->
            val nextOpts = state.critiqueOptions.copy(
                checkRecentHistory = !state.critiqueOptions.checkRecentHistory
            )
            val draft = if (TrainingMode.fromId(state.config.mode) == TrainingMode.STRENGTH) {
                state.customStrengthDraft
            } else {
                state.customWodDraft
            }
            state.copy(
                critiqueOptions = nextOpts,
                liveCustomCritique = evaluateWorkout(draft, state.config, nextOpts, state.history),
                critiqueResult = state.critiqueTarget?.let { evaluateWorkout(it, state.config, nextOpts, state.history) }
            )
        }
    }

    private fun syncMutatedCritiqueWorkout(updated: Workout, state: WodUiState) {
        val nextCritique = evaluateWorkout(updated, state.config, state.critiqueOptions, state.history)
        val mode = TrainingMode.fromId(updated.mode)
        val isSaved = state.savedWorkouts.any { it.id == updated.id }
        val updatedSaved = if (isSaved) {
            state.savedWorkouts.map { if (it.id == updated.id) updated else it }
        } else {
            state.savedWorkouts
        }
        if (isSaved) {
            storage.saveSavedWorkouts(updatedSaved)
        }
        if (state.critiqueOriginIsCustom) {
            scheduleDraftSave(mode, updated)
        }
        uiState.update { s ->
            val syncedWodDraft = if (s.critiqueOriginIsCustom && mode == TrainingMode.WOD) updated else s.customWodDraft
            val syncedStrDraft = if (s.critiqueOriginIsCustom && mode == TrainingMode.STRENGTH) updated else s.customStrengthDraft
            val syncedPreview = if (s.workout?.id == updated.id) updated else s.workout
            val activeDraft = if (TrainingMode.fromId(s.config.mode) == TrainingMode.STRENGTH) syncedStrDraft else syncedWodDraft
            s.copy(
                critiqueTarget = updated,
                critiqueResult = nextCritique,
                critiqueCanUndo = critiqueUndoStack.isNotEmpty(),
                workout = syncedPreview,
                savedWorkouts = updatedSaved,
                customWodDraft = syncedWodDraft,
                customStrengthDraft = syncedStrDraft,
                liveCustomCritique = evaluateWorkout(activeDraft, s.config, s.critiqueOptions, s.history)
            )
        }
    }

    fun applyCritiqueFix(fix: CritiqueFix) {
        val state = uiState.value
        val target = state.critiqueTarget ?: return
        val beforeScore = state.critiqueResult?.score ?: 0
        val updated = WorkoutAnalyzer.applyFix(target, fix, state.config, allExercises(), injuryMap)
        if (updated == target) return
        critiqueUndoStack.addLast(target)
        if (critiqueUndoStack.size > 15) critiqueUndoStack.removeFirst()
        syncMutatedCritiqueWorkout(updated, state)
        val afterScore = uiState.value.critiqueResult?.score ?: beforeScore
        val c = LocalesCritique.get(state.lang)
        showNotice(
            if (afterScore != beforeScore) String.format(c.scoreDeltaNoticeFmt, beforeScore, afterScore)
            else c.fixAppliedNotice
        )
    }

    fun applyAllCritiqueFixes() {
        val state = uiState.value
        val target = state.critiqueTarget ?: return
        val beforeScore = state.critiqueResult?.score ?: 0
        val recent = recentSessionsForMode(TrainingMode.fromId(target.mode), state.history)
        val updated = WorkoutAnalyzer.applyAllFixes(
            workout = target,
            config = state.config,
            options = state.critiqueOptions,
            allExercises = allExercises(),
            injuryMap = injuryMap,
            recentExerciseIds = recent,
            history = state.history
        )
        if (updated == target) return
        critiqueUndoStack.addLast(target)
        if (critiqueUndoStack.size > 15) critiqueUndoStack.removeFirst()
        syncMutatedCritiqueWorkout(updated, state)
        val afterScore = uiState.value.critiqueResult?.score ?: beforeScore
        val c = LocalesCritique.get(state.lang)
        showNotice(String.format(c.scoreDeltaNoticeFmt, beforeScore, afterScore))
    }

    fun undoCritiqueFix() {
        val state = uiState.value
        if (critiqueUndoStack.isEmpty()) return
        val prev = critiqueUndoStack.removeLast()
        syncMutatedCritiqueWorkout(prev, state)
        showNotice(LocalesCritique.get(state.lang).fixRevertedNotice)
    }

    fun runCritiquedWorkout() {
        val state = uiState.value
        val target = state.critiqueTarget ?: return
        if (target.exercises.isEmpty()) {
            showNotice(LocalesCritique.get(state.lang).addAtLeastOneMove)
            return
        }
        val prepared = prepareWorkoutForPreview(target, state.config)
        uiState.update { it.copy(workout = prepared, screen = Screen.Preview) }
    }

    fun editCritiquedWorkoutInBuilder() {
        val state = uiState.value
        val target = state.critiqueTarget ?: return
        if (state.savedWorkouts.any { it.id == target.id }) {
            openBlueprintForEditing(target)
        } else {
            cloneWorkoutToCustomDraft(target)
        }
    }
}
