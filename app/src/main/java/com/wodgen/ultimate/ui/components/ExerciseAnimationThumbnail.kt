package com.wodgen.ultimate.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

internal object WebpThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(64)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    fun get(exerciseId: String): ImageBitmap? = cache.get(exerciseId)

    suspend fun load(context: Context, exerciseId: String): ImageBitmap? {
        cache.get(exerciseId)?.let { return it }

        val freshDeferred = CompletableDeferred<ImageBitmap?>()
        val existing = inFlight.putIfAbsent(exerciseId, freshDeferred)
        if (existing != null) {
            return existing.await()
        }

        val appCtx = context.applicationContext
        return try {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    appCtx.assets.open("animations/thumbs/$exerciseId.webp").use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
            if (decoded != null) {
                cache.put(exerciseId, decoded)
            }
            freshDeferred.complete(decoded)
            decoded
        } catch (t: Throwable) {
            freshDeferred.complete(null)
            throw t
        } finally {
            inFlight.remove(exerciseId, freshDeferred)
        }
    }
}

/**
 * Retained passthrough wrapper for list screens; static WebP thumbnails require no per-frame clock.
 */
@Composable
fun ThumbnailAnimationScope(
    isScrolling: Boolean = false,
    paused: Boolean = false,
    content: @Composable () -> Unit
) {
    content()
}

/**
 * Compact 3D movement preview tile backed by pre-rendered 224x224 WebP thumbnails decoded off-thread
 * with in-flight deduplication and compliant 48dp minimum touch targets when interactive.
 */
@Composable
fun ExerciseAnimationThumbnail(
    exerciseId: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    cornerRadius: Dp = 11.dp,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val accent = LocalModeAccent.current
    val webpThumb by produceState<ImageBitmap?>(
        initialValue = WebpThumbnailCache.get(exerciseId),
        key1 = exerciseId
    ) {
        if (value == null) {
            value = WebpThumbnailCache.load(context, exerciseId)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(shape)
                .semantics {
                    role = Role.Button
                    if (contentDescription != null) {
                        this.contentDescription = contentDescription
                    }
                }
                .clickable(onClick = onClick)
        ) {
            ThumbnailTileVisual(
                bitmap = webpThumb,
                size = size,
                shape = shape,
                borderColor = accent.border.copy(alpha = 0.55f)
            )
        }
    } else {
        ThumbnailTileVisual(
            bitmap = webpThumb,
            size = size,
            shape = shape,
            borderColor = WodColors.Line,
            modifier = modifier
        )
    }
}

@Composable
private fun ThumbnailTileVisual(
    bitmap: ImageBitmap?,
    size: Dp,
    shape: RoundedCornerShape,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = shape,
        color = WodColors.Canvas,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .size(size)
            .clip(shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(WodColors.PanelHover.copy(alpha = 0.85f), WodColors.Canvas)
                    )
                )
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
