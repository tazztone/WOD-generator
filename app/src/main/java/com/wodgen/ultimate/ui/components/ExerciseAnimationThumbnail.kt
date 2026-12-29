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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object WebpThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(64)

    fun get(exerciseId: String): ImageBitmap? = cache.get(exerciseId)

    suspend fun load(context: Context, exerciseId: String): ImageBitmap? {
        cache.get(exerciseId)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                context.applicationContext.assets.open("animations/thumbs/$exerciseId.webp").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()?.also { bmp ->
                cache.put(exerciseId, bmp)
            }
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
 * Compact 3D movement preview tile backed by pre-rendered 224x224 WebP thumbnails decoded off-thread.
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
    val interactiveModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .clip(shape)
            .semantics {
                role = Role.Button
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .clickable(onClick = onClick)
    } else {
        Modifier
            .size(size)
            .clip(shape)
    }

    Surface(
        shape = shape,
        color = WodColors.Canvas,
        border = BorderStroke(1.dp, if (onClick != null) accent.border.copy(alpha = 0.55f) else WodColors.Line),
        modifier = modifier.then(interactiveModifier)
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
            val bitmap = webpThumb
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
