package com.wodgen.ultimate.ui.animation3d

import android.content.Context
import android.util.Log
import com.wodgen.ultimate.engine.animation.gltf.AnimationManifest
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Loads and caches `assets/animations/manifest.json` in memory.
 * Supports non-blocking `Dispatchers.IO` preloading while preserving synchronous access
 * once warmed, and logs parse errors instead of failing silently.
 */
object GltfManifestRepository {
    private const val TAG = "GltfManifestRepo"
    private const val MANIFEST_ASSET_PATH = "animations/manifest.json"

    private val json = Json {
        ignoreUnknownKeys = true
    }

    @Volatile
    private var cachedManifest: AnimationManifest? = null

    @Volatile
    private var loadAttempted: Boolean = false

    fun getClipIfCached(exerciseId: String): GltfClipEntry? =
        cachedManifest?.clips?.get(exerciseId)

    fun getManifest(context: Context): AnimationManifest? {
        if (!loadAttempted) {
            synchronized(this) {
                if (!loadAttempted) {
                    cachedManifest = loadFromAssets(context.applicationContext)
                    loadAttempted = true
                }
            }
        }
        return cachedManifest
    }

    suspend fun getManifestAsync(context: Context): AnimationManifest? {
        if (loadAttempted) return cachedManifest
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            getManifest(appCtx)
        }
    }

    fun getClip(context: Context, exerciseId: String): GltfClipEntry? =
        getManifest(context)?.clips?.get(exerciseId)

    suspend fun getClipAsync(context: Context, exerciseId: String): GltfClipEntry? =
        getManifestAsync(context)?.clips?.get(exerciseId)

    private fun loadFromAssets(appContext: Context): AnimationManifest? {
        return try {
            appContext.assets.open(MANIFEST_ASSET_PATH).bufferedReader().use { reader ->
                json.decodeFromString(AnimationManifest.serializer(), reader.readText())
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load $MANIFEST_ASSET_PATH: ${t.message}", t)
            null
        }
    }
}
