package com.wodgen.ultimate.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.util.UUID

/**
 * Serializes reps identically to the web app (integers as JSON numbers, distances/schemes as strings).
 */
object RepValueSerializer : KSerializer<RepValue> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("RepValue", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: RepValue) {
        when (value) {
            is RepValue.Count -> encoder.encodeInt(value.amount)
            is RepValue.Label -> encoder.encodeString(value.text)
        }
    }

    override fun deserialize(decoder: Decoder): RepValue {
        return if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            if (element is JsonPrimitive) {
                if (element.isString) {
                    val str = element.content
                    RepValue.Label(str)
                } else {
                    element.intOrNull?.let { RepValue.Count(maxOf(0, it)) } ?: RepValue.Label(element.content.take(40))
                }
            } else {
                RepValue.Count(0)
            }
        } else {
            val str = decoder.decodeString()
            str.toIntOrNull()?.let { RepValue.Count(it) } ?: RepValue.Label(str)
        }
    }
}

@Serializable(with = RepValueSerializer::class)
sealed class RepValue {
    data class Count(val amount: Int) : RepValue()
    data class Label(val text: String) : RepValue()

    fun asDisplay(): String = when (this) {
        is Count -> amount.toString()
        is Label -> text
    }

    fun doubledIfNumeric(): RepValue = when (this) {
        is Count -> Count(amount * 2)
        is Label -> this
    }
}

@Serializable
data class Exercise(
    val id: String,
    val name: String,
    val name_de: String = "",
    val pattern: String,
    val equipment: String,
    val intensity: String,
    val tags: List<String> = emptyList(),
    val id_g: String? = null
)

@Serializable
data class ExerciseGuideEntry(
    val summary: String,
    val cues: List<String> = emptyList()
)

@Serializable
data class EquipmentConfig(
    val barbell: Boolean = true,
    val dumbbell: Boolean = true,
    val kettlebell: Boolean = true,
    val pullupBar: Boolean = true,
    val rings: Boolean = true,
    val box: Boolean = true,
    val jumpRope: Boolean = true,
    val machine: Boolean = true
) {
    fun enabledCount(): Int = listOf(
        barbell, dumbbell, kettlebell, pullupBar, rings, box, jumpRope, machine
    ).count { it }

    fun toggleByKey(key: String): EquipmentConfig = when (key) {
        "barbell" -> copy(barbell = !barbell)
        "dumbbell" -> copy(dumbbell = !dumbbell)
        "kettlebell" -> copy(kettlebell = !kettlebell)
        "pullup", "pullupBar" -> copy(pullupBar = !pullupBar)
        "rings" -> copy(rings = !rings)
        "box" -> copy(box = !box)
        "jumpRope" -> copy(jumpRope = !jumpRope)
        "machine" -> copy(machine = !machine)
        else -> this
    }

    fun isEnabledByKey(key: String): Boolean = when (key) {
        "barbell" -> barbell
        "dumbbell" -> dumbbell
        "kettlebell" -> kettlebell
        "pullup", "pullupBar" -> pullupBar
        "rings" -> rings
        "box" -> box
        "jumpRope" -> jumpRope
        "machine" -> machine
        else -> false
    }
}

@Serializable
data class AudioSettings(
    val countdowns: Boolean = true,
    val announcements: Boolean = true,
    val beeps: Boolean = true
) {
    fun toggle(key: String): AudioSettings = when (key) {
        "countdowns" -> copy(countdowns = !countdowns)
        "announcements" -> copy(announcements = !announcements)
        "beeps" -> copy(beeps = !beeps)
        else -> this
    }

    fun isEnabled(key: String): Boolean = when (key) {
        "countdowns" -> countdowns
        "announcements" -> announcements
        "beeps" -> beeps
        else -> false
    }
}

@Serializable
data class WorkoutConfig(
    val version: Int = 1,
    val duration: Int = 15,
    val difficulty: String = "Rx",
    val focus: String = "Balanced",
    val templateType: String = "Random",
    val includeStrength: Boolean = false,
    val includeWarmup: Boolean = true,
    val warmupDuration: Int = 3,
    val warmupIntensity: String = "Easy",
    val numExercises: Int = 3,
    val avoid: List<String> = emptyList(),
    val equipment: EquipmentConfig = EquipmentConfig(),
    val volume: Float = 0.7f,
    val audioSettings: AudioSettings = AudioSettings(),
    val isPartner: Boolean = false
)

@Serializable
data class WorkoutExercise(
    val exercise: Exercise,
    val reps: RepValue
)

@Serializable
data class StrengthBlock(
    val nameKey: String? = null,
    val name: String? = null,
    val sets: String,
    val noteKey: String? = null,
    val notes: String? = null,
    val equipment: String = "None"
)

@Serializable
data class Workout(
    val id: String = "wod-${UUID.randomUUID()}",
    val title: String? = null,
    val template: String,
    val timeCap: Int,
    val rounds: Int? = null,
    val ladderScheme: String? = null,
    val exercises: List<WorkoutExercise> = emptyList(),
    val buyIn: WorkoutExercise? = null,
    val isPartner: Boolean = false,
    val difficulty: String = "Rx",
    val focus: String = "Balanced",
    val generatedAt: String = "",
    val savedAt: String? = null,
    val warmup: List<String> = emptyList(),
    val strength: StrengthBlock? = null
)

@Serializable
data class HistoryEntry(
    val id: String = "log-${UUID.randomUUID()}",
    val title: String? = null,
    val template: String = "AMRAP",
    val timeCap: Int = 15,
    val rounds: Int? = null,
    val ladderScheme: String? = null,
    val exercises: List<WorkoutExercise> = emptyList(),
    val buyIn: WorkoutExercise? = null,
    val isPartner: Boolean = false,
    val difficulty: String = "Rx",
    val focus: String = "Balanced",
    val warmup: List<String> = emptyList(),
    val strength: StrengthBlock? = null,
    val score: String = "Completed",
    val notes: String = "",
    val isPR: Boolean = false,
    val timeTaken: Int = 0,
    val date: String = "",
    val timestamp: String = ""
) {
    fun toWorkout(): Workout = Workout(
        id = id,
        title = title,
        template = template,
        timeCap = timeCap,
        rounds = rounds,
        ladderScheme = ladderScheme,
        exercises = exercises,
        buyIn = buyIn,
        isPartner = isPartner,
        difficulty = difficulty,
        focus = focus,
        generatedAt = date.ifEmpty { timestamp },
        warmup = warmup,
        strength = strength
    )
}

@Serializable
data class LiftPR(
    val id: String = "pr-${UUID.randomUUID()}",
    val lift: String,
    val weight: Double,
    val reps: Int,
    val unit: String = "kg",
    val estimated1RM: Int,
    val date: String = ""
)

@Serializable
data class TimerState(
    val status: String = "pre", // pre, work, rest, finished
    val timeLeft: Int = 10,
    val totalTime: Int = 0,
    val currentRound: Int = 1,
    val roundTime: Int = 0,
    val isPaused: Boolean = false
)

@Serializable
data class TimerCheckpoint(
    val workoutId: String? = null,
    val status: String = "pre",
    val timeLeft: Int = 10,
    val totalTime: Int = 0,
    val currentRound: Int = 1,
    val roundTime: Int = 0,
    val isPaused: Boolean = false,
    val savedAt: Long = 0L,
    val workout: Workout? = null
)

enum class TimerEvent {
    SOUND_COUNTDOWN,
    HAPTIC_LIGHT,
    SOUND_START,
    HAPTIC_START,
    SPEAK_MOVEMENTS,
    SPEAK_REST,
    SPEAK_WORK,
    SOUND_HALFWAY,
    SPEAK_10_SECONDS,
    SOUND_ROUND,
    HAPTIC_MEDIUM,
    SOUND_END,
    HAPTIC_END,
    SPEAK_ONE_MINUTE,
    SPEAK_CURRENT_MOVEMENT
}

data class TickResult(
    val state: TimerState,
    val events: List<TimerEvent>
)

data class PercentageRow(
    val percentage: Int,
    val value: Int
)

data class PlateCount(
    val weight: Double,
    val count: Int
)

data class PlateBreakdown(
    val barWeight: Double,
    val perSide: List<PlateCount>,
    val remainder: Double,
    val totalLoaded: Double
)

@Serializable
data class BackupPayload(
    val version: Int = 2,
    val timestamp: String = "",
    val config: WorkoutConfig? = null,
    val history: List<HistoryEntry> = emptyList(),
    val savedWorkouts: List<Workout> = emptyList(),
    val liftPRs: List<LiftPR> = emptyList()
)
