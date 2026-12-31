package com.wodgen.ultimate.ui

import com.wodgen.ultimate.data.Locales
import com.wodgen.ultimate.data.LocalesExtras
import com.wodgen.ultimate.data.LocalesUi
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine

/**
 * Formats a WOD or Strength workout into localized plain text for Android share intents.
 */
internal object WorkoutShareFormatter {
    fun format(workout: Workout, lang: String): String {
        val ui = LocalesUi.get(lang)
        val t = Locales.get(lang)
        val sb = StringBuilder()
        if (TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH) {
            val splitKey = workout.strengthSplit ?: workout.template
            val goalKey = workout.strengthGoal ?: workout.focus
            val splitLabel = ui.splitNames[splitKey] ?: splitKey
            val goalLabel = ui.goalNames[goalKey] ?: goalKey
            val focusSuffix = workout.strengthFocus?.let { f ->
                " · ${String.format(ui.focusBadgeFmt, ui.focusAreaNames[f] ?: f)}"
            }.orEmpty()
            sb.appendLine((workout.title?.takeIf { it.isNotBlank() }?.uppercase() ?: "WOD GEN · ${ui.modeStrength.uppercase()}"))
            sb.appendLine("$splitLabel$focusSuffix · $goalLabel · ${workout.timeCap} ${t.min} (${workout.difficulty})")
            sb.appendLine()
            if (workout.warmup.isNotEmpty()) {
                sb.appendLine(t.warmup)
                workout.warmup.forEach { raw ->
                    sb.appendLine("• ${LocalesExtras.warmupLine(raw, lang, t)}")
                }
                sb.appendLine()
            }
            workout.exercises.forEach { we ->
                val ss = we.supersetGroup?.let { "[${String.format(ui.supersetBadgeFmt, it)}] " }.orEmpty()
                val rx = "${we.sets ?: 3} × ${we.repRange ?: we.reps.asDisplay()}"
                val rest = we.restSeconds?.let { " · ${String.format(ui.restShortFmt, it)}" }.orEmpty()
                sb.appendLine("$ss${EngineUtils.getExerciseName(we.exercise, lang)} — $rx$rest")
            }
            return sb.toString().trim()
        }

        sb.appendLine((workout.title?.takeIf { it.isNotBlank() }?.uppercase() ?: "WOD GEN"))
        sb.appendLine()
        if (workout.warmup.isNotEmpty()) {
            sb.appendLine(t.warmup)
            workout.warmup.forEach { raw ->
                sb.appendLine("• ${LocalesExtras.warmupLine(raw, lang, t)}")
            }
            sb.appendLine()
        }
        workout.strength?.let { s ->
            sb.appendLine(ui.sharePartA)
            sb.appendLine(LocalesExtras.strengthName(s, lang))
            sb.appendLine("${s.sets} — ${LocalesExtras.strengthNote(s, lang)}")
            sb.appendLine()
        }
        sb.appendLine("${ui.sharePartB}: ${workout.template} (${workout.difficulty})")
        if (workout.isPartner) sb.appendLine(t.partnerMode)
        if (workout.rounds != null) {
            sb.appendLine(String.format(ui.shareRoundsCap, workout.rounds.toString(), workout.timeCap.toString()))
        } else {
            sb.appendLine(String.format(ui.shareMinCap, workout.timeCap.toString()))
        }
        sb.appendLine()
        workout.buyIn?.let { b ->
            sb.appendLine("${ui.buyIn}: ${ScalingEngine.formatReps(b.reps, b.exercise)} ${EngineUtils.getExerciseName(b.exercise, lang)}")
            sb.appendLine()
        }
        workout.exercises.forEach { we ->
            sb.appendLine("${ScalingEngine.formatReps(we.reps, we.exercise)} ${EngineUtils.getExerciseName(we.exercise, lang)}")
        }
        return sb.toString().trim()
    }
}
