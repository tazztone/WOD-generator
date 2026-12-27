package com.wodgen.ultimate.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.wodgen.ultimate.data.EquipmentConfig
import com.wodgen.ultimate.data.EquipmentProfile
import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutExercise
import com.wodgen.ultimate.engine.CritiqueOptions
import com.wodgen.ultimate.engine.WorkoutAnalyzer
import com.wodgen.ultimate.storage.WodStorage
import com.wodgen.ultimate.ui.screens.ConfigScreen
import com.wodgen.ultimate.ui.screens.CritiqueScreen
import com.wodgen.ultimate.ui.theme.WodGenTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomCritiqueFlowRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun clearPrefs(app: Application) {
        app.getSharedPreferences("wod_gen_storage", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun freshViewModel(): WodViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        clearPrefs(app)
        return WodViewModel(app)
    }

    @Test
    fun cuj1_pasteDraftCritiqueApplyFixUndoAndLaunchPreview() {
        val vm = freshViewModel()
        vm.setBuildSubMode(BuildSubMode.CUSTOM)
        // Enable an injury filter that creates an immediate fixable finding on Fran
        vm.updateConfig { it.copy(equipment = EquipmentConfig(barbell = false, pullupBar = true)) }

        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            WodGenTheme(mode = TrainingMode.fromId(state.config.mode)) {
                when (state.screen) {
                    Screen.Critique -> {
                        val target = state.critiqueTarget!!
                        val result = state.critiqueResult!!
                        CritiqueScreen(
                            workout = target,
                            critique = result,
                            options = state.critiqueOptions,
                            canUndo = state.critiqueCanUndo,
                            isSaved = state.savedWorkouts.any { it.id == target.id },
                            exerciseMap = vm.exerciseMap(),
                            gymProfiles = state.gymProfiles,
                            activeEquipmentProfileId = state.config.activeEquipmentProfileId,
                            lang = state.lang,
                            onBack = vm::closeCritique,
                            onToggleProfileCheck = vm::toggleCritiqueProfileCheck,
                            onToggleRecoveryCheck = vm::toggleCritiqueRecoveryCheck,
                            onApplyEquipmentProfile = vm::applyEquipmentProfile,
                            onApplyFix = vm::applyCritiqueFix,
                            onApplyAllFixes = vm::applyAllCritiqueFixes,
                            onUndo = vm::undoCritiqueFix,
                            onRunInPreview = vm::runCritiquedWorkout,
                            onToggleSave = { vm.toggleSaveWorkout(target) },
                            onEditCustom = vm::editCritiquedWorkoutInBuilder
                        )
                    }
                    else -> {
                        ConfigScreen(
                            config = state.config,
                            lang = state.lang,
                            validExercisesCount = state.validExercisesCount,
                            resumeCandidate = state.resumeCandidate,
                            strengthResumeCandidate = state.strengthResumeCandidate,
                            buildSubMode = state.buildSubMode,
                            customDraft = state.customWodDraft,
                            liveCustomCritique = state.liveCustomCritique,
                            allExercises = state.allExercises,
                            gymProfiles = state.gymProfiles,
                            editingBlueprintId = state.editingBlueprintId,
                            isExerciseSafe = { ex -> vm.isExerciseValidForConfig(ex, state.config) },
                            lastWorkout = state.workout,
                            suggestedNextSplitDays = state.suggestedNextSplitDays,
                            onSelectMode = vm::setTrainingMode,
                            onSelectSubMode = vm::setBuildSubMode,
                            onUpdateConfig = vm::updateConfig,
                            onUpdateStrengthConfig = vm::updateStrengthConfig,
                            onSelectStrengthProgram = vm::selectStrengthProgram,
                            onSelectStrengthSplit = vm::selectStrengthSplit,
                            onSelectStrengthFocus = vm::selectStrengthFocusArea,
                            onApplyEquipmentProfile = vm::applyEquipmentProfile,
                            onSaveNewEquipmentProfile = vm::saveNewEquipmentProfile,
                            onUpdateEquipmentProfile = vm::updateEquipmentProfile,
                            onDeleteEquipmentProfile = vm::deleteEquipmentProfile,
                            onSaveCustomExercise = vm::saveCustomExercise,
                            onDeleteCustomExercise = vm::deleteCustomExercise,
                            onGenerate = vm::generateWorkout,
                            onReset = vm::resetConfig,
                            onResumeWorkout = {},
                            onDismissCheckpoint = vm::dismissResumeCheckpoint,
                            onResumeStrengthSession = vm::resumeSavedStrengthSession,
                            onDismissStrengthCheckpoint = vm::dismissStrengthResumeCheckpoint,
                            onShowTerm = vm::showTerm,
                            onShowStyleInfo = vm::showStyleInfo,
                            onShowExerciseInfo = vm::showExerciseInfo,
                            onUpdateCustomDraft = vm::updateCustomDraft,
                            onAddCustomExercise = vm::addExerciseToCustomDraft,
                            onRemoveCustomExercise = vm::removeExerciseFromCustomDraft,
                            onClearCustomBuyIn = vm::clearBuyInFromCustomDraft,
                            onMoveCustomExercise = vm::moveCustomExercise,
                            onUpdateCustomExercise = vm::updateCustomExercise,
                            onUpdateCustomBuyInReps = vm::updateCustomBuyInReps,
                            onApplyCustomStarter = vm::applyStarterCustomDraft,
                            onCloneWorkoutToCustom = vm::cloneWorkoutToCustomDraft,
                            onClearCustomDraft = vm::clearCustomDraft,
                            onImportParsedWorkout = vm::importParsedWorkout,
                            onSaveEditingBlueprintInPlace = vm::saveEditingBlueprintInPlace,
                            onSaveEditingBlueprintAsCopy = vm::saveEditingBlueprintAsCopy,
                            onCancelBlueprintEditing = vm::cancelBlueprintEditing,
                            onInspectCustomCritique = {
                                vm.openCritique(
                                    workout = state.customWodDraft,
                                    returnScreen = Screen.Config,
                                    originIsCustom = true
                                )
                            },
                            onPreviewCustomDraft = vm::previewCustomDraft
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        // 1. Open Paste-to-Parse sheet and paste "21-15-9 Thrusters, Pull-ups"
        composeTestRule.onNodeWithTag("custom_paste_workout_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("paste_workout_input").performTextInput("21-15-9 Thrusters, Pull-ups")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("paste_import_confirm_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, vm.uiState.value.customWodDraft.exercises.size)
        assertEquals("Ladder", vm.uiState.value.customWodDraft.template)

        // 2. Open Critique Inspector
        composeTestRule.onNodeWithTag("custom_inspect_critique_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Screen.Critique, vm.uiState.value.screen)

        // 3. Apply first available fix (barbell missing -> swap thruster), then Undo
        val fixFinding = vm.uiState.value.critiqueResult!!.findings.firstOrNull { it.fix != null }
        assertNotNull("Expected at least one fixable finding", fixFinding)
        val beforeFixFirstId = vm.uiState.value.critiqueTarget!!.exercises.first().exercise.id

        composeTestRule.onNodeWithTag("critique_fix_${fixFinding!!.id}").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.critiqueCanUndo)

        // 4. Undo fix via Undo button
        composeTestRule.onNodeWithTag("critique_undo_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertFalse(vm.uiState.value.critiqueCanUndo)
        assertEquals(beforeFixFirstId, vm.uiState.value.critiqueTarget!!.exercises.first().exercise.id)

        // 5. Launch critiqued workout into Preview
        composeTestRule.onNodeWithTag("critique_run_preview_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Screen.Preview, vm.uiState.value.screen)
        assertNotNull(vm.uiState.value.workout)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h1000dp")
    fun cuj2_responsivePhoneAndTabletLayoutsAcrossLocales() {
        val vm = freshViewModel()
        vm.setBuildSubMode(BuildSubMode.CUSTOM)
        vm.applyStarterCustomDraft("couplet")

        val workout = vm.uiState.value.customWodDraft
        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = vm.uiState.value.config,
            options = CritiqueOptions(),
            allExercises = vm.uiState.value.allExercises,
            injuryMap = emptyMap(),
            history = emptyList()
        )

        // Verify Tablet (840dp) renders two-pane Critique layout cleanly in German
        composeTestRule.setContent {
            WodGenTheme(mode = TrainingMode.WOD) {
                Box(modifier = Modifier.width(840.dp).fillMaxHeight()) {
                    CritiqueScreen(
                        workout = workout,
                        critique = critique,
                        options = CritiqueOptions(),
                        canUndo = true,
                        isSaved = false,
                        exerciseMap = vm.exerciseMap(),
                        gymProfiles = vm.uiState.value.gymProfiles,
                        activeEquipmentProfileId = EquipmentProfile.ID_FULL_BOX,
                        lang = "de",
                        onBack = {},
                        onToggleProfileCheck = {},
                        onToggleRecoveryCheck = {},
                        onApplyEquipmentProfile = {},
                        onApplyFix = {},
                        onApplyAllFixes = {},
                        onUndo = {},
                        onRunInPreview = {},
                        onToggleSave = {},
                        onEditCustom = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("critique_tablet_layout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("critique_undo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("critique_weekly_load_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("critique_run_preview_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h740dp")
    fun cuj2b_narrowPhoneLocaleSweepDoesNotRenderTabletSplit() {
        val vm = freshViewModel()
        vm.setBuildSubMode(BuildSubMode.CUSTOM)
        vm.applyStarterCustomDraft("triplet")
        val workout = vm.uiState.value.customWodDraft
        val critique = WorkoutAnalyzer.analyze(
            workout = workout,
            config = vm.uiState.value.config,
            options = CritiqueOptions(),
            allExercises = vm.uiState.value.allExercises,
            injuryMap = emptyMap(),
            history = emptyList()
        )

        // Render narrow 360dp phone width in French
        composeTestRule.setContent {
            WodGenTheme(mode = TrainingMode.WOD) {
                Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
                    CritiqueScreen(
                        workout = workout,
                        critique = critique,
                        options = CritiqueOptions(),
                        canUndo = true,
                        isSaved = false,
                        exerciseMap = vm.exerciseMap(),
                        gymProfiles = vm.uiState.value.gymProfiles,
                        activeEquipmentProfileId = EquipmentProfile.ID_FULL_BOX,
                        lang = "fr",
                        onBack = {},
                        onToggleProfileCheck = {},
                        onToggleRecoveryCheck = {},
                        onApplyEquipmentProfile = {},
                        onApplyFix = {},
                        onApplyAllFixes = {},
                        onUndo = {},
                        onRunInPreview = {},
                        onToggleSave = {},
                        onEditCustom = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(0, composeTestRule.onAllNodesWithTag("critique_tablet_layout").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("critique_undo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("critique_run_preview_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("critique_footer_edit_button").assertIsDisplayed()
    }

    @Test
    fun cuj3_gymProfilesCustomExercisesInPlaceBlueprintEditAndBackupV3() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = freshViewModel()

        // 1. Switch to Hotel Bodyweight profile & verify equipment updates
        vm.applyEquipmentProfile(EquipmentProfile.ID_HOTEL_BODYWEIGHT)
        assertEquals(EquipmentProfile.ID_HOTEL_BODYWEIGHT, vm.uiState.value.config.activeEquipmentProfileId)
        assertFalse(vm.uiState.value.config.equipment.barbell)
        assertFalse(vm.uiState.value.config.equipment.dumbbell)

        // 2. Customize equipment & save new custom profile
        vm.updateConfig { it.copy(equipment = EquipmentConfig(kettlebell = true, pullupBar = true)) }
        vm.saveNewEquipmentProfile("Garage KB")
        val savedProfile = vm.uiState.value.gymProfiles.firstOrNull { it.name == "Garage KB" }
        assertNotNull(savedProfile)
        assertEquals(savedProfile!!.id, vm.uiState.value.config.activeEquipmentProfileId)

        // 3. Create custom exercise
        val customEx = Exercise(
            id = "",
            name = "Sandbag Over Shoulder",
            pattern = "Hinge",
            equipment = "Bodyweight",
            tags = listOf("back", "legs"),
            intensity = "High",
            modes = listOf("wod", "strength"),
            isCustom = true
        )
        vm.saveCustomExercise(customEx)
        val storedCustom = vm.uiState.value.customExercises.firstOrNull { it.name == "Sandbag Over Shoulder" }
        assertNotNull(storedCustom)
        assertTrue(vm.uiState.value.allExercises.any { it.id == storedCustom!!.id })

        // 4. Save a Blueprint, edit it in place, and verify count does NOT duplicate
        val original = Workout(
            id = "bp-orig-1",
            title = "Original Blueprint",
            mode = TrainingMode.WOD.id,
            template = "AMRAP",
            timeCap = 15,
            difficulty = "Rx",
            exercises = listOf(WorkoutExercise(storedCustom!!, RepValue.Count(10)))
        )
        vm.toggleSaveWorkout(original)
        assertEquals(1, vm.uiState.value.savedWorkouts.size)

        vm.openBlueprintForEditing(original)
        assertEquals(original.id, vm.uiState.value.editingBlueprintId)
        vm.updateCustomDraft { it.copy(title = "Updated Blueprint", timeCap = 20) }
        vm.saveEditingBlueprintInPlace()

        assertEquals(1, vm.uiState.value.savedWorkouts.size)
        val updated = vm.uiState.value.savedWorkouts.first()
        assertEquals(original.id, updated.id)
        assertEquals("Updated Blueprint", updated.title)
        assertEquals(20, updated.timeCap)

        // 5. Export Backup v3 JSON, wipe storage, import, and verify profiles + custom exercises restored
        val exported = vm.exportBackupJson()
        clearPrefs(app)
        val restoredVm = WodViewModel(app)
        assertTrue(restoredVm.importBackupJson(exported))
        assertTrue(restoredVm.uiState.value.gymProfiles.any { it.name == "Garage KB" })
        assertTrue(restoredVm.uiState.value.customExercises.any { it.name == "Sandbag Over Shoulder" })
        assertEquals(1, restoredVm.uiState.value.savedWorkouts.size)
        assertEquals("Updated Blueprint", restoredVm.uiState.value.savedWorkouts.first().title)
    }
}
