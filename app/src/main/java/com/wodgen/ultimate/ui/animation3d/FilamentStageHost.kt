package com.wodgen.ultimate.ui.animation3d

import android.content.Context
import android.util.Log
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
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.FilamentAsset
import com.wodgen.ultimate.engine.animation.FormGuide
import com.wodgen.ultimate.engine.animation.MotionPathTarget
import com.wodgen.ultimate.engine.animation.PhaseKey
import com.wodgen.ultimate.engine.animation.gltf.CanonicalRigNames
import com.wodgen.ultimate.engine.animation.gltf.GltfClipEntry
import com.wodgen.ultimate.engine.animation.gltf.ManifestPhaseWindow
import com.wodgen.ultimate.engine.animation.gltf.ManifestPropBinding
import com.wodgen.ultimate.engine.animation.gltf.MuscleHeatTier
import com.wodgen.ultimate.engine.animation.gltf.MuscleHeatmapPalette
import kotlinx.coroutines.CancellationException
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Per-host lightweight Filament controller bound to one [TextureView].
 *
 * Architectural guarantees:
 * - Reads live `progressState`, `yawState`, and `pitchState` directly during VSync rendering so
 *   60–120 Hz playback/orbit produces **zero Compose recompositions**.
 * - Loads pack and prop `.glb` bytes off-thread on `Dispatchers.IO`, reusing unchanged static props
 *   (e.g. `studio_floor.glb`) across clip switches.
 * - Immediately suspends its `Choreographer` loop when the lifecycle stops.
 * - Destroys only per-host Filament objects with a single guarded `flushAndWait()`.
 */
internal class FilamentStageController(
    private val context: Context,
    private val shared: FilamentRuntime.SharedResources,
    private var progressState: FloatState,
    private var yawState: FloatState,
    private var pitchState: FloatState,
    val projectedSkeleton: ProjectedSkeleton2D,
    private val onOverlayUpdated: () -> Unit,
    private val onFirstFrameReady: () -> Unit
) {
    fun bindPoseStates(progress: FloatState, yaw: FloatState, pitch: FloatState) {
        progressState = progress
        yawState = yaw
        pitchState = pitch
    }
    private val engine = shared.engine
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity: Int = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val choreographer: Choreographer = Choreographer.getInstance()
    private val lighting: FilamentStudioLighting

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
    private var mannequinAccentMaterial: MaterialInstance? = null
    private val mountedProps = LinkedHashMap<ManifestPropBinding, FilamentAsset>()

    private var activeClip: GltfClipEntry? = null
    private var activeClipIndex: Int = -1
    private var activeClipRequestId: Int = 0
    private var currentMuscles: List<String> = emptyList()
    private var heatmapEnabled: Boolean = false
    private var peakMusclePulse: Boolean = false
    private var lifecycleActive: Boolean = true
    private var continuous: Boolean = false
    private var dirty: Boolean = true
    private var callbackScheduled: Boolean = false
    private var firstFrameRendered: Boolean = false
    private var destroyed: Boolean = false

    private val scratchMat16 = FloatArray(16)
    private val scratchViewMat = DoubleArray(16)
    private val scratchProjMat = DoubleArray(16)

    init {
        view.scene = scene
        view.camera = camera
        lighting = FilamentStudioLighting(engine, scene, view)
    }

    fun attachTo(viewTarget: TextureView) {
        if (destroyed) return
        textureView = viewTarget
        viewTarget.alpha = 0f // Revealed only after the first loaded-mannequin frame is submitted
        val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
            renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    if (destroyed) return
                    swapChain?.let { old -> runCatching { engine.destroySwapChain(old) } }
                    swapChain = runCatching { engine.createSwapChain(surface) }
                        .onFailure { Log.e(TAG, "createSwapChain failed: ${it.message}") }
                        .getOrNull()
                    requestRender()
                }

                override fun onDetachedFromSurface() {
                    swapChain?.let { sc ->
                        runCatching {
                            engine.destroySwapChain(sc)
                            if (!destroyed) {
                                engine.flushAndWait()
                            }
                        }
                        swapChain = null
                    }
                }

                override fun onResized(width: Int, height: Int) {
                    if (destroyed || width <= 0 || height <= 0) return
                    viewportWidth = width
                    viewportHeight = height
                    view.viewport = Viewport(0, 0, width, height)
                    val aspect = width.toDouble() / height.toDouble()
                    camera.setProjection(VERTICAL_FOV_DEG, aspect, 0.1, 40.0, Camera.Fov.VERTICAL)
                    requestRender()
                }
            }
            attachTo(viewTarget)
        }
        uiHelper = helper
    }

    /**
     * Loads any needed `.glb` pack and prop buffers off-thread on `Dispatchers.IO`,
     * then binds them onto Filament on the main thread. Stale requests are cleanly discarded.
     */
    suspend fun loadClipAsync(entry: GltfClipEntry) {
        if (destroyed) return
        if (activeClip?.exerciseId == entry.exerciseId && packAsset != null) return
        val requestId = ++activeClipRequestId
        val needNewPack = (loadedPackPath != entry.packAssetPath || packAsset == null)

        val packBuffer: ByteBuffer? = if (needNewPack) {
            FilamentRuntime.loadGlbBufferAsync(context, entry.packAssetPath, cacheBytes = false)
        } else {
            null
        }

        // Only load buffers for props not already mounted with an identical binding
        val neededPropBuffers = HashMap<ManifestPropBinding, ByteBuffer>()
        for (binding in entry.props) {
            if (!mountedProps.containsKey(binding)) {
                val buf = FilamentRuntime.loadGlbBufferAsync(context, binding.assetPath, cacheBytes = true)
                if (buf != null) {
                    neededPropBuffers[binding] = buf
                }
            }
        }

        if (destroyed || requestId != activeClipRequestId) return

        try {
            activeClip = entry
            if (needNewPack) {
                unloadPackAsset()
                if (packBuffer != null) {
                    mountPackAsset(entry.packAssetPath, packBuffer)
                }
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
            reconcileProps(entry, neededPropBuffers)
            applyMuscleHeatmap(currentMuscles, heatmapEnabled, peakMusclePulse)
            preSampleMotionPath3D(entry)
            requestRender()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to mount clip '${entry.exerciseId}': ${t.message}", t)
        }
    }

    fun updateControlState(
        targetMuscles: List<String>,
        showMuscleHeatmap: Boolean,
        isPeakPhase: Boolean,
        isContinuous: Boolean,
        isLifecycleActive: Boolean,
        renderNonce: Int
    ) {
        if (destroyed) return
        val heatmapChanged = targetMuscles != currentMuscles ||
            showMuscleHeatmap != heatmapEnabled ||
            isPeakPhase != peakMusclePulse
        val wasLifecycleActive = lifecycleActive
        val wasContinuous = continuous

        lifecycleActive = isLifecycleActive
        continuous = isContinuous

        if (!isLifecycleActive) {
            if (callbackScheduled) {
                choreographer.removeFrameCallback(frameCallback)
                callbackScheduled = false
            }
            return
        }

        if (heatmapChanged) {
            currentMuscles = targetMuscles
            heatmapEnabled = showMuscleHeatmap
            peakMusclePulse = isPeakPhase
            applyMuscleHeatmap(targetMuscles, showMuscleHeatmap, isPeakPhase)
        }
        if (heatmapChanged || isContinuous || !wasLifecycleActive || !wasContinuous || renderNonce != lastRenderNonce) {
            lastRenderNonce = renderNonce
            requestRender()
        }
    }

    private var lastRenderNonce: Int = -1

    fun requestRender() {
        dirty = true
        if (!callbackScheduled && !destroyed && lifecycleActive) {
            callbackScheduled = true
            choreographer.postFrameCallback(frameCallback)
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            callbackScheduled = false
            if (destroyed || !lifecycleActive) return
            renderOnce(frameTimeNanos)
            if (lifecycleActive && (continuous || dirty)) {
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
        val currentT = progressState.floatValue
        val currentYaw = yawState.floatValue
        val currentPitch = pitchState.floatValue

        if (clip != null && asset != null) {
            val animator = asset.instance.animator
            if (activeClipIndex >= 0) {
                val timeSec = currentT.coerceIn(0f, 1f) * clip.durationSec
                animator.applyAnimation(activeClipIndex, timeSec)
                animator.updateBoneMatrices()
            }
            updateOrbitCamera(clip, currentYaw, currentPitch)
            updateProjectedSkeleton(clip, currentYaw)
        }

        val rendered = runCatching {
            if (renderer.beginFrame(sc, frameTimeNanos)) {
                renderer.render(view)
                renderer.endFrame()
                true
            } else {
                false
            }
        }.onFailure {
            Log.e(TAG, "Filament render frame error: ${it.message}")
        }.getOrDefault(false)

        // Reveal TextureView only once a real mannequin pack has rendered at least one frame
        if (rendered && asset != null && !firstFrameRendered) {
            firstFrameRendered = true
            textureView?.post {
                if (!destroyed) {
                    textureView?.alpha = 1f
                    onFirstFrameReady()
                }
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

        // Compensate horizontal framing on narrow portrait viewports (< 1.40 reference aspect)
        val aspect = viewportWidth.toDouble() / viewportHeight.coerceAtLeast(1).toDouble()
        val aspectCompensation = if (aspect < REFERENCE_STAGE_ASPECT) {
            (REFERENCE_STAGE_ASPECT / aspect).coerceIn(1.0, 1.45)
        } else {
            1.0
        }
        val dist = clip.cameraDist.toDouble() * aspectCompensation
        val tx = clip.target.x.toDouble()
        val ty = clip.target.y.toDouble()
        val tz = clip.target.z.toDouble()

        camera.lookAt(
            tx + dirX * dist, ty + dirY * dist, tz + dirZ * dist,
            tx, ty, tz,
            0.0, 1.0, 0.0
        )
    }

    private fun updateProjectedSkeleton(clip: GltfClipEntry, currentYawDeg: Float) {
        val needsJointProjection = clip.formGuide != FormGuide.NONE || clip.motionPathTarget != MotionPathTarget.NONE
        if (needsJointProjection) {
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
            if (clip.motionPathTarget != MotionPathTarget.NONE) {
                projectedSkeleton.projectMotionPath()
            }
        }
        onOverlayUpdated()
    }

    private fun preSampleMotionPath3D(clip: GltfClipEntry) {
        projectedSkeleton.clearMotionPath()
        val animator = packAsset?.instance?.animator ?: return
        if (activeClipIndex < 0) return
        val tm = engine.transformManager

        // Capture a fixed midfoot/starting-bar Z anchor for vertical BAR_PATH_LINE reference
        val barEntity = jointEntities[CanonicalRigNames.PROP_BARBELL]
        val footEntity = jointEntities[CanonicalRigNames.FOOT_R]
        val refEntity = barEntity ?: footEntity
        if (refEntity != null) {
            animator.applyAnimation(activeClipIndex, 0f)
            val refInst = tm.getInstance(refEntity)
            if (refInst != 0) {
                tm.getWorldTransform(refInst, scratchMat16)
                projectedSkeleton.setBarPathAnchor(scratchMat16[12], scratchMat16[14])
            }
        }

        val targetNodeName = when (clip.motionPathTarget) {
            MotionPathTarget.NONE -> {
                restoreCurrentPose(clip, animator)
                return
            }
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
        val entity = jointEntities[targetNodeName] ?: run {
            restoreCurrentPose(clip, animator)
            return
        }
        val secondaryEntity = secondaryNodeName?.let { jointEntities[it] }
        val inst = tm.getInstance(entity)
        if (inst == 0) {
            restoreCurrentPose(clip, animator)
            return
        }
        val secInst = secondaryEntity?.let { tm.getInstance(it) } ?: 0

        val sampleCount = 28
        for (i in 0 until sampleCount) {
            val sampleT = i.toFloat() / sampleCount
            // Node transforms update directly via applyAnimation; skip expensive GPU updateBoneMatrices here
            animator.applyAnimation(activeClipIndex, sampleT * clip.durationSec)
            tm.getWorldTransform(inst, scratchMat16)
            projectedSkeleton.setMotionPathPoint3D(i, scratchMat16[12], scratchMat16[13], scratchMat16[14])
            if (secInst != 0) {
                tm.getWorldTransform(secInst, scratchMat16)
                projectedSkeleton.setSecondaryMotionPathPoint3D(i, scratchMat16[12], scratchMat16[13], scratchMat16[14])
            }
        }
        projectedSkeleton.finalizeMotionPath3D(sampleCount, hasSecondary = secInst != 0)
        restoreCurrentPose(clip, animator)
    }

    private fun restoreCurrentPose(clip: GltfClipEntry, animator: com.google.android.filament.gltfio.Animator) {
        animator.applyAnimation(activeClipIndex, progressState.floatValue.coerceIn(0f, 1f) * clip.durationSec)
        animator.updateBoneMatrices()
    }

    private fun mountPackAsset(assetPath: String, buffer: ByteBuffer) {
        val asset = shared.assetLoader.createAsset(buffer) ?: return
        shared.resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)

        packAsset = asset
        loadedPackPath = assetPath

        bindLocalTransforms.clear()
        jointEntities.clear()
        muscleMaterials.clear()
        bodyMaterial = null
        mannequinAccentMaterial = null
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
            } else if (mName == CanonicalRigNames.MAT_ACCENT) {
                mannequinAccentMaterial = mi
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

    /**
     * Reuses unchanged props (such as `studio_floor.glb`) across clip switches and only
     * destroys/creates props whose bindings actually changed.
     */
    private fun reconcileProps(entry: GltfClipEntry, buffers: Map<ManifestPropBinding, ByteBuffer>) {
        val desiredSet = entry.props.toSet()
        val iterator = mountedProps.entries.iterator()
        while (iterator.hasNext()) {
            val (binding, propAsset) = iterator.next()
            if (binding !in desiredSet) {
                scene.removeEntities(propAsset.entities)
                shared.assetLoader.destroyAsset(propAsset)
                iterator.remove()
            }
        }

        val tm = engine.transformManager
        for (binding in entry.props) {
            val existing = mountedProps[binding]
            val propAsset = if (existing != null) {
                existing
            } else {
                val buf = buffers[binding] ?: continue
                val created = shared.assetLoader.createAsset(buf) ?: continue
                shared.resourceLoader.loadResources(created)
                created.releaseSourceData()
                applyNeutralPropMaterials(created)
                scene.addEntities(created.entities)
                mountedProps[binding] = created
                created
            }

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
                    tm.setTransform(rootInst, buildStaticPropMatrix(binding))
                }
            }
        }
    }

    private fun buildStaticPropMatrix(binding: ManifestPropBinding): FloatArray {
        val p = binding.staticPosition
        val s = binding.staticScale
        val r = binding.staticRotationDeg
        val sx = s?.x ?: 1f; val sy = s?.y ?: 1f; val sz = s?.z ?: 1f
        val tx = p?.x ?: 0f; val ty = p?.y ?: 0f; val tz = p?.z ?: 0f
        val rx = (r?.x ?: 0f) * (PI / 180.0)
        val ry = (r?.y ?: 0f) * (PI / 180.0)
        val rz = (r?.z ?: 0f) * (PI / 180.0)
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
        return floatArrayOf(
            m00, m10, m20, 0f,
            m01, m11, m21, 0f,
            m02, m12, m22, 0f,
            tx, ty, tz, 1f
        )
    }

    private fun applyNeutralPropMaterials(propAsset: FilamentAsset) {
        val trimBase = MuscleHeatmapPalette.NEUTRAL_PROP_TRIM_BASE
        for (mi in propAsset.instance.materialInstances) {
            if (mi.name == CanonicalRigNames.MAT_ACCENT) {
                runCatching {
                    mi.setParameter("baseColorFactor", trimBase.r, trimBase.g, trimBase.b, 1f)
                }.onFailure {
                    Log.w(TAG, "Failed to neutralize prop Mat_Accent baseColorFactor: ${it.message}")
                }
                runCatching {
                    mi.setParameter("roughnessFactor", MuscleHeatmapPalette.NEUTRAL_PROP_TRIM_ROUGHNESS)
                }
                runCatching {
                    mi.setParameter("emissiveFactor", 0f, 0f, 0f)
                }
            }
        }
    }

    private fun applyMuscleHeatmap(muscles: List<String>, enabled: Boolean, isPeakPhase: Boolean) {
        if (muscleMaterials.isEmpty() && bodyMaterial == null && mannequinAccentMaterial == null) return
        val active = enabled && muscles.isNotEmpty()
        val tiers = MuscleHeatmapPalette.resolveTiers(muscles)
        val bodyBase = if (active) MuscleHeatmapPalette.INACTIVE_DIM_BASE else MuscleHeatmapPalette.NEUTRAL_BODY_BASE
        bodyMaterial?.let { mi ->
            runCatching {
                mi.setParameter("baseColorFactor", bodyBase.r, bodyBase.g, bodyBase.b, 1f)
            }.onFailure {
                Log.w(TAG, "Failed to update Mat_Body baseColorFactor: ${it.message}")
            }
        }
        // Absorb former mannequin trim (collar, belt, wrist cuffs) seamlessly into the neutral body shell
        mannequinAccentMaterial?.let { mi ->
            runCatching {
                mi.setParameter("baseColorFactor", bodyBase.r, bodyBase.g, bodyBase.b, 1f)
            }.onFailure {
                Log.w(TAG, "Failed to align mannequin Mat_Accent baseColorFactor: ${it.message}")
            }
            runCatching {
                mi.setParameter("roughnessFactor", MuscleHeatmapPalette.BODY_ROUGHNESS)
            }
            runCatching {
                mi.setParameter("emissiveFactor", 0f, 0f, 0f)
            }
        }
        val peakBoost = if (active && isPeakPhase) 1.32f else 1.0f
        for ((muscleKey, mi) in muscleMaterials) {
            val tier = tiers[muscleKey] ?: MuscleHeatTier.INACTIVE
            val style = MuscleHeatmapPalette.materialColorFor(tier, active)
            val emissiveScale = if (tier == MuscleHeatTier.PRIMARY) peakBoost else 1.0f
            runCatching {
                mi.setParameter("baseColorFactor", style.baseColor.r, style.baseColor.g, style.baseColor.b, 1f)
            }.onFailure {
                Log.w(TAG, "Failed to set baseColorFactor on $muscleKey: ${it.message}")
            }
            runCatching {
                mi.setParameter(
                    "emissiveFactor",
                    style.emissive.r * emissiveScale,
                    style.emissive.g * emissiveScale,
                    style.emissive.b * emissiveScale
                )
            }.onFailure {
                Log.w(TAG, "Failed to set emissiveFactor on $muscleKey: ${it.message}")
            }
        }
    }

    private fun clearProps() {
        for (prop in mountedProps.values) {
            scene.removeEntities(prop.entities)
            shared.assetLoader.destroyAsset(prop)
        }
        mountedProps.clear()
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
        mannequinAccentMaterial = null
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        activeClipRequestId++
        choreographer.removeFrameCallback(frameCallback)
        callbackScheduled = false
        runCatching { uiHelper?.detach() }
        uiHelper = null
        textureView = null
        unloadPackAsset()
        lighting.destroy()
        swapChain?.let { sc -> runCatching { engine.destroySwapChain(sc) } }
        swapChain = null
        runCatching {
            engine.destroyCameraComponent(cameraEntity)
            EntityManager.get().destroy(cameraEntity)
            engine.destroyView(view)
            engine.destroyScene(scene)
            engine.destroyRenderer(renderer)
            engine.flushAndWait()
        }
    }

    companion object {
        private const val TAG = "FilamentStageController"
        private const val VERTICAL_FOV_DEG = 36.0
        private const val REFERENCE_STAGE_ASPECT = 1.40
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
    isAutoRotating: Boolean,
    isOrbiting: Boolean,
    isScrubbing: Boolean,
    isCameraAnimating: Boolean,
    isLifecycleStarted: Boolean,
    discreteRenderNonce: Int,
    accentColor: Color,
    targetMuscles: List<String>,
    showMuscleHeatmap: Boolean,
    onFirstFrameReady: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shared = remember { FilamentRuntime.acquire() } ?: return
    val projectedSkeleton = remember { ProjectedSkeleton2D() }
    val overlayVersionState = remember { mutableIntStateOf(0) }

    val controller = remember(shared) {
        FilamentStageController(
            context = context.applicationContext,
            shared = shared,
            progressState = progressState,
            yawState = yawState,
            pitchState = pitchState,
            projectedSkeleton = projectedSkeleton,
            onOverlayUpdated = { overlayVersionState.intValue = overlayVersionState.intValue + 1 },
            onFirstFrameReady = onFirstFrameReady
        )
    }

    LaunchedEffect(controller, clipEntry.exerciseId) {
        controller.loadClipAsync(clipEntry)
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    val phaseKey = phases.getOrNull(activePhaseIndex)?.phaseKey ?: PhaseKey.SET
    val isPeakPhase = phaseKey == PhaseKey.BOTTOM || phaseKey == PhaseKey.SQUEEZE || phaseKey == PhaseKey.LOCKOUT
    val isContinuous = isPlaying || isAutoRotating || isOrbiting || isScrubbing || isCameraAnimating

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    controller.attachTo(tv)
                }
            },
            update = {
                // Only control-level flags & state refs are passed here — NEVER read .floatValue!
                controller.bindPoseStates(progressState, yawState, pitchState)
                controller.updateControlState(
                    targetMuscles = targetMuscles,
                    showMuscleHeatmap = showMuscleHeatmap,
                    isPeakPhase = isPeakPhase,
                    isContinuous = isContinuous,
                    isLifecycleActive = isLifecycleStarted,
                    renderNonce = discreteRenderNonce
                )
            },
            modifier = Modifier.fillMaxSize()
        )

        // Draw-phase-only 2D overlay: reads overlayVersionState & progressState strictly inside Canvas DrawScope
        StageOverlay2D(
            projectedSkeleton = projectedSkeleton,
            overlayVersionState = overlayVersionState,
            progressState = progressState,
            clipEntry = clipEntry,
            phases = phases,
            activePhaseIndex = activePhaseIndex,
            isScrubbing = isScrubbing,
            isPlaying = isPlaying,
            accentColor = accentColor,
            modifier = Modifier.fillMaxSize()
        )
    }
}
