package com.wodgen.ultimate.ui.animation3d

import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.Camera
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.FilamentAsset
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import com.wodgen.ultimate.engine.animation.gltf.CanonicalRigNames
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import com.wodgen.ultimate.engine.animation.gltf.ManifestPhaseWindow
import com.wodgen.ultimate.engine.animation.gltf.MuscleHeatmapPalette
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Per-host lightweight Filament controller bound to one [TextureView].
 * Borrows the process-scoped [FilamentRuntime.SharedResources] and destroys ONLY per-host
 * objects (SwapChain, Renderer, Scene, View, Camera, lights, loaded assets) on teardown.
 */
internal class FilamentStageController(
    private val context: Context,
    private val shared: FilamentRuntime.SharedResources,
    val projectedSkeleton: ProjectedSkeleton2D,
    private val onOverlayUpdated: () -> Unit
) {
    private val engine = shared.engine
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity: Int = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val choreographer: Choreographer = Choreographer.getInstance()

    private val keyLightEntity: Int = EntityManager.get().create()
    private val rimLightEntity: Int = EntityManager.get().create()
    private val indirectLight: IndirectLight
    private val skybox: Skybox

    private var uiHelper: UiHelper? = null
    private var textureView: TextureView? = null
    private var swapChain: SwapChain? = null
    private var viewportWidth: Int = 1
    private var viewportHeight: Int = 1

    private var loadedPackPath: String? = null
    private var packAsset: FilamentAsset? = null
    private val bindLocalTransforms = HashMap<Int, FloatArray>()
    private val jointEntities = HashMap<String, Int>()
    private val muscleMaterials = HashMap<String, MaterialInstance>()
    private var bodyMaterial: MaterialInstance? = null
    private val propAssets = mutableListOf<FilamentAsset>()

    private var activeClip: GltfClipEntry? = null
    private var activeClipIndex: Int = -1
    private var currentT: Float = 0f
    private var currentYawDeg: Float = 26f
    private var currentPitchDeg: Float = 10f
    private var accentColor: Color = Color(0xFFD2FF3A)
    private var currentMuscles: List<String> = emptyList()
    private var heatmapEnabled: Boolean = false
    private var continuous: Boolean = false
    private var dirty: Boolean = true
    private var callbackScheduled: Boolean = false
    private var firstFrameRendered: Boolean = false
    private var destroyed: Boolean = false

    private val scratchMat16 = FloatArray(16)
    private val scratchViewMat = DoubleArray(16)
    private val scratchProjMat = DoubleArray(16)
    private val scratchLinearRgba = FloatArray(4)

    init {
        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.FXAA
        view.isPostProcessingEnabled = true

        // Match WodColors.Canvas (#090B0E) in linear RGB
        val bgR = FilamentRuntime.srgbToLinear(0x09 / 255f)
        val bgG = FilamentRuntime.srgbToLinear(0x0B / 255f)
        val bgB = FilamentRuntime.srgbToLinear(0x0E / 255f)
        skybox = Skybox.Builder().color(bgR, bgG, bgB, 1f).build(engine)
        scene.skybox = skybox

        // 3-band spherical harmonics IBL (balanced ambient so sculpted forms show clear light-to-shadow depth)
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
        indirectLight = IndirectLight.Builder()
            .irradiance(3, shBands)
            .intensity(15_000f)
            .build(engine)
        scene.indirectLight = indirectLight

        // Sculpted 3/4 overhead studio key light (prevents flat chalk-white blowout while casting crisp shadows)
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.99f, 0.97f)
            .intensity(68_000f)
            .direction(-0.42f, -0.78f, -0.46f)
            .castShadows(true)
            .build(engine, keyLightEntity)
        scene.addEntity(keyLightEntity)

        // Crisp cool edge/rim fill separating gunmetal props and silhouette from #090B0E backdrop
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.76f, 0.86f, 1.0f)
            .intensity(36_000f)
            .direction(0.58f, -0.28f, 0.76f)
            .castShadows(false)
            .build(engine, rimLightEntity)
        scene.addEntity(rimLightEntity)
    }

    fun attachTo(viewTarget: TextureView) {
        if (destroyed) return
        textureView = viewTarget
        viewTarget.alpha = 0f // Mask first-frame ubershader compile hitch
        val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
            renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    if (destroyed) return
                    swapChain?.let { engine.destroySwapChain(it) }
                    swapChain = engine.createSwapChain(surface)
                    requestRender()
                }

                override fun onDetachedFromSurface() {
                    swapChain?.let {
                        engine.destroySwapChain(it)
                        engine.flushAndWait()
                        swapChain = null
                    }
                }

                override fun onResized(width: Int, height: Int) {
                    if (destroyed || width <= 0 || height <= 0) return
                    viewportWidth = width
                    viewportHeight = height
                    view.viewport = Viewport(0, 0, width, height)
                    val aspect = width.toDouble() / height.toDouble()
                    camera.setProjection(36.0, aspect, 0.1, 40.0, Camera.Fov.VERTICAL)
                    requestRender()
                }
            }
            attachTo(viewTarget)
        }
        uiHelper = helper
    }

    fun setClip(entry: GltfClipEntry) {
        if (destroyed) return
        if (activeClip?.exerciseId == entry.exerciseId && packAsset != null) return
        activeClip = entry

        if (loadedPackPath != entry.packAssetPath || packAsset == null) {
            unloadPackAsset()
            loadPackAsset(entry.packAssetPath)
        }

        // Resolve clip strictly by action name (never integer index)
        activeClipIndex = -1
        val animator = packAsset?.instance?.animator
        if (animator != null) {
            for (i in 0 until animator.animationCount) {
                if (animator.getAnimationName(i) == entry.clipName) {
                    activeClipIndex = i
                    break
                }
            }
        }

        // Reset all node local transforms to bind pose so un-keyed channels never leak across clips
        resetToBindPose()
        rebuildProps(entry)
        applyAccentMaterial(accentColor)
        applyMuscleHeatmap(currentMuscles, heatmapEnabled)
        preSampleMotionPath3D(entry)
        requestRender()
    }

    fun updateState(
        t: Float,
        yawDeg: Float,
        pitchDeg: Float,
        accent: Color,
        targetMuscles: List<String>,
        showMuscleHeatmap: Boolean,
        isContinuous: Boolean
    ) {
        if (destroyed) return
        val accentChanged = accent != accentColor
        val heatmapChanged = targetMuscles != currentMuscles || showMuscleHeatmap != heatmapEnabled
        val poseChanged = t != currentT || yawDeg != currentYawDeg || pitchDeg != currentPitchDeg
        currentT = t
        currentYawDeg = yawDeg
        currentPitchDeg = pitchDeg
        continuous = isContinuous
        if (accentChanged) {
            accentColor = accent
            applyAccentMaterial(accent)
        }
        if (heatmapChanged) {
            currentMuscles = targetMuscles
            heatmapEnabled = showMuscleHeatmap
            applyMuscleHeatmap(targetMuscles, showMuscleHeatmap)
        }
        if (poseChanged || accentChanged || heatmapChanged || isContinuous) {
            requestRender()
        }
    }

    private fun requestRender() {
        dirty = true
        if (!callbackScheduled && !destroyed) {
            callbackScheduled = true
            choreographer.postFrameCallback(frameCallback)
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            callbackScheduled = false
            if (destroyed) return
            renderOnce(frameTimeNanos)
            if (continuous || dirty) {
                callbackScheduled = true
                choreographer.postFrameCallback(this)
            }
        }
    }

    private fun renderOnce(frameTimeNanos: Long) {
        val sc = swapChain ?: return
        val helper = uiHelper ?: return
        if (!helper.isReadyToRender) return
        dirty = false

        val clip = activeClip
        val asset = packAsset
        if (clip != null && asset != null) {
            val animator = asset.instance.animator
            if (activeClipIndex >= 0) {
                val timeSec = (currentT.coerceIn(0f, 1f)) * clip.durationSec
                animator.applyAnimation(activeClipIndex, timeSec)
                animator.updateBoneMatrices()
            }
            updateOrbitCamera(clip, currentYawDeg, currentPitchDeg)
            updateProjectedSkeleton(clip)
        }

        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
            if (!firstFrameRendered) {
                firstFrameRendered = true
                textureView?.post { textureView?.alpha = 1f }
            }
        }
    }

    private fun updateOrbitCamera(clip: GltfClipEntry, yawDeg: Float, pitchDeg: Float) {
        val yawRad = yawDeg * (PI / 180.0)
        val pitchRad = pitchDeg * (PI / 180.0)
        val cosPitch = cos(pitchRad)
        val sinPitch = sin(pitchRad)
        // glTF +Z forward, +X left, -X right: yaw=0 places camera on athlete's right (-X) facing right on screen
        val dirX = -cos(yawRad) * cosPitch
        val dirY = sinPitch
        val dirZ = sin(yawRad) * cosPitch

        val dist = clip.cameraDist.toDouble()
        val tx = clip.target.x.toDouble()
        val ty = clip.target.y.toDouble()
        val tz = clip.target.z.toDouble()

        camera.lookAt(
            tx + dirX * dist, ty + dirY * dist, tz + dirZ * dist,
            tx, ty, tz,
            0.0, 1.0, 0.0
        )
    }

    private fun updateProjectedSkeleton(clip: GltfClipEntry) {
        camera.getViewMatrix(scratchViewMat)
        camera.getProjectionMatrix(scratchProjMat)
        projectedSkeleton.beginFrame(
            viewMat = scratchViewMat,
            projMat = scratchProjMat,
            viewportW = viewportWidth.toFloat(),
            viewportH = viewportHeight.toFloat(),
            yawDeg = currentYawDeg
        )
        val tm = engine.transformManager
        for ((name, entity) in jointEntities) {
            val inst = tm.getInstance(entity)
            if (inst != 0) {
                tm.getWorldTransform(inst, scratchMat16)
                projectedSkeleton.recordJointWorld(name, scratchMat16[12], scratchMat16[13], scratchMat16[14])
            }
        }
        projectedSkeleton.projectMotionPath()
        onOverlayUpdated()
    }

    private fun preSampleMotionPath3D(clip: GltfClipEntry) {
        projectedSkeleton.clearMotionPath()
        val targetNodeName = when (clip.motionPathTarget) {
            MotionPathTarget.NONE -> return
            MotionPathTarget.HIP -> CanonicalRigNames.HIPS
            MotionPathTarget.CHEST -> CanonicalRigNames.CHEST
            MotionPathTarget.HAND -> {
                if (clip.props.any { it.attachNode == CanonicalRigNames.PROP_BARBELL }) {
                    CanonicalRigNames.PROP_BARBELL
                } else {
                    CanonicalRigNames.HAND_R
                }
            }
            MotionPathTarget.FOOT -> CanonicalRigNames.TOES_R
        }
        val secondaryNodeName = if (
            clip.motionPathTarget == MotionPathTarget.HAND &&
            targetNodeName == CanonicalRigNames.HAND_R &&
            clip.props.any { it.attachNode == CanonicalRigNames.PROP_HAND_L }
        ) {
            CanonicalRigNames.HAND_L
        } else {
            null
        }
        val entity = jointEntities[targetNodeName] ?: return
        val secondaryEntity = secondaryNodeName?.let { jointEntities[it] }
        val animator = packAsset?.instance?.animator ?: return
        if (activeClipIndex < 0) return

        val tm = engine.transformManager
        val inst = tm.getInstance(entity)
        if (inst == 0) return
        val secInst = secondaryEntity?.let { tm.getInstance(it) } ?: 0

        val sampleCount = 28
        for (i in 0 until sampleCount) {
            val sampleT = i.toFloat() / sampleCount
            animator.applyAnimation(activeClipIndex, sampleT * clip.durationSec)
            animator.updateBoneMatrices()
            tm.getWorldTransform(inst, scratchMat16)
            projectedSkeleton.setMotionPathPoint3D(i, scratchMat16[12], scratchMat16[13], scratchMat16[14])
            if (secInst != 0) {
                tm.getWorldTransform(secInst, scratchMat16)
                projectedSkeleton.setSecondaryMotionPathPoint3D(i, scratchMat16[12], scratchMat16[13], scratchMat16[14])
            }
        }
        projectedSkeleton.finalizeMotionPath3D(sampleCount, hasSecondary = secInst != 0)
        // Restore currentT pose immediately
        animator.applyAnimation(activeClipIndex, currentT * clip.durationSec)
        animator.updateBoneMatrices()
    }

    private fun loadPackAsset(assetPath: String) {
        val bytes = runCatching { context.assets.open(assetPath).use { it.readBytes() } }.getOrNull() ?: return
        val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            rewind()
        }
        val asset = shared.assetLoader.createAsset(buffer) ?: return
        shared.resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)

        packAsset = asset
        loadedPackPath = assetPath

        // Cache bind-pose local transforms, named joint entities, and muscle MaterialInstances
        bindLocalTransforms.clear()
        jointEntities.clear()
        muscleMaterials.clear()
        bodyMaterial = null
        val tm = engine.transformManager
        val trackedNames = buildSet {
            addAll(CanonicalRigNames.DEFORMING_BONES)
            addAll(CanonicalRigNames.PROP_NODES)
        }
        for (entity in asset.entities) {
            val name = asset.getName(entity)
            if (name != null && name in trackedNames) {
                jointEntities[name] = entity
                val inst = tm.getInstance(entity)
                if (inst != 0) {
                    val mat = FloatArray(16)
                    tm.getTransform(inst, mat)
                    bindLocalTransforms[entity] = mat
                }
            }
        }
        for (mi in asset.instance.materialInstances) {
            val mName = mi.name
            if (mName == CanonicalRigNames.MAT_BODY) {
                bodyMaterial = mi
            } else if (mName.startsWith(CanonicalRigNames.MUSCLE_MATERIAL_PREFIX)) {
                val muscleKey = mName.removePrefix(CanonicalRigNames.MUSCLE_MATERIAL_PREFIX)
                muscleMaterials[muscleKey] = mi
            }
        }
    }

    private fun resetToBindPose() {
        val tm = engine.transformManager
        for ((entity, bindMat) in bindLocalTransforms) {
            val inst = tm.getInstance(entity)
            if (inst != 0) {
                tm.setTransform(inst, bindMat)
            }
        }
        packAsset?.instance?.animator?.updateBoneMatrices()
    }

    private fun rebuildProps(entry: GltfClipEntry) {
        clearProps()
        val tm = engine.transformManager
        for (binding in entry.props) {
            val bytes = runCatching { context.assets.open(binding.assetPath).use { it.readBytes() } }.getOrNull()
                ?: continue
            val buf = ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                rewind()
            }
            val propAsset = shared.assetLoader.createAsset(buf) ?: continue
            shared.resourceLoader.loadResources(propAsset)
            propAsset.releaseSourceData()
            scene.addEntities(propAsset.entities)
            propAssets += propAsset

            val attachName = binding.attachNode
            if (attachName != null) {
                val anchorEntity = jointEntities[attachName]
                if (anchorEntity != null) {
                    val childInst = tm.getInstance(propAsset.root)
                    val parentInst = tm.getInstance(anchorEntity)
                    if (childInst != 0 && parentInst != 0) {
                        tm.setParent(childInst, parentInst)
                    }
                }
            } else if (binding.staticPosition != null || binding.staticScale != null || binding.staticRotationDeg != null) {
                val rootInst = tm.getInstance(propAsset.root)
                if (rootInst != 0) {
                    val p = binding.staticPosition
                    val s = binding.staticScale
                    val r = binding.staticRotationDeg
                    val sx = s?.x ?: 1f; val sy = s?.y ?: 1f; val sz = s?.z ?: 1f
                    val tx = p?.x ?: 0f; val ty = p?.y ?: 0f; val tz = p?.z ?: 0f
                    val rx = (r?.x ?: 0f) * (PI / 180.0); val ry = (r?.y ?: 0f) * (PI / 180.0); val rz = (r?.z ?: 0f) * (PI / 180.0)
                    val cx = cos(rx).toFloat(); val sxr = sin(rx).toFloat()
                    val cy = cos(ry).toFloat(); val syr = sin(ry).toFloat()
                    val cz = cos(rz).toFloat(); val szr = sin(rz).toFloat()
                    // Column-major T * Rz * Ry * Rx * S
                    val m00 = (cy * cz) * sx
                    val m10 = (cy * szr) * sx
                    val m20 = (-syr) * sx
                    val m01 = (sxr * syr * cz - cx * szr) * sy
                    val m11 = (sxr * syr * szr + cx * cz) * sy
                    val m21 = (sxr * cy) * sy
                    val m02 = (cx * syr * cz + sxr * szr) * sz
                    val m12 = (cx * syr * szr - sxr * cz) * sz
                    val m22 = (cx * cy) * sz
                    val mat = floatArrayOf(
                        m00, m10, m20, 0f,
                        m01, m11, m21, 0f,
                        m02, m12, m22, 0f,
                        tx, ty, tz, 1f
                    )
                    tm.setTransform(rootInst, mat)
                }
            }
        }
    }

    private fun applyAccentMaterial(color: Color) {
        FilamentRuntime.colorToLinearRgba(color, scratchLinearRgba)
        fun updateAssetMaterials(asset: FilamentAsset?) {
            val instances = asset?.instance?.materialInstances ?: return
            for (mi in instances) {
                if (mi.name == CanonicalRigNames.MAT_ACCENT) {
                    runCatching {
                        mi.setParameter(
                            "baseColorFactor",
                            scratchLinearRgba[0],
                            scratchLinearRgba[1],
                            scratchLinearRgba[2],
                            scratchLinearRgba[3]
                        )
                    }
                }
            }
        }
        updateAssetMaterials(packAsset)
        propAssets.forEach { updateAssetMaterials(it) }
    }

    private fun applyMuscleHeatmap(muscles: List<String>, enabled: Boolean) {
        if (muscleMaterials.isEmpty() && bodyMaterial == null) return
        val active = enabled && muscles.isNotEmpty()
        val tiers = MuscleHeatmapPalette.resolveTiers(muscles)
        val bodyBase = if (active) MuscleHeatmapPalette.INACTIVE_DIM_BASE else MuscleHeatmapPalette.NEUTRAL_BODY_BASE
        bodyMaterial?.let { mi ->
            runCatching {
                mi.setParameter("baseColorFactor", bodyBase.r, bodyBase.g, bodyBase.b, 1f)
            }
        }
        for ((muscleKey, mi) in muscleMaterials) {
            val tier = tiers[muscleKey] ?: com.wodgen.ultimate.engine.animation.gltf.MuscleHeatTier.INACTIVE
            val style = MuscleHeatmapPalette.materialColorFor(tier, active)
            runCatching {
                mi.setParameter("baseColorFactor", style.baseColor.r, style.baseColor.g, style.baseColor.b, 1f)
            }
            runCatching {
                mi.setParameter("emissiveFactor", style.emissive.r, style.emissive.g, style.emissive.b)
            }
        }
    }

    private fun clearProps() {
        for (prop in propAssets) {
            scene.removeEntities(prop.entities)
            shared.assetLoader.destroyAsset(prop)
        }
        propAssets.clear()
    }

    private fun unloadPackAsset() {
        clearProps()
        packAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            shared.assetLoader.destroyAsset(asset)
        }
        packAsset = null
        loadedPackPath = null
        bindLocalTransforms.clear()
        jointEntities.clear()
        muscleMaterials.clear()
        bodyMaterial = null
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        choreographer.removeFrameCallback(frameCallback)
        uiHelper?.detach()
        uiHelper = null
        textureView = null
        unloadPackAsset()
        scene.removeEntity(keyLightEntity)
        scene.removeEntity(rimLightEntity)
        engine.destroyEntity(keyLightEntity)
        engine.destroyEntity(rimLightEntity)
        EntityManager.get().destroy(keyLightEntity)
        EntityManager.get().destroy(rimLightEntity)
        engine.destroyIndirectLight(indirectLight)
        engine.destroySkybox(skybox)
        swapChain?.let { engine.destroySwapChain(it) }
        swapChain = null
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.flushAndWait()
    }
}

@Composable
internal fun FilamentStageHost(
    clipEntry: GltfClipEntry,
    progressState: FloatState,
    yawState: FloatState,
    pitchState: FloatState,
    phases: List<ManifestPhaseWindow>,
    activePhaseIndex: Int,
    isPlaying: Boolean,
    isOrbiting: Boolean,
    isScrubbing: Boolean,
    accentColor: Color,
    targetMuscles: List<String>,
    showMuscleHeatmap: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shared = remember { FilamentRuntime.acquire() } ?: return
    val projectedSkeleton = remember { ProjectedSkeleton2D() }
    val overlayVersion = remember { mutableIntStateOf(0) }

    val controller = remember(shared) {
        FilamentStageController(
            context = context.applicationContext,
            shared = shared,
            projectedSkeleton = projectedSkeleton,
            onOverlayUpdated = { overlayVersion.intValue = overlayVersion.intValue + 1 }
        )
    }

    LaunchedEffect(clipEntry.exerciseId) {
        controller.setClip(clipEntry)
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    controller.attachTo(tv)
                }
            },
            update = {
                controller.updateState(
                    t = progressState.floatValue,
                    yawDeg = yawState.floatValue,
                    pitchDeg = pitchState.floatValue,
                    accent = accentColor,
                    targetMuscles = targetMuscles,
                    showMuscleHeatmap = showMuscleHeatmap,
                    isContinuous = isPlaying || isOrbiting || isScrubbing
                )
            },
            modifier = Modifier.fillMaxSize()
        )

        // Synchronized skeleton-driven 2D overlay (FormGuide + MotionPath + ScrubBar)
        StageOverlay2D(
            projectedSkeleton = projectedSkeleton,
            overlayVersion = overlayVersion.intValue,
            clipEntry = clipEntry,
            t = progressState.floatValue,
            phases = phases,
            activePhaseIndex = activePhaseIndex,
            isScrubbing = isScrubbing,
            isPlaying = isPlaying,
            accentColor = accentColor,
            modifier = Modifier.fillMaxSize()
        )
    }
}
