package com.wodgen.ultimate.ui.animation3d

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import kotlin.math.pow

/**
 * Explicit renderer selection switch for [com.wodgen.ultimate.ui.components.ExerciseAnimationStage].
 * - [AUTO]: uses Filament when native libraries + glTF clip are available, else Canvas fallback.
 * - [FORCE_FILAMENT]: requires Filament when available (used by debug gallery & instrumented smoke tests).
 * - [FORCE_CANVAS]: always uses legacy Canvas renderer (used by Robolectric JVM tests & kill switch).
 */
enum class StageRendererMode {
    AUTO,
    FORCE_FILAMENT,
    FORCE_CANVAS
}

val LocalStageRendererMode = staticCompositionLocalOf { StageRendererMode.AUTO }

/**
 * Process-scoped Google Filament singleton owning heavy native objects ([Engine],
 * [UbershaderProvider], [AssetLoader], [ResourceLoader]) so opening/closing modals never
 * pays Engine creation cost or leaks native contexts.
 */
object FilamentRuntime {

    data class SharedResources(
        val engine: Engine,
        val materialProvider: UbershaderProvider,
        val assetLoader: AssetLoader,
        val resourceLoader: ResourceLoader
    )

    @Volatile
    private var initAttempted: Boolean = false

    @Volatile
    private var nativeReady: Boolean = false

    @Volatile
    private var shared: SharedResources? = null

    /**
     * Safely probes whether Filament native libraries (`libfilament-jni.so`, `libgltfio-jni.so`)
     * and an OpenGL ES 3.0+ engine can be created on this runtime. Returns false cleanly on JVM / Robolectric.
     */
    val isAvailable: Boolean
        get() {
            ensureInitialized()
            return nativeReady
        }

    fun acquire(): SharedResources? {
        ensureInitialized()
        return shared
    }

    private fun ensureInitialized() {
        if (initAttempted) return
        synchronized(this) {
            if (initAttempted) return
            try {
                Filament.init()
                Gltfio.init()
                val engine = Engine.create()
                val provider = UbershaderProvider(engine)
                val loader = AssetLoader(engine, provider, EntityManager.get())
                val resLoader = ResourceLoader(engine)
                shared = SharedResources(
                    engine = engine,
                    materialProvider = provider,
                    assetLoader = loader,
                    resourceLoader = resLoader
                )
                nativeReady = true
            } catch (_: Throwable) {
                // Covers UnsatisfiedLinkError, NoClassDefFoundError, ExceptionInInitializerError,
                // and devices lacking GLES 3.0 support.
                shared = null
                nativeReady = false
            } finally {
                initAttempted = true
            }
        }
    }

    /** IEC 61966-2-1 sRGB -> linear channel conversion for Filament PBR `baseColorFactor`. */
    fun srgbToLinear(c: Float): Float {
        val clamped = c.coerceIn(0f, 1f)
        return if (clamped <= 0.04045f) {
            clamped / 12.92f
        } else {
            ((clamped + 0.055f) / 1.055f).pow(2.4f)
        }
    }

    fun colorToLinearRgba(color: Color, out: FloatArray) {
        out[0] = srgbToLinear(color.red)
        out[1] = srgbToLinear(color.green)
        out[2] = srgbToLinear(color.blue)
        out[3] = color.alpha
    }
}
