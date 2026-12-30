package com.wodgen.ultimate.engine.animation

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Pure-Kotlin movement phase keys shared between `manifest.json`, Blender `PHASE:` markers,
 * and Compose UI cue synchronization.
 */
@Serializable
enum class PhaseKey {
    SET,
    DESCEND,
    BOTTOM,
    DRIVE_UP,
    PULL,
    SQUEEZE,
    LOWER,
    PUSH,
    LOCKOUT,
    CURL_UP,
    REACH,
    LOAD,
    JUMP,
    LAND,
    STEP_DOWN
}

/**
 * Phase-triggered 2D overlay guides projected from live Filament skeleton joint transforms.
 */
@Serializable
enum class FormGuide {
    NONE,
    SQUAT_DEPTH_LINE,
    PLANK_ALIGNMENT,
    BAR_PATH_LINE,
    CHIN_OVER_BAR,
    NEUTRAL_SPINE,
    LOCKOUT_STACK
}

/**
 * Driver joint sampled from the loaded glTF clip into a 3D-projected motion-path arc.
 */
@Serializable
enum class MotionPathTarget {
    NONE,
    HIP,
    CHEST,
    HAND,
    FOOT
}

/**
 * Pure-Kotlin orbit camera angle helpers shared across Filament camera presets and Compose UI.
 */
object OrbitCameraMath {
    const val DEFAULT_PITCH_DEG = 10f
    const val MIN_PITCH_DEG = 4f
    const val MAX_PITCH_DEG = 34f

    const val PRESET_SIDE_YAW = 0f
    const val PRESET_THREE_QUARTER_YAW = 32f
    const val PRESET_FRONT_YAW = 86f

    fun clampPitchDeg(raw: Float): Float = raw.coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)

    fun normalizeYawDeg(raw: Float): Float {
        var a = raw % 360f
        if (a > 180f) a -= 360f
        if (a <= -180f) a += 360f
        return a
    }

    fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float = normalizeYawDeg(toDeg - fromDeg)

    fun isNearAngle(currentDeg: Float, targetDeg: Float, toleranceDeg: Float = 8f): Boolean =
        abs(shortestAngleDelta(currentDeg, targetDeg)) <= toleranceDeg

    fun wrapUnit(rawT: Float): Float {
        val m = rawT % 1f
        return if (m < 0f) m + 1f else m
    }
}
