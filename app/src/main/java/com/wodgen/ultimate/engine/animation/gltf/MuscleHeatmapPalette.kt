package com.wodgen.ultimate.engine.animation.gltf

import kotlin.math.pow

/**
 * Activation tier for a mannequin muscle zone on a given exercise.
 */
enum class MuscleHeatTier {
    PRIMARY,
    SECONDARY,
    INACTIVE
}

/**
 * Linear-space RGB triplet passed directly to Filament PBR `baseColorFactor` / `emissiveFactor`.
 */
data class LinearRgb(
    val r: Float,
    val g: Float,
    val b: Float
)

data class MuscleMaterialColor(
    val baseColor: LinearRgb,
    val emissive: LinearRgb
)

/**
 * Pure-Kotlin muscle heatmap resolver, color-blindness-aware linear PBR palette,
 * and optimal 3D camera inspection yaw per anatomical muscle zone.
 */
object MuscleHeatmapPalette {

    /** Canonical neutral `Mat_Body` albedo authored in `mannequin.glb` (already in linear RGB). */
    val NEUTRAL_BODY_BASE = LinearRgb(0.62f, 0.67f, 0.75f)
    const val BODY_ROUGHNESS: Float = 0.62f
    val ZERO_EMISSIVE = LinearRgb(0f, 0f, 0f)

    /** Subtly dimmed slate for untargeted zones when heatmap is ON so active muscles pop cleanly. */
    val INACTIVE_DIM_BASE = LinearRgb(0.38f, 0.42f, 0.50f)

    /** Neutral satin gunmetal-steel for equipment prop trim (e.g. dumbbell collars, machine hubs). */
    val NEUTRAL_PROP_TRIM_BASE = LinearRgb(0.32f, 0.37f, 0.45f)
    const val NEUTRAL_PROP_TRIM_ROUGHNESS: Float = 0.44f

    // Color-blindness-aware palette:
    //   PRIMARY   (#FF3B30 vivid crimson-coral, lower luminance, stronger glow)
    //   SECONDARY (#FFD059 bright warm gold, clearly higher luminance, softer glow)
    const val PRIMARY_SWATCH_ARGB: Int = 0xFFFF3B30.toInt()
    const val SECONDARY_SWATCH_ARGB: Int = 0xFFFFD059.toInt()

    val PRIMARY_COLOR = MuscleMaterialColor(
        baseColor = srgbHexToLinearRgb(PRIMARY_SWATCH_ARGB),
        emissive = LinearRgb(0.32f, 0.032f, 0.022f)
    )

    val SECONDARY_COLOR = MuscleMaterialColor(
        baseColor = srgbHexToLinearRgb(SECONDARY_SWATCH_ARGB),
        emissive = LinearRgb(0.16f, 0.105f, 0.014f)
    )

    val INACTIVE_DIM_COLOR = MuscleMaterialColor(
        baseColor = INACTIVE_DIM_BASE,
        emissive = ZERO_EMISSIVE
    )

    val NEUTRAL_OFF_COLOR = MuscleMaterialColor(
        baseColor = NEUTRAL_BODY_BASE,
        emissive = ZERO_EMISSIVE
    )

    /** IEC 61966-2-1 sRGB [0, 1] -> linear RGB channel conversion for Filament PBR parameters. */
    fun srgbToLinear(c: Float): Float {
        val clamped = c.coerceIn(0f, 1f)
        return if (clamped <= 0.04045f) {
            clamped / 12.92f
        } else {
            ((clamped + 0.055f) / 1.055f).pow(2.4f)
        }
    }

    fun srgbHexToLinearRgb(argbHex: Int): LinearRgb {
        val r = ((argbHex ushr 16) and 0xFF) / 255f
        val g = ((argbHex ushr 8) and 0xFF) / 255f
        val b = (argbHex and 0xFF) / 255f
        return LinearRgb(srgbToLinear(r), srgbToLinear(g), srgbToLinear(b))
    }

    /**
     * Resolves every canonical muscle key to [MuscleHeatTier.PRIMARY] (first listed target),
     * [MuscleHeatTier.SECONDARY] (remaining synergists), or [MuscleHeatTier.INACTIVE].
     */
    fun resolveTiers(targetMuscles: List<String>): Map<String, MuscleHeatTier> {
        val normalized = targetMuscles.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        val primary = normalized.firstOrNull()
        val secondarySet = normalized.drop(1).toSet()
        return buildMap(CanonicalRigNames.MUSCLE_KEYS.size) {
            for (key in CanonicalRigNames.MUSCLE_KEYS) {
                put(
                    key,
                    when {
                        key == primary -> MuscleHeatTier.PRIMARY
                        key in secondarySet -> MuscleHeatTier.SECONDARY
                        else -> MuscleHeatTier.INACTIVE
                    }
                )
            }
        }
    }

    fun materialColorFor(tier: MuscleHeatTier, heatmapEnabled: Boolean): MuscleMaterialColor {
        if (!heatmapEnabled) return NEUTRAL_OFF_COLOR
        return when (tier) {
            MuscleHeatTier.PRIMARY -> PRIMARY_COLOR
            MuscleHeatTier.SECONDARY -> SECONDARY_COLOR
            MuscleHeatTier.INACTIVE -> INACTIVE_DIM_COLOR
        }
    }

    /**
     * Optimal camera orbit yaw (degrees, matching `OrbitCameraMath` where `+90°` is front and `-90°` is rear)
     * to showcase the given muscle zone clearly when tapped in the legend.
     */
    fun bestCameraYawDeg(muscleKey: String): Float = when (muscleKey.trim().lowercase()) {
        "lats", "upper_back", "traps", "rear_delts", "glutes", "hamstrings", "calves", "triceps" -> -62f
        "shoulders", "forearms" -> 28f
        else -> 58f // chest, core, biceps, quads (front 3/4)
    }
}
