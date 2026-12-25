package com.wodgen.ultimate.engine.animation

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Property-gated JUnit runner for offline 3D animation inspection exports.
 * Skipped in <1ms during normal `./gradlew testDebugUnitTest` runs; invoked via
 * `./scripts/inspect-animations.sh`.
 */
class AnimationInspectionExporterTest {

    @Test
    fun exportAnimationInspectionArtifacts() {
        assumeTrue(
            "Skipped unless -Danim.inspect.enabled=true (use ./scripts/inspect-animations.sh)",
            System.getProperty("anim.inspect.enabled") == "true"
        )

        val defaultOut = listOf(File("../captures/anim-inspect"), File("captures/anim-inspect"))
            .firstOrNull { it.parentFile?.parentFile?.resolve("settings.gradle.kts")?.exists() == true }
            ?: File("../captures/anim-inspect")

        val outDir = System.getProperty("anim.inspect.outDir")
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?: defaultOut

        val ids = System.getProperty("anim.inspect.ids")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()

        val packs = System.getProperty("anim.inspect.pack")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()

        val selectAll = System.getProperty("anim.inspect.all") == "true" ||
            (ids.isEmpty() && packs.isEmpty())

        val modes = System.getProperty("anim.inspect.modes")
            ?.split(",")
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: setOf("report", "sheets")

        val fps = System.getProperty("anim.inspect.fps")?.toIntOrNull() ?: 24
        val debugHud = System.getProperty("anim.inspect.debugHud") == "true"
        val includeBackAngle = System.getProperty("anim.inspect.backAngle") == "true"

        AnimationInspectionExporter.run(
            AnimationInspectionExporter.Config(
                outDir = outDir,
                ids = ids,
                packs = packs,
                selectAll = selectAll,
                modes = modes,
                fps = fps,
                debugHud = debugHud,
                includeBackAngle = includeBackAngle
            )
        )
    }
}
