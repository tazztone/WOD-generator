package com.wodgen.ultimate.ui.animation3d

import android.util.Log
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Encapsulates studio lighting, procedural specular reflection IBL, shadow map tuning,
 * and ACES color grading for one [FilamentStageController], guaranteeing deterministic cleanup.
 */
internal class FilamentStudioLighting(
    private val engine: Engine,
    private val scene: Scene,
    private val view: View
) {
    private val keyLightEntity: Int = EntityManager.get().create()
    private val rimLightEntity: Int = EntityManager.get().create()
    private val skybox: Skybox
    private val reflectionCubemap: Texture?
    private val indirectLight: IndirectLight
    private val colorGrading: ColorGrading?

    init {
        view.antiAliasing = View.AntiAliasing.FXAA
        view.isPostProcessingEnabled = true
        view.setShadowType(View.ShadowType.PCF)

        colorGrading = runCatching {
            ColorGrading.Builder()
                .toneMapper(ToneMapper.ACES())
                .contrast(1.04f)
                .saturation(1.05f)
                .build(engine)
        }.onFailure {
            Log.w(TAG, "ColorGrading build skipped: ${it.message}")
        }.getOrNull()
        if (colorGrading != null) {
            view.colorGrading = colorGrading
        }

        // Match WodColors.Canvas (#090B0E) in linear RGB
        val bgR = FilamentRuntime.srgbToLinear(0x09 / 255f)
        val bgG = FilamentRuntime.srgbToLinear(0x0B / 255f)
        val bgB = FilamentRuntime.srgbToLinear(0x0E / 255f)
        skybox = Skybox.Builder().color(bgR, bgG, bgB, 1f).build(engine)
        scene.skybox = skybox

        // 3-band spherical harmonics diffuse irradiance
        val shBands = floatArrayOf(
            0.46f, 0.50f, 0.58f,
            0.00f, 0.14f, 0.18f,
            0.02f, 0.02f, 0.04f,
            0.08f, 0.09f, 0.11f,
            0.00f, 0.00f, 0.00f,
            0.00f, 0.00f, 0.00f,
            -0.02f, -0.02f, -0.02f,
            0.00f, 0.00f, 0.00f,
            0.03f, 0.03f, 0.04f
        )

        reflectionCubemap = buildProceduralStudioCubemap(engine)
        val iblBuilder = IndirectLight.Builder()
            .irradiance(3, shBands)
            .intensity(16_500f)
        if (reflectionCubemap != null) {
            iblBuilder.reflections(reflectionCubemap)
        }
        indirectLight = iblBuilder.build(engine)
        scene.indirectLight = indirectLight

        // Sculpted 3/4 overhead studio key light with tuned soft PCF shadow options
        val shadowOptions = LightManager.ShadowOptions().apply {
            mapSize = 1024
            shadowCascades = 1
            constantBias = 0.0012f
            normalBias = 0.5f
            screenSpaceContactShadows = true
            stable = true
        }
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.985f, 0.96f)
            .intensity(72_000f)
            .direction(-0.44f, -0.74f, -0.50f)
            .castShadows(true)
            .shadowOptions(shadowOptions)
            .build(engine, keyLightEntity)
        scene.addEntity(keyLightEntity)

        // Crisp cool edge/rim fill separating sculpted anatomy & gunmetal props from #090B0E backdrop
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.78f, 0.88f, 1.0f)
            .intensity(40_000f)
            .direction(0.56f, -0.24f, 0.79f)
            .castShadows(false)
            .build(engine, rimLightEntity)
        scene.addEntity(rimLightEntity)
    }

    fun destroy() {
        runCatching {
            scene.removeEntity(keyLightEntity)
            scene.removeEntity(rimLightEntity)
            engine.destroyEntity(keyLightEntity)
            engine.destroyEntity(rimLightEntity)
            EntityManager.get().destroy(keyLightEntity)
            EntityManager.get().destroy(rimLightEntity)
        }
        runCatching { engine.destroyIndirectLight(indirectLight) }
        reflectionCubemap?.let { tex -> runCatching { engine.destroyTexture(tex) } }
        runCatching { engine.destroySkybox(skybox) }
        colorGrading?.let { cg -> runCatching { engine.destroyColorGrading(cg) } }
    }

    companion object {
        private const val TAG = "FilamentStudioLighting"

        /**
         * Builds a tiny 16x16 mipmapped studio softbox cubemap at runtime (0 KB APK cost)
         * so dielectric props and sculpted muscles catch crisp overhead & rim specular sheen.
         */
        private fun buildProceduralStudioCubemap(engine: Engine): Texture? = runCatching {
            val size = 16
            val levels = 5 // 16 -> 8 -> 4 -> 2 -> 1
            val texture = Texture.Builder()
                .width(size)
                .height(size)
                .levels(levels)
                .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
                .format(Texture.InternalFormat.RGBA8)
                .build(engine)

            val faceBytes = size * size * 4
            val buffer = ByteBuffer.allocateDirect(faceBytes * 6)

            for (face in 0 until 6) {
                for (py in 0 until size) {
                    val v = ((py + 0.5f) / size) * 2f - 1f
                    for (px in 0 until size) {
                        val u = ((px + 0.5f) / size) * 2f - 1f
                        var dx: Float
                        var dy: Float
                        var dz: Float
                        when (face) {
                            0 -> { dx = 1f; dy = -v; dz = -u }  // +X
                            1 -> { dx = -1f; dy = -v; dz = u }  // -X
                            2 -> { dx = u; dy = 1f; dz = v }    // +Y (overhead softbox)
                            3 -> { dx = u; dy = -1f; dz = -v }  // -Y (dark studio floor)
                            4 -> { dx = u; dy = -v; dz = 1f }   // +Z
                            else -> { dx = -u; dy = -v; dz = -1f } // -Z
                        }
                        val invLen = 1f / sqrt(dx * dx + dy * dy + dz * dz)
                        dx *= invLen; dy *= invLen; dz *= invLen

                        // Soft overhead key panel + subtle cool rim strip + dark studio floor
                        val keyDot = max(0f, dx * 0.36f + dy * 0.84f + dz * 0.40f)
                        val rimDot = max(0f, -dx * 0.58f + dy * 0.28f - dz * 0.76f)
                        val skyGrad = ((dy + 1f) * 0.5f).coerceIn(0f, 1f)

                        val softbox = keyDot * keyDot * keyDot * 0.72f
                        val rimGlow = rimDot * rimDot * rimDot * 0.42f
                        val base = 0.04f + 0.16f * skyGrad

                        val r = (base * 0.90f + softbox * 1.00f + rimGlow * 0.72f).coerceIn(0f, 1f)
                        val g = (base * 0.95f + softbox * 0.98f + rimGlow * 0.84f).coerceIn(0f, 1f)
                        val b = (base * 1.08f + softbox * 0.95f + rimGlow * 1.00f).coerceIn(0f, 1f)

                        buffer.put((r * 255f).toInt().toByte())
                        buffer.put((g * 255f).toInt().toByte())
                        buffer.put((b * 255f).toInt().toByte())
                        buffer.put(255.toByte())
                    }
                }
            }
            buffer.rewind()
            val descriptor = Texture.PixelBufferDescriptor(
                buffer,
                Texture.Format.RGBA,
                Texture.Type.UBYTE
            )
            texture.setImage(engine, 0, 0, 0, 0, size, size, 6, descriptor)
            texture.generateMipmaps(engine)
            texture
        }.onFailure {
            Log.w(TAG, "Procedural studio cubemap unavailable; falling back to diffuse SH IBL: ${it.message}")
        }.getOrNull()
    }
}
