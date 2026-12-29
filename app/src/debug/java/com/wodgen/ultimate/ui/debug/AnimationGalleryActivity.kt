package com.wodgen.ultimate.ui.debug

import android.os.Bundle
import android.os.Debug
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.ExerciseRepository
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.ui.animation3d.FilamentRuntime
import com.wodgen.ultimate.ui.animation3d.GltfManifestRepository
import com.wodgen.ultimate.ui.animation3d.LocalStageRendererMode
import com.wodgen.ultimate.ui.animation3d.StageRendererMode
import com.wodgen.ultimate.ui.components.ExerciseAnimationStage
import com.wodgen.ultimate.ui.theme.MonoFont
import com.wodgen.ultimate.ui.theme.WodColors
import com.wodgen.ultimate.ui.theme.WodGenTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Debug-only on-device QA gallery (excluded from release APK).
 * Launch via: `adb shell am start -n com.wodgen.ultimate/.ui.debug.AnimationGalleryActivity`
 */
class AnimationGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WodGenTheme(mode = TrainingMode.WOD) {
                AnimationGalleryScreen()
            }
        }
    }
}

@Composable
private fun AnimationGalleryScreen() {
    val context = LocalContext.current
    val exerciseMap = remember { ExerciseRepository.getExerciseMap(context) }
    val packs = remember {
        val manifest = GltfManifestRepository.getManifest(context)
        manifest?.clips?.values
            ?.groupBy { it.packAssetPath.substringAfterLast('/').removeSuffix(".glb") }
            ?.entries
            ?.sortedBy { it.key }
            ?.map { (k, v) -> k to v.sortedBy { it.exerciseId } }
            .orEmpty()
    }
    if (packs.isEmpty()) {
        Box(Modifier.fillMaxSize().background(WodColors.Canvas), contentAlignment = Alignment.Center) {
            Text("No glTF clips found in manifest.json", color = WodColors.Ink)
        }
        return
    }

    var selectedPackIdx by remember { mutableIntStateOf(0) }
    val clips = packs[selectedPackIdx].second
    var clipIdx by remember(selectedPackIdx) { mutableIntStateOf(0) }
    var autoCycle by remember { mutableStateOf(false) }
    var stressRunning by remember { mutableStateOf(false) }
    var stressMountVisible by remember { mutableStateOf(true) }
    var stressReport by remember { mutableStateOf("Idle") }
    val scope = rememberCoroutineScope()

    val clip = clips[clipIdx.coerceIn(0, clips.lastIndex)]

    LaunchedEffect(autoCycle, selectedPackIdx) {
        while (autoCycle) {
            delay(2500L)
            clipIdx = (clipIdx + 1) % clips.size
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WodColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "3D ANIMATION GALLERY (DEBUG) · Filament=${FilamentRuntime.isAvailable}",
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = WodColors.Volt
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(packs) { idx, (key, list) ->
                FilterChip(
                    selected = idx == selectedPackIdx,
                    onClick = { selectedPackIdx = idx },
                    label = { Text("$key (${list.size})", fontSize = 11.sp) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = { clipIdx = (clipIdx - 1 + clips.size) % clips.size }) { Text("Prev") }
            Text(
                text = "${clip.exerciseId} (${clipIdx + 1}/${clips.size})",
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                color = WodColors.Ink,
                fontSize = 13.sp
            )
            Button(onClick = { clipIdx = (clipIdx + 1) % clips.size }) { Text("Next") }
        }

        Button(onClick = { autoCycle = !autoCycle }, modifier = Modifier.fillMaxWidth()) {
            Text(if (autoCycle) "Stop Auto-Cycle" else "Auto-Cycle Pack", fontSize = 11.sp)
        }

        if (stressMountVisible) {
            CompositionLocalProvider(LocalStageRendererMode provides StageRendererMode.FORCE_FILAMENT) {
                ExerciseAnimationStage(
                    clip = clip,
                    exerciseName = clip.exerciseId,
                    lang = "en",
                    targetMuscles = exerciseMap[clip.exerciseId]?.muscles.orEmpty()
                )
            }
        } else {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Text("Unmounted for leak stress cycle...", fontFamily = MonoFont, color = WodColors.InkMuted)
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = WodColors.Panel,
            border = BorderStroke(1.dp, WodColors.Line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("20-CYCLE LEAK STRESS", fontFamily = MonoFont, fontSize = 11.sp, color = WodColors.Volt)
                Text(stressReport, fontFamily = MonoFont, fontSize = 11.sp, color = WodColors.Ink)
                Button(
                    enabled = !stressRunning,
                    onClick = {
                        stressRunning = true
                        scope.launch {
                            val beforeMb = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
                            for (cycle in 1..20) {
                                stressMountVisible = false
                                delay(120L)
                                stressMountVisible = true
                                delay(220L)
                                stressReport = "Cycle $cycle/20..."
                            }
                            System.gc()
                            delay(300L)
                            val afterMb = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
                            val delta = afterMb - beforeMb
                            stressReport = "Done: before=${"%.1f".format(beforeMb)}MB, after=${"%.1f".format(afterMb)}MB, delta=${"%+.1f".format(delta)}MB"
                            stressRunning = false
                        }
                    }
                ) {
                    Text("Run 20x Mount/Unmount Stress")
                }
            }
        }
    }
}
