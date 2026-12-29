package com.wodgen.ultimate.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.provider.Settings
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wodgen.ultimate.engine.animation.ExerciseAnimationCatalog
import com.wodgen.ultimate.engine.animation.KinematicsEvaluator
import com.wodgen.ultimate.engine.animation.MutableEvaluatedPose
import com.wodgen.ultimate.engine.animation.RenderPool3D
import com.wodgen.ultimate.engine.animation.StageCamera3D
import com.wodgen.ultimate.engine.animation.StageSceneRenderer3D
import com.wodgen.ultimate.ui.theme.LocalModeAccent
import com.wodgen.ultimate.ui.theme.WodColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val THUMBNAIL_FRAME_INTERVAL_NANOS = 40_000_000L // ~25 fps for smooth, low-power list previews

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

internal class ThumbnailRenderResources {
    val poseBuffer = MutableEvaluatedPose()
    val renderPool = RenderPool3D()
    val stageCanvas = ComposeStageCanvas(strokeScale = 0.62f)
}

internal val LocalThumbnailClock = compositionLocalOf<FloatState?> { null }
internal val LocalThumbnailReducedMotion = compositionLocalOf { false }
internal val LocalThumbnailResources = compositionLocalOf<ThumbnailRenderResources?> { null }

private fun isSystemReducedMotion(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }.getOrDefault(false)
}

/**
 * Provides a single shared, lifecycle-aware and scroll-aware ~25fps animation clock + reusable
 * zero-allocation 3D render pool for all [ExerciseAnimationThumbnail] items inside a screen/list.
 *
 * Pauses automatically while [isScrolling] is true, when backgrounded, or under reduced motion.
 */
@Composable
fun ThumbnailAnimationScope(
    isScrolling: Boolean = false,
    paused: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = remember(context) { isSystemReducedMotion(context) }
    val resources = remember { ThumbnailRenderResources() }
    val clockSecState = remember { mutableFloatStateOf(0f) }

    var isLifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> isLifecycleStarted = true
                Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldAnimate = !reducedMotion && isLifecycleStarted && !isScrolling && !paused

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastEmitNanos: Long? = null
        while (true) {
            withFrameNanos { nowNanos ->
                val prev = lastEmitNanos
                if (prev == null) {
                    lastEmitNanos = nowNanos
                } else {
                    val deltaNanos = nowNanos - prev
                    if (deltaNanos >= THUMBNAIL_FRAME_INTERVAL_NANOS) {
                        val dtSec = (deltaNanos / 1_000_000_000f).coerceIn(0f, 0.08f)
                        clockSecState.floatValue += dtSec
                        lastEmitNanos = nowNanos
                    }
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalThumbnailClock provides clockSecState,
        LocalThumbnailReducedMotion provides reducedMotion,
        LocalThumbnailResources provides resources,
        content = content
    )
}

/**
 * Compact live 3D movement preview tile for exercise catalog rows, workout previews, and swap lists.
 * Reads the shared clock exclusively inside Canvas draw scope for zero per-frame recompositions.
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
    val spec = remember(exerciseId) { ExerciseAnimationCatalog.get(exerciseId) } ?: return
    val accent = LocalModeAccent.current
    val webpThumb by produceState<ImageBitmap?>(
        initialValue = WebpThumbnailCache.get(exerciseId),
        key1 = exerciseId
    ) {
        if (value == null) {
            value = WebpThumbnailCache.load(context, exerciseId)
        }
    }
    val sharedClock = LocalThumbnailClock.current
    val reducedMotion = LocalThumbnailReducedMotion.current
    val sharedResources = LocalThumbnailResources.current
    val fallbackResources = remember { if (sharedResources == null) ThumbnailRenderResources() else null }
    val resources = sharedResources ?: fallbackResources!!

    // Deterministic slight phase stagger per exercise so adjacent rows don't move in robotic lockstep.
    val phaseOffset = remember(exerciseId) {
        (abs(exerciseId.hashCode()) % 100) / 100f
    }
    val durationSec = remember(spec.cycleDurationMs) {
        (spec.cycleDurationMs / 1000f).coerceAtLeast(0.6f)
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
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = if (reducedMotion || sharedClock == null) {
                        spec.teachingFrameT
                    } else {
                        KinematicsEvaluator.wrapUnit((sharedClock.floatValue / durationSec) + phaseOffset)
                    }
                    resources.stageCanvas.withDrawScope(this) { canvas ->
                        StageSceneRenderer3D.renderThumbnailFrame(
                            canvas = canvas,
                            spec = spec,
                            t = t,
                            yawDeg = spec.lateral.defaultYawDeg,
                            pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                            poseBuffer = resources.poseBuffer,
                            pool = resources.renderPool,
                            accentArgb = accent.primary.toArgb()
                        )
                    }
                }
            }
        }
    }
}
