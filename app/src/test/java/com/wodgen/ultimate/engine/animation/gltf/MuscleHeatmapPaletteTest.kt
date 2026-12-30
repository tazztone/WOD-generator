package com.wodgen.ultimate.engine.animation.gltf

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MuscleHeatmapPaletteTest {

    private fun repoRoot(): File {
        val dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        if (File(dir, "app/src/main/assets").exists()) return dir
        val parent = dir.parentFile
        if (dir.name == "app" && parent != null && File(parent, "app/src/main/assets").exists()) return parent
        return dir
    }

    @Test
    fun allExerciseMusclesInCatalogMapToCanonicalMuscleMaterials() {
        val exercisesFile = File(repoRoot(), "app/src/main/assets/exercises.json")
        val exercises = Json.parseToJsonElement(exercisesFile.readText()).jsonArray
        val canonicalSet = CanonicalRigNames.MUSCLE_KEYS.toSet()
        val unknown = mutableSetOf<String>()

        for (el in exercises) {
            val muscles = el.jsonObject["muscles"]!!.jsonArray.map { it.jsonPrimitive.content }
            assertTrue("Exercise ${el.jsonObject["id"]} has empty muscles", muscles.isNotEmpty())
            muscles.filter { it !in canonicalSet }.forEach { unknown += it }
        }
        assertTrue("Unknown muscle keys not mapped on mannequin.glb: $unknown", unknown.isEmpty())
    }

    @Test
    fun resolveTiersMarksFirstPrimaryRemainingSecondaryAndOthersInactive() {
        val tiers = MuscleHeatmapPalette.resolveTiers(listOf("traps", "upper_back", "traps"))
        assertEquals(CanonicalRigNames.MUSCLE_KEYS.size, tiers.size)
        assertEquals(MuscleHeatTier.PRIMARY, tiers["traps"])
        assertEquals(MuscleHeatTier.SECONDARY, tiers["upper_back"])
        assertEquals(MuscleHeatTier.INACTIVE, tiers["quads"])
        assertEquals(MuscleHeatTier.INACTIVE, tiers["chest"])
    }

    @Test
    fun srgbHexToLinearRgbConvertsGammaCorrectly() {
        // #FF3B30: sRGB (1.0, 0.231, 0.188) -> linear (~1.0, ~0.044, ~0.029), NOT raw sRGB!
        val primary = MuscleHeatmapPalette.PRIMARY_COLOR.baseColor
        assertEquals(1.0f, primary.r, 1e-4f)
        assertTrue("Expected gamma-decoded linear green < 0.06, got ${primary.g}", primary.g in 0.03f..0.06f)
        assertTrue("Expected gamma-decoded linear blue < 0.04, got ${primary.b}", primary.b in 0.02f..0.04f)

        // Secondary luminance must be clearly higher than Primary for color-blindness contrast
        val secondary = MuscleHeatmapPalette.SECONDARY_COLOR.baseColor
        val primLum = 0.2126f * primary.r + 0.7152f * primary.g + 0.0722f * primary.b
        val secLum = 0.2126f * secondary.r + 0.7152f * secondary.g + 0.0722f * secondary.b
        assertTrue("Secondary luminance ($secLum) must exceed Primary ($primLum)", secLum > primLum + 0.25f)
    }

    @Test
    fun disabledHeatmapRestoresExactNeutralBodyMaterialWithZeroEmissive() {
        val off = MuscleHeatmapPalette.materialColorFor(MuscleHeatTier.PRIMARY, heatmapEnabled = false)
        assertEquals(MuscleHeatmapPalette.NEUTRAL_BODY_BASE, off.baseColor)
        assertEquals(MuscleHeatmapPalette.ZERO_EMISSIVE, off.emissive)
    }

    @Test
    fun posteriorAndAnteriorMusclesTargetOppositeHemisphereCameras() {
        assertTrue(MuscleHeatmapPalette.bestCameraYawDeg("lats") < 0f)
        assertTrue(MuscleHeatmapPalette.bestCameraYawDeg("traps") < 0f)
        assertTrue(MuscleHeatmapPalette.bestCameraYawDeg("hamstrings") < 0f)
        assertTrue(MuscleHeatmapPalette.bestCameraYawDeg("chest") > 0f)
        assertTrue(MuscleHeatmapPalette.bestCameraYawDeg("quads") > 0f)
    }

    @Test
    fun neutralBodyAndPropTrimConstantsStayLowChromaAndValid() {
        assertEquals(0.62f, MuscleHeatmapPalette.BODY_ROUGHNESS, 1e-4f)
        assertEquals(0.44f, MuscleHeatmapPalette.NEUTRAL_PROP_TRIM_ROUGHNESS, 1e-4f)
        val trim = MuscleHeatmapPalette.NEUTRAL_PROP_TRIM_BASE
        assertTrue(trim.r in 0.20f..0.50f && trim.g in 0.20f..0.50f && trim.b in 0.20f..0.55f)
        val maxChannel = maxOf(trim.r, trim.g, trim.b)
        val minChannel = minOf(trim.r, trim.g, trim.b)
        assertTrue(
            "Prop trim must stay neutral/low-chroma so it never competes with active muscles",
            (maxChannel - minChannel) < 0.20f
        )
    }
}
