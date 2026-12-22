package com.wodgen.ultimate.data

import android.content.Context
import kotlinx.serialization.json.Json

object ExerciseRepository {
    private val json = Json { ignoreUnknownKeys = true }

    private data class AssetBundle(
        val exercises: List<Exercise>,
        val exerciseMap: Map<String, Exercise>
    )

    @Volatile
    private var cachedBundle: AssetBundle? = null

    @Volatile
    private var cachedInjuryMap: Map<String, List<String>>? = null

    private fun loadBundle(context: Context): AssetBundle {
        cachedBundle?.let { return it }
        synchronized(this) {
            cachedBundle?.let { return it }
            val raw = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<List<Exercise>>(raw)
            val bundle = AssetBundle(
                exercises = parsed,
                exerciseMap = parsed.associateBy { it.id }
            )
            cachedBundle = bundle
            return bundle
        }
    }

    fun loadExercises(context: Context): List<Exercise> = loadBundle(context).exercises

    fun getExerciseMap(context: Context): Map<String, Exercise> = loadBundle(context).exerciseMap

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
