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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.engine.animation.ExerciseAnimationCatalog
import com.wodgen.ultimate.ui.animation3d.FilamentRuntime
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
 * Cycles all 150 clips with live Canvas vs Filament side-by-side comparison and a 20-cycle leak stress check.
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
    val packs = remember { ExerciseAnimationCatalog.packs }
    var selectedPackIdx by remember { mutableIntStateOf(0) }
    val specs = packs[selectedPackIdx].specs
    var specIdx by remember(selectedPackIdx) { mutableIntStateOf(0) }
    var sideBySide by remember { mutableStateOf(true) }
    var autoCycle by remember { mutableStateOf(false) }
    var stressRunning by remember { mutableStateOf(false) }
    var stressMountVisible by remember { mutableStateOf(true) }
    var stressReport by remember { mutableStateOf("Idle") }
    val scope = rememberCoroutineScope()

    val spec = specs[specIdx.coerceIn(0, specs.lastIndex)]

    LaunchedEffect(autoCycle, selectedPackIdx) {
        while (autoCycle) {
            delay(2500L)
            specIdx = (specIdx + 1) % specs.size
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
            itemsIndexed(packs) { idx, pack ->
                FilterChip(
                    selected = idx == selectedPackIdx,
                    onClick = { selectedPackIdx = idx },
                    label = { Text("${pack.key} (${pack.specs.size})", fontSize = 11.sp) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = { specIdx = (specIdx - 1 + specs.size) % specs.size }) {
                Text("Prev")
            }
            Text(
                text = "${spec.exerciseId} (${specIdx + 1}/${specs.size})",
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                color = WodColors.Ink,
                fontSize = 13.sp
            )
            Button(onClick = { specIdx = (specIdx + 1) % specs.size }) {
                Text("Next")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = { sideBySide = !sideBySide }, modifier = Modifier.weight(1f)) {
                Text(if (sideBySide) "Mode: Side-by-Side" else "Mode: Filament Only", fontSize = 11.sp)
            }
            Button(onClick = { autoCycle = !autoCycle }, modifier = Modifier.weight(1f)) {
                Text(if (autoCycle) "Stop Auto" else "Auto-Cycle", fontSize = 11.sp)
            }
        }

        if (stressMountVisible) {
            if (sideBySide) {
                Text("FILAMENT (glTF 2.0)", fontFamily = MonoFont, fontSize = 11.sp, color = WodColors.Volt)
                CompositionLocalProvider(LocalStageRendererMode provides StageRendererMode.FORCE_FILAMENT) {
                    ExerciseAnimationStage(spec = spec, exerciseName = spec.exerciseId, lang = "en")
                }
                Spacer(Modifier.height(6.dp))
                Text("CANVAS (Legacy 2.5D)", fontFamily = MonoFont, fontSize = 11.sp, color = WodColors.InkMuted)
                CompositionLocalProvider(LocalStageRendererMode provides StageRendererMode.FORCE_CANVAS) {
                    ExerciseAnimationStage(spec = spec, exerciseName = spec.exerciseId, lang = "en")
                }
            } else {
                CompositionLocalProvider(LocalStageRendererMode provides StageRendererMode.FORCE_FILAMENT) {
                    ExerciseAnimationStage(spec = spec, exerciseName = spec.exerciseId, lang = "en")
                }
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
