package com.wodgen.ultimate.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorkoutGuideTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val languages = listOf("en", "de", "es", "fr", "pt")
    private val expectedFormats = listOf("AMRAP", "RFT", "EMOM", "Chipper", "Tabata", "Ladder", "Death By")

    private fun assetsDir(): File =
        listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.exists() }

    @Test
    fun allExercisesHaveCompleteLocalizedGuidesInAllFiveLanguages() {
        val dir = assetsDir()
        val exercises = json.decodeFromString<List<Exercise>>(File(dir, "exercises.json").readText())
        val expectedIds = exercises.map { it.id }.toSet()

        languages.forEach { lang ->
            val file = File(dir, "exercise_guide_$lang.json")
            assertTrue("Missing asset: ${file.name}", file.exists())
            val guides = json.decodeFromString<Map<String, ExerciseGuideEntry>>(file.readText())
            val missing = expectedIds - guides.keys
            val extra = guides.keys - expectedIds
            assertTrue("Missing IDs in $lang: $missing", missing.isEmpty())
            assertTrue("Orphan IDs in $lang: $extra", extra.isEmpty())

            guides.forEach { (id, entry) ->
                assertTrue("Blank summary for $id ($lang)", entry.summary.isNotBlank())
                assertTrue("Expected at least 2 form cues for $id ($lang)", entry.cues.size >= 2)
                assertTrue("Blank cue for $id ($lang)", entry.cues.all { it.isNotBlank() })
            }
        }
    }

    @Test
    fun allWorkoutFormatsAndTermsAreLocalizedInAllFiveLanguages() {
        languages.forEach { lang ->
            val guide = WorkoutGuide.get(lang)
            assertEquals("Format count mismatch for $lang", expectedFormats.size, guide.styles.size)
            expectedFormats.forEach { formatId ->
                val item = guide.styleById(formatId)
                assertNotNull("Missing style $formatId in $lang", item)
                assertTrue("Blank title for $formatId ($lang)", item!!.title.isNotBlank())
                assertTrue("Blank badge for $formatId ($lang)", item.badge.isNotBlank())
                assertTrue("Blank summary for $formatId ($lang)", item.summary.isNotBlank())
                assertTrue("Blank howItWorks for $formatId ($lang)", item.howItWorks.isNotBlank())
            }
            assertTrue("Blank randomSummary in $lang", guide.randomSummary.isNotBlank())
            assertTrue("Expected core terms in $lang", guide.terms.size >= 6)
            guide.terms.forEach { term ->
                assertTrue("Blank term summary ${term.id} ($lang)", term.summary.isNotBlank())
            }
        }
    }
}
