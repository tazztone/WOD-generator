package com.wodgen.ultimate.ui

import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.ExerciseGuideEntry
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.LiftPR
import com.wodgen.ultimate.data.StrengthSessionCheckpoint
import com.wodgen.ultimate.data.StrengthSessionState
import com.wodgen.ultimate.data.TimerCheckpoint
import com.wodgen.ultimate.data.TimerState
import com.wodgen.ultimate.data.TooltipSheetData
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.WeeklyLoadSummary
import com.wodgen.ultimate.engine.WorkoutCritique
import com.wodgen.ultimate.ui.screens.GuideTab

enum class BuildSubMode { AUTO, CUSTOM }

sealed class Screen {
    data object Config : Screen()
    data object Preview : Screen()
    data object Critique : Screen()
    data object ActiveTimer : Screen()
    data object ActiveStrength : Screen()
    data object Guide : Screen()
    data object History : Screen()
    data object Calculator : Screen()
}

data class ResumeCandidate(
    val checkpoint: TimerCheckpoint,
    val workout: Workout
)

data class WodUiState(
    val screen: Screen = Screen.Config,
    val buildSubMode: BuildSubMode = BuildSubMode.AUTO,
    val guideTab: GuideTab = GuideTab.EXERCISES,
    val lang: String = "en",
    val unit: String = "kg",
    val config: WorkoutConfig = WorkoutConfig(),
    val workout: Workout? = null,
    val history: List<HistoryEntry> = emptyList(),
    val savedWorkouts: List<Workout> = emptyList(),
    val liftPRs: List<LiftPR> = emptyList(),
    val timerState: TimerState = TimerState(),
    val phaseDuration: Int = 10,
    val strengthSession: StrengthSessionState? = null,
    val notice: String? = null,
    val activeTooltip: TooltipSheetData? = null,
    val selectedExerciseInfo: Exercise? = null,
    val selectedStyleInfoId: String? = null,
    val exerciseGuides: Map<String, ExerciseGuideEntry> = emptyMap(),
    val prefsOpen: Boolean = false,
    val resumeCandidate: ResumeCandidate? = null,
    val strengthResumeCandidate: StrengthSessionCheckpoint? = null,
    val validExercisesCount: Int = 0,
    val customWodDraft: Workout = Workout(
        id = "custom-wod-draft",
        mode = TrainingMode.WOD.id,
        template = "AMRAP",
        timeCap = 15,
        difficulty = "Rx",
        focus = "Balanced"
    ),
    val customStrengthDraft: Workout = Workout(
        id = "custom-str-draft",
        mode = TrainingMode.STRENGTH.id,
        template = "Full Body",
        timeCap = 45,
        difficulty = "Rx",
        focus = "Hypertrophy",
        strengthSplit = "Full Body",
        strengthGoal = "Hypertrophy"
    ),
    val liveCustomCritique: WorkoutCritique? = null,
    val critiqueTarget: Workout? = null,
    val critiqueResult: WorkoutCritique? = null,
    val critiqueOptions: CritiqueOptions = CritiqueOptions(),
    val critiqueCanUndo: Boolean = false,
    val critiqueOriginIsCustom: Boolean = false,
    val allExercises: List<Exercise> = emptyList(),
    val customExercises: List<Exercise> = emptyList(),
    val gymProfiles: List<EquipmentProfile> = EquipmentProfile.builtInDefaults(),
    val editingBlueprintId: String? = null,
    val weeklyLoadSummary: WeeklyLoadSummary = WeeklyLoadSummary(),
    val suggestedNextSplitDays: Map<String, String> = emptyMap()
)
