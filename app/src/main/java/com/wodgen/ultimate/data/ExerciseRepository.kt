package com.wodgen.ultimate.data

import android.content.Context
import kotlinx.serialization.json.Json

object ExerciseRepository {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedExercises: List<Exercise>? = null

    @Volatile
    private var cachedExerciseMap: Map<String, Exercise>? = null

    @Volatile
    private var cachedInjuryMap: Map<String, List<String>>? = null

    fun loadExercises(context: Context): List<Exercise> {
        cachedExercises?.let { return it }
        synchronized(this) {
            cachedExercises?.let { return it }
            val raw = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<List<Exercise>>(raw)
            cachedExercises = parsed
            cachedExerciseMap = parsed.associateBy { it.id }
            return parsed
        }
    }

    fun getExerciseMap(context: Context): Map<String, Exercise> {
        cachedExerciseMap?.let { return it }
        loadExercises(context)
        return cachedExerciseMap.orEmpty()
    }

    fun loadInjuryMap(context: Context): Map<String, List<String>> {
        cachedInjuryMap?.let { return it }
        synchronized(this) {
            cachedInjuryMap?.let { return it }
            val raw = context.assets.open("injuries.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<Map<String, List<String>>>(raw)
            cachedInjuryMap = parsed
            return parsed
        }
    }

    fun init(context: Context) {
        loadExercises(context)
        loadInjuryMap(context)
    }
}
