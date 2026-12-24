package com.wodgen.ultimate.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

object ExerciseRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val supportedGuideLangs = setOf("en", "de", "es", "fr", "pt")

    private data class AssetBundle(
        val exercises: List<Exercise>,
        val exerciseMap: Map<String, Exercise>
    )

    @Volatile
    private var cachedBundle: AssetBundle? = null

    @Volatile
    private var cachedInjuryMap: Map<String, List<String>>? = null

    private val cachedGuides = ConcurrentHashMap<String, Map<String, ExerciseGuideEntry>>()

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

    fun loadExerciseGuides(context: Context, lang: String): Map<String, ExerciseGuideEntry> {
        val code = if (lang in supportedGuideLangs) lang else "en"
        cachedGuides[code]?.let { return it }
        val loaded = runCatching {
            val raw = context.assets.open("exercise_guide_$code.json").bufferedReader().use { it.readText() }
            json.decodeFromString<Map<String, ExerciseGuideEntry>>(raw)
        }.getOrElse {
            if (code != "en") loadExerciseGuides(context, "en") else emptyMap()
        }
        cachedGuides[code] = loaded
        return loaded
    }

    fun init(context: Context) {
        loadExercises(context)
        loadInjuryMap(context)
    }
}
