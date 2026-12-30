package com.wodgen.ultimate.ui.animation3d

import android.content.Context
import android.os.Looper
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.wodgen.ultimate.engine.animation.gltf.MuscleHeatmapPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * Explicit renderer selection switch for [com.wodgen.ultimate.ui.components.ExerciseAnimationStage].
 * - [AUTO]: uses Filament when native libraries + glTF clip are available, else WebP fallback.
 * - [FORCE_FILAMENT]: requires Filament when available (used by debug gallery & smoke tests).
 * - [FORCE_CANVAS]: always uses non-Filament fallback (used by Robolectric JVM tests & kill switch).
 */
enum class StageRendererMode {
    AUTO,
    FORCE_FILAMENT,
    FORCE_CANVAS
}

val LocalStageRendererMode = staticCompositionLocalOf { StageRendererMode.AUTO }

/**
 * Process-scoped Google Filament singleton owning heavy native objects ([Engine],
 * [UbershaderProvider], [AssetLoader], [ResourceLoader]) and a bounded raw-byte cache
 * for shared prop assets so opening/closing modals avoids redundant disk I/O and engine init.
 *
 * Filament enforces strict thread affinity: initialization and native calls must occur on the
 * Android main thread.
 */
object FilamentRuntime {
    private const val TAG = "FilamentRuntime"
    private const val PROP_CACHE_MAX_BYTES = 1_500_000 // ~1.5 MB cap for shared props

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

    private val propByteCache = object : LruCache<String, ByteArray>(PROP_CACHE_MAX_BYTES) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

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

    /**
     * Reads a glTF `.glb` asset into a direct [ByteBuffer] on [Dispatchers.IO].
     * Shared prop assets (`animations/props/...`) are cached in memory for zero-I/O clip switches.
     */
    suspend fun loadGlbBufferAsync(context: Context, assetPath: String, cacheBytes: Boolean = false): ByteBuffer? {
        if (cacheBytes) {
            propByteCache.get(assetPath)?.let { cached ->
                return toDirectBuffer(cached)
            }
        }
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            val bytes = try {
                appContext.assets.open(assetPath).use { it.readBytes() }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to read asset '$assetPath': ${t.message}")
                null
            } ?: return@withContext null

            if (cacheBytes && bytes.size <= PROP_CACHE_MAX_BYTES / 2) {
                propByteCache.put(assetPath, bytes)
            }
            toDirectBuffer(bytes)
        }
    }

    private fun toDirectBuffer(bytes: ByteArray): ByteBuffer =
        ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            rewind()
        }

    private fun isMainThread(): Boolean {
        val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull() ?: return true
        return Looper.myLooper() == mainLooper
    }

    private fun ensureInitialized() {
        if (initAttempted) return
        if (!isMainThread()) {
            Log.w(TAG, "FilamentRuntime.ensureInitialized() called off main thread; deferring until main thread")
            return
        }
        synchronized(this) {
            if (initAttempted) return
            var engine: Engine? = null
            var provider: UbershaderProvider? = null
            var loader: AssetLoader? = null
            var resLoader: ResourceLoader? = null
            try {
                Filament.init()
                Gltfio.init()
                engine = Engine.create()
                provider = UbershaderProvider(engine)
                loader = AssetLoader(engine, provider, EntityManager.get())
                resLoader = ResourceLoader(engine)
                shared = SharedResources(
                    engine = engine,
                    materialProvider = provider,
                    assetLoader = loader,
                    resourceLoader = resLoader
                )
                nativeReady = true
            } catch (t: Throwable) {
                // Covers UnsatisfiedLinkError, NoClassDefFoundError, ExceptionInInitializerError,
                // and devices lacking GLES 3.0 support. Clean up any partially created resources.
                Log.w(TAG, "Filament unavailable on this device/runtime: ${t.javaClass.simpleName}: ${t.message}")
                runCatching { resLoader?.destroy() }
                runCatching { loader?.destroy() }
                runCatching { provider?.destroyMaterials(); provider?.destroy() }
                runCatching { engine?.destroy() }
                shared = null
                nativeReady = false
            } finally {
                initAttempted = true
            }
        }
    }

    /** IEC 61966-2-1 sRGB -> linear channel conversion for Filament PBR `baseColorFactor`. */
    fun srgbToLinear(c: Float): Float = MuscleHeatmapPalette.srgbToLinear(c)

    fun colorToLinearRgba(color: Color, out: FloatArray) {
        out[0] = srgbToLinear(color.red)
        out[1] = srgbToLinear(color.green)
        out[2] = srgbToLinear(color.blue)
        out[3] = color.alpha
    }
}
