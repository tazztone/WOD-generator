package com.wodgen.ultimate.engine.animation

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import java.io.BufferedOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Headless pure-JVM visual inspection exporter for all 128 3D exercise animations.
 * Generates gitignored artifacts under `captures/anim-inspect/`:
 *  - `report.md` & `report.json` (ranked biomechanical/visual quality triage)
 *  - `packs/<pack>_overview.png` (single-image overview of every exercise in a pack)
 *  - `sheets/<pack>/<id>.png` (cue-annotated 3-angle × multi-phase contact sheets)
 *  - `baseline/<id>.png` & `diffs/<id>_diff.png` (before/after verification sheets)
 *  - `clips/<id>.mp4` (opt-in synced 3-angle H.264 loop streamed directly to ffmpeg)
 */
object AnimationInspectionExporter {

    data class Config(
        val outDir: File,
        val ids: Set<String> = emptySet(),
        val packs: Set<String> = emptySet(),
        val selectAll: Boolean = false,
        val modes: Set<String> = setOf("report", "sheets"),
        val fps: Int = 24,
        val debugHud: Boolean = false,
        val includeBackAngle: Boolean = false
    )

    data class ExerciseMeta(
        val id: String,
        val name: String,
        val summary: String,
        val cues: List<String>
    )

    @Serializable
    private data class JsonFinding(
        val category: String,
        val severity: String,
        val t: Float,
        val detail: String
    )

    @Serializable
    private data class JsonQualityEntry(
        val exerciseId: String,
        val name: String,
        val pack: String,
        val score: Int,
        val hardFindings: Int,
        val loopGapM: Float,
        val loopVelSeamM: Float,
        val contactDriftM: Float,
        val airborneContactFrames: Int,
        val maxAccelJerkM: Float,
        val selfCollisionPenM: Float,
        val propClearancePenM: Float,
        val maxIkOverreachM: Float,
        val bendFlips: Int,
        val maxSpineKinkDeg: Float,
        val maxNeckKinkDeg: Float,
        val maxKneeHyperextDeg: Float,
        val maxKneeFlexDeg: Float,
        val maxElbowFlexDeg: Float,
        val maxElbowReverseDeg: Float,
        val worstAnkleAngleDeg: Float,
        val maxHipHyperextDeg: Float,
        val maxShoulderViolationDeg: Float,
        val maxBoneStretch3DRatio: Float,
        val heightFillRatio: Float,
        val minEdgeMarginRatio: Float,
        val findings: List<JsonFinding>
    )

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val FONT_TITLE = Font(Font.SANS_SERIF, Font.BOLD, 20)
    private val FONT_SUB = Font(Font.SANS_SERIF, Font.PLAIN, 13)
    private val FONT_MONO_BOLD = Font(Font.MONOSPACED, Font.BOLD, 12)
    private val FONT_MONO = Font(Font.MONOSPACED, Font.PLAIN, 11)
    private val FONT_CUE = Font(Font.SANS_SERIF, Font.PLAIN, 11)

    fun run(config: Config) {
        config.outDir.mkdirs()
        val metaMap = loadExerciseMetadata()
        val selectedPacks = resolveSelectedPacks(config)
        val selectedSpecs = selectedPacks.flatMap { pack -> pack.specs.map { pack to it } }
        require(selectedSpecs.isNotEmpty()) {
            "No animations matched selection (ids=${config.ids}, packs=${config.packs}, all=${config.selectAll}). " +
                "Available packs: ${ExerciseAnimationCatalog.packs.joinToString { it.key }}"
        }

        val summaries = selectedSpecs.map { (pack, spec) ->
            AnimationQualityScorer.evaluate(spec, packName = pack.key, sampleCount = 120)
        }
        val summaryById = summaries.associateBy { it.exerciseId }

        if ("report" in config.modes) {
            writeQualityReports(config.outDir, summaries, metaMap)
        }

        if ("overview" in config.modes) {
            val packsDir = File(config.outDir, "packs").apply { mkdirs() }
            for (pack in selectedPacks) {
                exportPackOverview(pack, packsDir, summaryById, metaMap)
            }
        }

        val wantSheets = "sheets" in config.modes || "snapshot" in config.modes || "diff" in config.modes
        if (wantSheets) {
            val sheetsRoot = File(config.outDir, "sheets")
            val baselineDir = File(config.outDir, "baseline")
            val diffsDir = File(config.outDir, "diffs")
            for ((pack, spec) in selectedSpecs) {
                val packDir = File(sheetsRoot, pack.key).apply { mkdirs() }
                val outFile = File(packDir, "${spec.exerciseId}.png")
                val img = renderContactSheet(
                    spec = spec,
                    packKey = pack.key,
                    meta = metaMap[spec.exerciseId],
                    summary = summaryById[spec.exerciseId]!!,
                    debugHud = config.debugHud,
                    includeBackAngle = config.includeBackAngle
                )
                ImageIO.write(img, "png", outFile)

                if ("snapshot" in config.modes) {
                    baselineDir.mkdirs()
                    ImageIO.write(img, "png", File(baselineDir, "${spec.exerciseId}.png"))
                }
                if ("diff" in config.modes) {
                    val baseFile = File(baselineDir, "${spec.exerciseId}.png")
                    if (baseFile.exists()) {
                        diffsDir.mkdirs()
                        val before = ImageIO.read(baseFile)
                        val diffImg = renderBeforeAfterDiff(spec.exerciseId, before, img)
                        ImageIO.write(diffImg, "png", File(diffsDir, "${spec.exerciseId}_diff.png"))
                    }
                }
            }
        }

        if ("mp4" in config.modes || "turntable" in config.modes) {
            val clipsDir = File(config.outDir, "clips").apply { mkdirs() }
            if (!isFfmpegAvailable()) {
                println("WARN: ffmpeg not found on PATH; skipping MP4 generation.")
            } else {
                val safeFps = config.fps.coerceIn(12, 60)
                for ((_, spec) in selectedSpecs) {
                    if ("mp4" in config.modes) {
                        exportSyncedThreeAngleMp4(
                            spec = spec,
                            meta = metaMap[spec.exerciseId],
                            outFile = File(clipsDir, "${spec.exerciseId}.mp4"),
                            fps = safeFps
                        )
                    }
                    if ("turntable" in config.modes) {
                        exportTurntable360Mp4(
                            spec = spec,
                            meta = metaMap[spec.exerciseId],
                            outFile = File(clipsDir, "${spec.exerciseId}_turntable.mp4"),
                            fps = safeFps
                        )
                    }
                }
            }
        }

        println("Animation inspection export complete -> ${config.outDir.absolutePath} (${selectedSpecs.size} specs, modes=${config.modes})")
    }

    private fun resolveSelectedPacks(config: Config): List<AnimationPack> {
        if (config.ids.isNotEmpty()) {
            val wanted = config.ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            return ExerciseAnimationCatalog.packs.mapNotNull { pack ->
                val matching = pack.specs.filter { it.exerciseId in wanted }
                if (matching.isEmpty()) null else pack.copy(specs = matching)
            }
        }
        if (config.packs.isNotEmpty()) {
            val wanted = config.packs.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
            return ExerciseAnimationCatalog.packs.filter { pack ->
                pack.key.lowercase() in wanted || pack.title.lowercase() in wanted
            }
        }
        return if (config.selectAll) ExerciseAnimationCatalog.packs else emptyList()
    }

    private fun locateAssetFile(name: String): File? {
        return listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        ).firstOrNull { it.exists() }
    }

    private fun loadExerciseMetadata(): Map<String, ExerciseMeta> {
        val namesById = mutableMapOf<String, String>()
        locateAssetFile("exercises.json")?.let { file ->
            val root = json.parseToJsonElement(file.readText()).jsonArray
            for (el in root) {
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: continue
                val name = obj["name"]?.jsonPrimitive?.content ?: id
                namesById[id] = name
            }
        }

        val guidesById = mutableMapOf<String, Pair<String, List<String>>>()
        locateAssetFile("exercise_guide_en.json")?.let { file ->
            val root = json.parseToJsonElement(file.readText()).jsonObject
            for ((id, el) in root) {
                val obj = el.jsonObject
                val summary = obj["summary"]?.jsonPrimitive?.content.orEmpty()
                val cues = obj["cues"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
                guidesById[id] = summary to cues
            }
        }

        return ExerciseAnimationCatalog.allSpecs().associate { spec ->
            val id = spec.exerciseId
            val guide = guidesById[id]
            id to ExerciseMeta(
                id = id,
                name = namesById[id] ?: id,
                summary = guide?.first.orEmpty(),
                cues = guide?.second.orEmpty()
            )
        }
    }

    private fun writeQualityReports(
        outDir: File,
        summaries: List<AnimationQualityScorer.QualitySummary>,
        metaMap: Map<String, ExerciseMeta>
    ) {
        val sorted = summaries.sortedWith(compareBy<AnimationQualityScorer.QualitySummary> { it.score }.thenBy { it.exerciseId })
        val avgScore = if (sorted.isNotEmpty()) sorted.map { it.score }.average() else 100.0
        val criticalCount = sorted.count { s -> s.findings.any { it.severity == AnimationQualityScorer.Severity.CRITICAL } }
        val warnCount = sorted.count { s -> s.findings.any { it.severity == AnimationQualityScorer.Severity.WARN } }
        val cleanCount = sorted.count { it.findings.isEmpty() }

        val md = buildString {
            appendLine("# 3D Animation Quality Triage Report")
            appendLine()
            appendLine("- **Specs evaluated**: ${sorted.size}")
            appendLine("- **Average score**: ${"%.1f".format(avgScore)} / 100")
            appendLine("- **Clean (0 findings)**: $cleanCount | **With WARN**: $warnCount | **With CRITICAL**: $criticalCount")
            appendLine()
            appendLine("## Pack Averages")
            appendLine()
            appendLine("| Pack | Count | Avg Score | Lowest |")
            appendLine("|---|---:|---:|---|")
            sorted.groupBy { it.packName }.entries
                .sortedBy { (_, list) -> list.map { it.score }.average() }
                .forEach { (pack, list) ->
                    val worst = list.minBy { it.score }
                    appendLine("| `$pack` | ${list.size} | ${"%.1f".format(list.map { it.score }.average())} | `${worst.exerciseId}` (${worst.score}) |")
                }
            appendLine()
            appendLine("## Ranked Exercises (Worst First)")
            appendLine()
            appendLine("| Score | Exercise | Pack | Loop (m) | Contact (m) | Jerk | Stretch | IK (m) | Fill | Top Findings |")
            appendLine("|---:|---|---|---:|---:|---:|---:|---:|---:|---|")
            for (s in sorted) {
                val m = s.metrics
                val topFindings = if (s.findings.isEmpty()) {
                    "clean"
                } else {
                    s.findings.take(3).joinToString("; ") { "[${it.severity}] ${it.detail} @t=${"%.2f".format(it.t)}" }
                }
                appendLine(
                    "| ${s.score} | `${s.exerciseId}` | `${s.packName}` | " +
                        "${"%.3f".format(m.maxLoopJointGapMeters)} | ${"%.3f".format(m.maxContactDriftMeters)} | " +
                        "${"%.3f".format(m.maxAccelJerkMeters)} | ${(m.maxBoneStretch3DRatio * 100).roundToInt()}% | " +
                        "${"%.3f".format(m.maxIkOverreachMeters)} | " +
                        "${(m.heightFillRatio * 100).roundToInt()}% | $topFindings |"
                )
            }
        }
        File(outDir, "report.md").writeText(md)

        val jsonEntries = sorted.map { s ->
            val m = s.metrics
            JsonQualityEntry(
                exerciseId = s.exerciseId,
                name = metaMap[s.exerciseId]?.name ?: s.exerciseId,
                pack = s.packName,
                score = s.score,
                hardFindings = m.hardFindingCount,
                loopGapM = m.maxLoopJointGapMeters,
                loopVelSeamM = m.loopVelocitySeamMeters,
                contactDriftM = m.maxContactDriftMeters,
                airborneContactFrames = m.airborneContactFrames,
                maxAccelJerkM = m.maxAccelJerkMeters,
                selfCollisionPenM = m.maxSelfCollisionPenMeters,
                propClearancePenM = m.maxPropWallBenchPenMeters,
                maxIkOverreachM = m.maxIkOverreachMeters,
                bendFlips = m.bendFlipCount,
                maxSpineKinkDeg = m.maxSpineKinkDeg,
                maxNeckKinkDeg = m.maxNeckKinkDeg,
                maxKneeHyperextDeg = m.maxKneeHyperextDeg,
                maxKneeFlexDeg = m.maxKneeFlexDeg,
                maxElbowFlexDeg = m.maxElbowFlexDeg,
                maxElbowReverseDeg = m.maxElbowReverseDeg,
                worstAnkleAngleDeg = m.worstAnkleAngleDeg,
                maxHipHyperextDeg = m.maxHipHyperextDeg,
                maxShoulderViolationDeg = m.maxShoulderViolationDeg,
                maxBoneStretch3DRatio = m.maxBoneStretch3DRatio,
                heightFillRatio = m.heightFillRatio,
                minEdgeMarginRatio = m.minEdgeMarginRatio,
                findings = s.findings.map { JsonFinding(it.category, it.severity.name, it.t, it.detail) }
            )
        }
        File(outDir, "report.json").writeText(json.encodeToString(jsonEntries))
    }

    private fun exportPackOverview(
        pack: AnimationPack,
        packsDir: File,
        summaryById: Map<String, AnimationQualityScorer.QualitySummary>,
        metaMap: Map<String, ExerciseMeta>
    ) {
        val cols = minOf(4, pack.specs.size.coerceAtLeast(1))
        val rows = ceil(pack.specs.size / cols.toDouble()).toInt().coerceAtLeast(1)
        val cellW = 360
        val cellH = 260
        val headerH = 56
        val pad = 12
        val totalW = pad + cols * (cellW + pad)
        val totalH = headerH + pad + rows * (cellH + pad)

        val img = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        configureTextHints(g)

        g.color = Color(StagePalette.CANVAS, true)
        g.fillRect(0, 0, totalW, totalH)

        val avg = pack.specs.mapNotNull { summaryById[it.exerciseId]?.score }.average()
        g.color = Color(StagePalette.INK, true)
        g.font = FONT_TITLE
        g.drawString("${pack.title} Pack (${pack.key}) · ${pack.specs.size} exercises · Avg Score ${"%.1f".format(avg)}/100", 16, 34)

        val poseBuf = MutableEvaluatedPose()
        val pool = RenderPool3D()

        for ((idx, spec) in pack.specs.withIndex()) {
            val r = idx / cols
            val c = idx % cols
            val x = pad + c * (cellW + pad)
            val y = headerH + pad + r * (cellH + pad)
            val stageY = y + 28
            val stageH = cellH - 50

            g.color = Color(StagePalette.PANEL, true)
            g.fillRect(x, y, cellW, cellH)
            AwtStageCanvas.paintStageBackdrop(g, x, stageY, cellW, stageH)

            val subG = g.create(x, stageY, cellW, stageH) as Graphics2D
            val motionPath = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
            StageSceneRenderer3D.renderFrame(
                canvas = AwtStageCanvas(subG, cellW.toFloat(), stageH.toFloat(), density = 2.0f),
                spec = spec,
                t = spec.teachingFrameT,
                yawDeg = spec.lateral.defaultYawDeg,
                pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                poseBuffer = poseBuf,
                pool = pool,
                motionPath = motionPath
            )
            subG.dispose()

            // Cell border
            g.color = Color(StagePalette.LINE_STRONG, true)
            g.stroke = BasicStroke(1f)
            g.drawRect(x, y, cellW - 1, cellH - 1)

            // Top header: id + name + score badge
            val summary = summaryById[spec.exerciseId]
            val score = summary?.score ?: 100
            val name = metaMap[spec.exerciseId]?.name ?: spec.exerciseId
            g.font = FONT_MONO_BOLD
            g.color = Color(StagePalette.INK, true)
            g.drawString(truncate("${spec.exerciseId} · $name", 34), x + 8, y + 18)

            drawScorePill(g, x + cellW - 56, y + 5, score)

            // Bottom strip: teaching t + phase + prop
            val phase = spec.phases[KinematicsEvaluator.resolvePhaseIndex(spec.phases, spec.teachingFrameT)].phaseKey.name
            g.font = FONT_MONO
            g.color = Color(StagePalette.INK_MUTED, true)
            val propTag = spec.prop::class.simpleName ?: "None"
            g.drawString("t=${"%.2f".format(spec.teachingFrameT)} · $phase · $propTag · yaw=${spec.lateral.defaultYawDeg.roundToInt()}°", x + 8, y + cellH - 6)
        }

        g.dispose()
        ImageIO.write(img, "png", File(packsDir, "${pack.key}_overview.png"))
    }

    private fun renderContactSheet(
        spec: ExerciseAnimationSpec,
        packKey: String,
        meta: ExerciseMeta?,
        summary: AnimationQualityScorer.QualitySummary,
        debugHud: Boolean,
        includeBackAngle: Boolean = false
    ): BufferedImage {
        val sampleTs = selectContactSheetTimestamps(spec)
        val angles = buildList {
            add("SIDE" to StageCamera3D.PRESET_SIDE_YAW)
            add("3/4" to spec.lateral.defaultYawDeg)
            add("FRONT" to StageCamera3D.PRESET_FRONT_YAW)
            if (includeBackAngle) add("BACK" to -135f)
        }

        val headerH = 114
        val colHeaderH = 38
        val colFooterH = 68
        val gutterW = 68
        val tileW = 340
        val tileH = 236
        val gap = 6
        val pad = 12

        val totalW = pad + gutterW + sampleTs.size * tileW + (sampleTs.size - 1) * gap + pad
        val totalH = headerH + colHeaderH + angles.size * tileH + (angles.size - 1) * gap + colFooterH + pad

        val img = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        configureTextHints(g)

        g.color = Color(StagePalette.CANVAS, true)
        g.fillRect(0, 0, totalW, totalH)

        // Header block
        g.color = Color(StagePalette.PANEL, true)
        g.fillRect(0, 0, totalW, headerH - 4)
        g.color = Color(StagePalette.LINE_STRONG, true)
        g.drawLine(0, headerH - 4, totalW, headerH - 4)

        val title = "${meta?.name ?: spec.exerciseId}  (${spec.exerciseId})"
        g.font = FONT_TITLE
        g.color = Color(StagePalette.INK, true)
        g.drawString(title, pad, 30)

        drawScorePill(g, totalW - 84, 12, summary.score)

        g.font = FONT_MONO
        g.color = Color(StagePalette.VOLT, true)
        val propName = spec.prop::class.simpleName ?: "None"
        val metaLine = "pack=$packKey  |  anchor=${spec.anchorMode.name}  |  prop=$propName  |  cycle=${spec.cycleDurationMs}ms  |  guide=${spec.formGuide.name}"
        g.drawString(metaLine, pad, 52)

        g.font = FONT_SUB
        g.color = Color(StagePalette.INK_MUTED, true)
        g.drawString(truncate(meta?.summary.orEmpty(), 155), pad, 74)

        val m = summary.metrics
        val auditLine = if (summary.findings.isEmpty()) {
            "AUDIT CLEAN  ·  loop=${"%.3f".format(m.maxLoopJointGapMeters)}m  ·  contactDrift=${"%.3f".format(m.maxContactDriftMeters)}m  ·  jerk=${"%.3f".format(m.maxAccelJerkMeters)}  ·  fill=${(m.heightFillRatio * 100).roundToInt()}%"
        } else {
            "FINDINGS (${summary.findings.size}): " + summary.findings.take(3).joinToString("  |  ") {
                "[${it.severity}] ${it.detail} @t=${"%.2f".format(it.t)}"
            }
        }
        g.font = FONT_MONO
        g.color = if (summary.findings.any { it.severity != AnimationQualityScorer.Severity.INFO }) {
            Color(0xFFFBBF24.toInt(), true)
        } else {
            Color(StagePalette.INK_DIM, true)
        }
        g.drawString(truncate(auditLine, 195), pad, 98)

        val poseBuf = MutableEvaluatedPose()
        val pool = RenderPool3D()
        val motionPath = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)

        // Row labels in left gutter
        for ((rowIdx, angleEntry) in angles.withIndex()) {
            val (label, yaw) = angleEntry
            val ry = headerH + colHeaderH + rowIdx * (tileH + gap)
            g.color = Color(StagePalette.PANEL, true)
            g.fillRect(pad, ry, gutterW - 6, tileH)
            g.color = Color(StagePalette.LINE_STRONG, true)
            g.drawRect(pad, ry, gutterW - 7, tileH - 1)

            g.font = FONT_MONO_BOLD
            g.color = Color(StagePalette.VOLT, true)
            g.drawString(label, pad + 10, ry + tileH / 2 - 4)
            g.font = FONT_MONO
            g.color = Color(StagePalette.INK_MUTED, true)
            g.drawString("${yaw.roundToInt()}°", pad + 14, ry + tileH / 2 + 14)
        }

        // Columns (header + 3 angle tiles + cue footer)
        for ((colIdx, t) in sampleTs.withIndex()) {
            val cx = pad + gutterW + colIdx * (tileW + gap)
            val phaseIdx = KinematicsEvaluator.resolvePhaseIndex(spec.phases, t)
            val phase = spec.phases[phaseIdx]
            KinematicsEvaluator.evaluateInto(spec, t, poseBuf)
            val contactsLabel = if (poseBuf.activeContacts.isEmpty()) "AIR/FREE" else poseBuf.activeContacts.joinToString(",") { it.name }

            // Column header
            val chY = headerH
            g.color = Color(StagePalette.PANEL, true)
            g.fillRect(cx, chY, tileW, colHeaderH - 4)
            g.font = FONT_MONO_BOLD
            g.color = Color(StagePalette.VOLT, true)
            g.drawString("${phase.phaseKey.name}  ·  t=${"%.2f".format(t)}", cx + 8, chY + 15)
            g.font = FONT_MONO
            g.color = Color(StagePalette.INK_DIM, true)
            g.drawString(truncate(contactsLabel, 44), cx + 8, chY + 30)

            // 3 camera rows
            for ((rowIdx, angleEntry) in angles.withIndex()) {
                val (_, yaw) = angleEntry
                val ry = headerH + colHeaderH + rowIdx * (tileH + gap)
                AwtStageCanvas.paintStageBackdrop(g, cx, ry, tileW, tileH)

                val subG = g.create(cx, ry, tileW, tileH) as Graphics2D
                StageSceneRenderer3D.renderFrame(
                    canvas = AwtStageCanvas(subG, tileW.toFloat(), tileH.toFloat(), density = 2.0f),
                    spec = spec,
                    t = t,
                    yawDeg = yaw,
                    pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                    poseBuffer = poseBuf,
                    pool = pool,
                    motionPath = motionPath
                )
                subG.dispose()

                AwtStageCanvas.paintScrubBar(g, cx, ry, tileW, tileH, t, spec.phases)

                if (debugHud) {
                    g.font = FONT_MONO
                    g.color = Color(StagePalette.INK_MUTED, true)
                    val hud = "hipY=${"%.2f".format(poseBuf.hip.y)} kneeY=${"%.2f".format(poseBuf.knee.y)} headY=${"%.2f".format(poseBuf.head.y)}"
                    g.drawString(hud, cx + 8, ry + 16)
                }

                g.color = Color(StagePalette.LINE_STRONG, true)
                g.stroke = BasicStroke(1f)
                g.drawRect(cx, ry, tileW - 1, tileH - 1)
            }

            // Column cue footer
            val cfY = headerH + colHeaderH + angles.size * tileH + (angles.size - 1) * gap + 4
            g.color = Color(StagePalette.PANEL, true)
            g.fillRect(cx, cfY, tileW, colFooterH - 4)
            g.color = Color(StagePalette.LINE_STRONG, true)
            g.drawRect(cx, cfY, tileW - 1, colFooterH - 5)

            val cueIdx = phase.cueIndex
            val cueText = if (cueIdx != null && meta != null && cueIdx in meta.cues.indices) {
                "C${cueIdx + 1}: ${meta.cues[cueIdx]}"
            } else {
                "No mapped cue"
            }
            drawWrappedText(g, cueText, cx + 8, cfY + 16, tileW - 16, 15, maxLines = 3)
        }

        g.dispose()
        return img
    }

    /**
     * Selects 6–7 high-signal timestamps: every distinct phase's [PhaseWindow.inspectT],
     * topped up with largest-gap midpoints so transitions are never blind spots.
     */
    private fun selectContactSheetTimestamps(spec: ExerciseAnimationSpec): List<Float> {
        val chosen = mutableListOf<Float>()
        for (phase in spec.phases) {
            if (chosen.none { abs(it - phase.inspectT) < 0.025f }) {
                chosen += phase.inspectT
            }
        }
        chosen.sort()
        while (chosen.size < 6) {
            var bestMid = 0.5f
            var bestGap = -1f
            for (i in chosen.indices) {
                val a = chosen[i]
                val b = if (i + 1 < chosen.size) chosen[i + 1] else 1f + chosen[0]
                val gap = b - a
                if (gap > bestGap) {
                    bestGap = gap
                    bestMid = (a + gap * 0.5f) % 1f
                }
            }
            chosen += bestMid
            chosen.sort()
        }
        return if (chosen.size > 7) chosen.take(7) else chosen
    }

    private fun renderBeforeAfterDiff(exerciseId: String, before: BufferedImage, after: BufferedImage): BufferedImage {
        val bannerH = 34
        val w = maxOf(before.width, after.width)
        val h = bannerH + before.height + bannerH + after.height + 12
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        configureTextHints(g)

        g.color = Color(StagePalette.CANVAS, true)
        g.fillRect(0, 0, w, h)

        g.color = Color(0xFF3A1D1D.toInt(), true)
        g.fillRect(0, 0, w, bannerH)
        g.font = FONT_TITLE
        g.color = Color(0xFFFF5B5B.toInt(), true)
        g.drawString("BEFORE  ·  $exerciseId", 14, 24)
        g.drawImage(before, 0, bannerH, null)

        val afterTop = bannerH + before.height + 12
        g.color = Color(0xFF1F2E14.toInt(), true)
        g.fillRect(0, afterTop, w, bannerH)
        g.color = Color(StagePalette.VOLT, true)
        g.drawString("AFTER   ·  $exerciseId", 14, afterTop + 24)
        g.drawImage(after, 0, afterTop + bannerH, null)

        g.dispose()
        return out
    }

    private fun exportSyncedThreeAngleMp4(
        spec: ExerciseAnimationSpec,
        meta: ExerciseMeta?,
        outFile: File,
        fps: Int
    ) {
        val panelW = 400
        val panelH = 360
        val hudH = 60
        val totalW = panelW * 3
        val totalH = hudH + panelH
        val loopCount = 2
        val cycleSec = (spec.cycleDurationMs / 1000.0).coerceIn(1.0, 6.0)
        val totalFrames = (cycleSec * loopCount * fps).roundToInt().coerceIn(48, 300)

        val pb = ProcessBuilder(
            "ffmpeg", "-y", "-loglevel", "error",
            "-f", "rawvideo",
            "-pix_fmt", "argb",
            "-s", "${totalW}x${totalH}",
            "-r", fps.toString(),
            "-i", "pipe:0",
            "-c:v", "libx264",
            "-pix_fmt", "yuv420p",
            "-crf", "20",
            "-movflags", "+faststart",
            outFile.absolutePath
        )
        pb.redirectErrorStream(true)
        val proc = pb.start()

        val frameImg = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_ARGB)
        val pixels = (frameImg.raster.dataBuffer as DataBufferInt).data
        val rawBytes = ByteArray(pixels.size * 4)

        val poseBuf = MutableEvaluatedPose()
        val pool = RenderPool3D()
        val motionPath = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)
        val angles = listOf(
            "SIDE 0°" to StageCamera3D.PRESET_SIDE_YAW,
            "3/4 ${spec.lateral.defaultYawDeg.roundToInt()}°" to spec.lateral.defaultYawDeg,
            "FRONT 86°" to StageCamera3D.PRESET_FRONT_YAW
        )

        BufferedOutputStream(proc.outputStream, 1 shl 18).use { out ->
            for (frame in 0 until totalFrames) {
                val t = ((frame.toDouble() / (totalFrames.toDouble() / loopCount)) % 1.0).toFloat()
                val g = frameImg.createGraphics()
                configureTextHints(g)

                // Top HUD
                g.color = Color(StagePalette.PANEL, true)
                g.fillRect(0, 0, totalW, hudH)
                val phaseIdx = KinematicsEvaluator.resolvePhaseIndex(spec.phases, t)
                val phase = spec.phases[phaseIdx]
                val cueIdx = phase.cueIndex
                val cueText = if (cueIdx != null && meta != null && cueIdx in meta.cues.indices) {
                    "C${cueIdx + 1}: ${meta.cues[cueIdx]}"
                } else {
                    ""
                }

                g.font = FONT_TITLE
                g.color = Color(StagePalette.INK, true)
                g.drawString("${meta?.name ?: spec.exerciseId} (${spec.exerciseId})", 14, 26)

                g.font = FONT_MONO_BOLD
                g.color = Color(StagePalette.VOLT, true)
                g.drawString("${phase.phaseKey.name}  ·  t=${"%.2f".format(t)}", totalW - 220, 25)

                g.font = FONT_SUB
                g.color = Color(StagePalette.INK_MUTED, true)
                g.drawString(truncate(cueText, 125), 14, 48)

                // 3 synced camera panels
                for ((i, entry) in angles.withIndex()) {
                    val (label, yaw) = entry
                    val px = i * panelW
                    AwtStageCanvas.paintStageBackdrop(g, px, hudH, panelW, panelH)
                    val subG = g.create(px, hudH, panelW, panelH) as Graphics2D
                    StageSceneRenderer3D.renderFrame(
                        canvas = AwtStageCanvas(subG, panelW.toFloat(), panelH.toFloat(), density = 2.5f),
                        spec = spec,
                        t = t,
                        yawDeg = yaw,
                        pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                        poseBuffer = poseBuf,
                        pool = pool,
                        motionPath = motionPath
                    )
                    subG.dispose()

                    g.font = FONT_MONO_BOLD
                    g.color = Color(StagePalette.VOLT, true)
                    g.drawString(label, px + 10, hudH + 20)

                    g.color = Color(StagePalette.LINE_STRONG, true)
                    g.stroke = BasicStroke(1f)
                    g.drawRect(px, hudH, panelW - 1, panelH - 1)
                }

                AwtStageCanvas.paintScrubBar(g, 0, hudH, totalW, panelH, t, spec.phases)
                g.dispose()

                // Convert ARGB ints to big-endian [A, R, G, B] bytes for ffmpeg -pix_fmt argb.
                var bi = 0
                for (p in pixels) {
                    rawBytes[bi++] = (p ushr 24).toByte()
                    rawBytes[bi++] = (p ushr 16).toByte()
                    rawBytes[bi++] = (p ushr 8).toByte()
                    rawBytes[bi++] = p.toByte()
                }
                out.write(rawBytes)
            }
            out.flush()
        }

        val errOut = proc.inputStream.bufferedReader().readText()
        val exitCode = proc.waitFor()
        if (exitCode != 0) {
            error("ffmpeg failed (exit=$exitCode) for ${spec.exerciseId}: $errOut")
        }
    }

    private fun exportTurntable360Mp4(
        spec: ExerciseAnimationSpec,
        meta: ExerciseMeta?,
        outFile: File,
        fps: Int
    ) {
        val panelW = 560
        val panelH = 420
        val hudH = 56
        val totalW = panelW
        val totalH = hudH + panelH
        val loopCount = 2
        val cycleSec = (spec.cycleDurationMs / 1000.0).coerceIn(1.5, 6.0)
        val totalFrames = (cycleSec * loopCount * fps).roundToInt().coerceIn(72, 300)

        val pb = ProcessBuilder(
            "ffmpeg", "-y", "-loglevel", "error",
            "-f", "rawvideo",
            "-pix_fmt", "argb",
            "-s", "${totalW}x${totalH}",
            "-r", fps.toString(),
            "-i", "pipe:0",
            "-c:v", "libx264",
            "-pix_fmt", "yuv420p",
            "-crf", "20",
            "-movflags", "+faststart",
            outFile.absolutePath
        )
        pb.redirectErrorStream(true)
        val proc = pb.start()

        val frameImg = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_ARGB)
        val pixels = (frameImg.raster.dataBuffer as DataBufferInt).data
        val rawBytes = ByteArray(pixels.size * 4)

        val poseBuf = MutableEvaluatedPose()
        val pool = RenderPool3D()
        val motionPath = KinematicsEvaluator.sampleMotionPathData(spec, sampleCount = 28)

        BufferedOutputStream(proc.outputStream, 1 shl 18).use { out ->
            for (frame in 0 until totalFrames) {
                val frac = frame.toFloat() / totalFrames.toFloat()
                val t = ((frame.toDouble() / (totalFrames.toDouble() / loopCount)) % 1.0).toFloat()
                val yawDeg = StageCamera3D.normalizeYawDeg(spec.lateral.defaultYawDeg + frac * 360f)
                val g = frameImg.createGraphics()
                configureTextHints(g)

                g.color = Color(StagePalette.PANEL, true)
                g.fillRect(0, 0, totalW, hudH)
                val phase = spec.phases[KinematicsEvaluator.resolvePhaseIndex(spec.phases, t)]

                g.font = FONT_TITLE
                g.color = Color(StagePalette.INK, true)
                g.drawString("${meta?.name ?: spec.exerciseId} (360°)", 14, 24)

                g.font = FONT_MONO_BOLD
                g.color = Color(StagePalette.VOLT, true)
                g.drawString("yaw=${yawDeg.roundToInt()}° · ${phase.phaseKey.name} · t=${"%.2f".format(t)}", 14, 44)

                AwtStageCanvas.paintStageBackdrop(g, 0, hudH, panelW, panelH)
                val subG = g.create(0, hudH, panelW, panelH) as Graphics2D
                StageSceneRenderer3D.renderFrame(
                    canvas = AwtStageCanvas(subG, panelW.toFloat(), panelH.toFloat(), density = 2.6f),
                    spec = spec,
                    t = t,
                    yawDeg = yawDeg,
                    pitchDeg = StageCamera3D.DEFAULT_PITCH_DEG,
                    poseBuffer = poseBuf,
                    pool = pool,
                    motionPath = motionPath
                )
                subG.dispose()

                AwtStageCanvas.paintScrubBar(g, 0, hudH, panelW, panelH, t, spec.phases)
                g.dispose()

                var bi = 0
                for (p in pixels) {
                    rawBytes[bi++] = (p ushr 24).toByte()
                    rawBytes[bi++] = (p ushr 16).toByte()
                    rawBytes[bi++] = (p ushr 8).toByte()
                    rawBytes[bi++] = p.toByte()
                }
                out.write(rawBytes)
            }
            out.flush()
        }

        val errOut = proc.inputStream.bufferedReader().readText()
        val exitCode = proc.waitFor()
        if (exitCode != 0) {
            error("ffmpeg failed (exit=$exitCode) for ${spec.exerciseId} turntable: $errOut")
        }
    }

    private fun isFfmpegAvailable(): Boolean = runCatching {
        val p = ProcessBuilder("ffmpeg", "-version").start()
        p.waitFor() == 0
    }.getOrDefault(false)

    private fun configureTextHints(g: Graphics2D) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    }

    private fun drawScorePill(g: Graphics2D, x: Int, y: Int, score: Int) {
        val fg = when {
            score >= 90 -> Color(StagePalette.VOLT, true)
            score >= 70 -> Color(0xFFFBBF24.toInt(), true)
            else -> Color(0xFFFF5B5B.toInt(), true)
        }
        val bg = Color(fg.red, fg.green, fg.blue, 36)
        g.color = bg
        g.fillRoundRect(x, y, 52, 20, 8, 8)
        g.color = fg
        g.stroke = BasicStroke(1f)
        g.drawRoundRect(x, y, 52, 20, 8, 8)
        g.font = FONT_MONO_BOLD
        g.drawString("${score}pt", x + 8, y + 14)
    }

    private fun drawWrappedText(
        g: Graphics2D,
        text: String,
        x: Int,
        y: Int,
        maxWidth: Int,
        lineHeight: Int,
        maxLines: Int
    ) {
        g.font = FONT_CUE
        g.color = Color(StagePalette.INK, true)
        val fm = g.fontMetrics
        val words = text.split(" ")
        var line = StringBuilder()
        var cy = y
        var drawn = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (fm.stringWidth(candidate) <= maxWidth) {
                line = StringBuilder(candidate)
            } else {
                if (drawn == maxLines - 1) {
                    g.drawString(truncate(candidate, 52), x, cy)
                    return
                }
                g.drawString(line.toString(), x, cy)
                cy += lineHeight
                drawn++
                line = StringBuilder(word)
            }
        }
        if (line.isNotEmpty() && drawn < maxLines) {
            g.drawString(line.toString(), x, cy)
        }
    }

    private fun truncate(s: String, maxChars: Int): String =
        if (s.length <= maxChars) s else s.take(maxChars - 1) + "…"
}
