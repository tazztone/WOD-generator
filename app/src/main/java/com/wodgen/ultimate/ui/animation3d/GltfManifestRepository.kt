package com.wodgen.ultimate.ui.animation3d

import android.content.Context
import com.wodgen.ultimate.engine.animation.gltf.AnimationManifest
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import kotlinx.serialization.json.Json

/**
 * Loads and caches `assets/animations/manifest.json` in memory.
 * Returns null gracefully if the manifest or clip is not present.
 */
object GltfManifestRepository {
    private const val MANIFEST_ASSET_PATH = "animations/manifest.json"

    private val json = Json {
        ignoreUnknownKeys = true
    }

    @Volatile
    private var cachedManifest: AnimationManifest? = null

    @Volatile
    private var loadAttempted: Boolean = false

    fun getManifest(context: Context): AnimationManifest? {
        if (!loadAttempted) {
            synchronized(this) {
                if (!loadAttempted) {
                    cachedManifest = runCatching {
                        context.applicationContext.assets.open(MANIFEST_ASSET_PATH).bufferedReader().use { reader ->
                            json.decodeFromString(AnimationManifest.serializer(), reader.readText())
                        }
                    }.getOrNull()
                    loadAttempted = true
                }
            }
        }
        return cachedManifest
    }

    fun getClip(context: Context, exerciseId: String): GltfClipEntry? =
        getManifest(context)?.clips?.get(exerciseId)
}
