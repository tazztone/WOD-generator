package com.wodgen.ultimate.data

import com.wodgen.ultimate.engine.CritiqueFinding
import com.wodgen.ultimate.engine.CritiqueFindingCode
import com.wodgen.ultimate.engine.CritiqueFix
import com.wodgen.ultimate.engine.CritiqueGrade
import com.wodgen.ultimate.engine.EngineUtils
import com.wodgen.ultimate.engine.ScalingEngine

data class CritiqueUiStrings(
    val subModeAuto: String,
    val subModeCustom: String,
    val customBuilderTitle: String,
    val customBuilderSub: String,
    val workoutTitleHint: String,
    val addMovement: String,
    val addBuyIn: String,
    val removeBuyIn: String,
    val clearDraft: String,
    val cloneCurrent: String,
    val starterLabel: String,
    val starterCouplet: String,
    val starterTriplet: String,
    val starterEmom: String,
    val starterFullBody: String,
    val starterUpper: String,
    val starterLower: String,
    val emptyBuilderTitle: String,
    val emptyBuilderHint: String,
    val pickerTitle: String,
    val pickerSub: String,
    val safeOnlyToggle: String,
    val allPatterns: String,
    val inspectCritique: String,
    val previewAndStart: String,
    val critiqueButton: String,
    val editCustom: String,
    val critiqueTitle: String,
    val profileCheckLabel: String,
    val profileCheckSub: String,
    val scoreOutOf100: String,
    val gradeDialedIn: String,
    val gradeSolid: String,
    val gradeNeedsWork: String,
    val gradeHighRisk: String,
    val estTimeLabel: String,
    val capUtilizationLabel: String,
    val perRoundLabel: String,
    val avgStationLabel: String,
    val patternsTitle: String,
    val pushPullRatioFmt: String,
    val clashTimelineTitle: String,
    val noClashesLabel: String,
    val muscleSetsTitle: String,
    val totalSetsFmt: String,
    val sectionCritical: String,
    val sectionWarnings: String,
    val sectionSuggestions: String,
    val sectionStrengths: String,
    val applyAllFixesFmt: String,
    val undoLastFix: String,
    val scoreDeltaNoticeFmt: String,
    val fixAppliedNotice: String,
    val fixRevertedNotice: String,
    val draftClearedNotice: String,
    val clonedToBuilderNotice: String,
    val addAtLeastOneMove: String,
    val runInPreview: String,
    val saveBlueprint: String,
    val ladderSchemeLabel: String,
    val customSchemeHint: String,
    val roundsLabel: String,
    val timeCapLabel: String,
    val repsLabel: String,
    val setsLabel: String,
    val restLabel: String,
    val supersetLabel: String,
    val supersetNone: String,
    val partnerContinuousNote: String,
    val partnerIntervalNote: String,
    val tabataLockedNote: String,
    val deathByLockedNote: String,
    val moveUp: String,
    val moveDown: String,
    val removeMove: String,
    val setAsBuyIn: String,
    // Fix button labels
    val fixRemoveBuyIn: String,
    val fixKeepSingleMove: String,
    val fixConvertEmom: String,
    val fixSwapFmt: String,
    val fixRemoveDuplicate: String,
    val fixReorder: String,
    val fixScaleToFmt: String,
    val fixSetRoundsFmt: String,
    val fixSetCapFmt: String,
    val fixSetLadderFmt: String,
    val fixApplySubs: String,
    val fixAlignGoal: String,
    val fixUnlinkSupersetFmt: String,
    val fixAttachWarmup: String
)

data class FormattedFinding(
    val title: String,
    val detail: String,
    val fixLabel: String?
)

object LocalesCritique {
    private val en = CritiqueUiStrings(
        subModeAuto = "Auto Generate",
        subModeCustom = "Custom & Critique",
        customBuilderTitle = "Custom Workout Lab",
        customBuilderSub = "Assemble any workout from the library and audit it offline before starting.",
        workoutTitleHint = "Workout name (optional, e.g. Friday Grinder)",
        addMovement = "Add Movement",
        addBuyIn = "Add Buy-In",
        removeBuyIn = "Remove Buy-In",
        clearDraft = "Clear",
        cloneCurrent = "Clone Last WOD",
        starterLabel = "Quick start skeleton",
        starterCouplet = "RFT Couplet",
        starterTriplet = "AMRAP Triplet",
        starterEmom = "3-Move EMOM",
        starterFullBody = "Full Body",
        starterUpper = "Upper Split",
        starterLower = "Lower Split",
        emptyBuilderTitle = "Build your workout",
        emptyBuilderHint = "Add movements from the 128-exercise library or pick a quick-start skeleton to get instant pacing, clash, and balance coaching.",
        pickerTitle = "Choose Movement",
        pickerSub = "Search by name, pattern, or equipment",
        safeOnlyToggle = "Safe & available gear only",
        allPatterns = "All",
        inspectCritique = "Critique",
        previewAndStart = "Preview & Start",
        critiqueButton = "Critique",
        editCustom = "Edit Custom",
        critiqueTitle = "Workout Critique",
        profileCheckLabel = "Check my gear & injuries",
        profileCheckSub = "Toggle off to judge pure workout design",
        scoreOutOf100 = "/ 100",
        gradeDialedIn = "Dialed In",
        gradeSolid = "Solid with Tweaks",
        gradeNeedsWork = "Needs Rebalancing",
        gradeHighRisk = "High Risk",
        estTimeLabel = "Estimated work",
        capUtilizationLabel = "Cap fit",
        perRoundLabel = "Est. round",
        avgStationLabel = "Avg / min",
        patternsTitle = "Movement Patterns",
        pushPullRatioFmt = "Push %d : Pull %d",
        clashTimelineTitle = "Fatigue Transitions",
        noClashesLabel = "Clean transitions — no consecutive pattern or clash-tag collisions.",
        muscleSetsTitle = "Hard Sets by Muscle",
        totalSetsFmt = "%d total sets",
        sectionCritical = "Critical Issues",
        sectionWarnings = "Warnings",
        sectionSuggestions = "Coaching Suggestions",
        sectionStrengths = "What's Working Well",
        applyAllFixesFmt = "Apply All %d Fixes",
        undoLastFix = "Undo",
        scoreDeltaNoticeFmt = "Fixes applied: Score %d -> %d",
        fixAppliedNotice = "Fix applied",
        fixRevertedNotice = "Reverted last fix",
        draftClearedNotice = "Custom draft cleared",
        clonedToBuilderNotice = "Loaded into Custom Builder",
        addAtLeastOneMove = "Add at least one movement first",
        runInPreview = "Preview & Start",
        saveBlueprint = "Save Blueprint",
        ladderSchemeLabel = "Ladder Scheme",
        customSchemeHint = "Custom e.g. 15-12-9",
        roundsLabel = "Rounds",
        timeCapLabel = "Time Cap",
        repsLabel = "Target",
        setsLabel = "Sets",
        restLabel = "Rest",
        supersetLabel = "Superset",
        supersetNone = "None",
        partnerContinuousNote = "Partner Edition: enter team total reps (engine divides work across 2 athletes).",
        partnerIntervalNote = "Partner Edition: partners alternate rounds (you-go-I-go) on interval clocks.",
        tabataLockedNote = "Tabata uses 20s max reps / 10s rest on every station.",
        deathByLockedNote = "Death By adds +1 rep every minute on 1 scalable movement.",
        moveUp = "Move up",
        moveDown = "Move down",
        removeMove = "Remove movement",
        setAsBuyIn = "Buy-In",
        fixRemoveBuyIn = "Remove Buy-In",
        fixKeepSingleMove = "Keep 1 Move",
        fixConvertEmom = "Switch to EMOM",
        fixSwapFmt = "Swap -> %s",
        fixRemoveDuplicate = "Remove Duplicate",
        fixReorder = "Auto-Reorder",
        fixScaleToFmt = "Scale -> %s",
        fixSetRoundsFmt = "Set %d Rounds",
        fixSetCapFmt = "Set %d min",
        fixSetLadderFmt = "Use %s",
        fixApplySubs = "Apply Substitutions",
        fixAlignGoal = "Align to Goal",
        fixUnlinkSupersetFmt = "Unlink Superset %s",
        fixAttachWarmup = "Add Warmup"
    )

    private val de = en.copy(
        subModeAuto = "Automatisch",
        subModeCustom = "Eigenes & Kritik",
        customBuilderTitle = "Eigenes Workout-Labor",
        customBuilderSub = "Stelle dein Workout aus der Bibliothek zusammen und prüfe es offline.",
        workoutTitleHint = "Workout-Name (optional)",
        addMovement = "Übung hinzufügen",
        addBuyIn = "Buy-In hinzufügen",
        removeBuyIn = "Buy-In entfernen",
        clearDraft = "Leeren",
        cloneCurrent = "Letztes WOD klonen",
        starterLabel = "Schnellstart-Vorlage",
        emptyBuilderTitle = "Workout zusammenstellen",
        emptyBuilderHint = "Füge Übungen aus der Bibliothek hinzu oder wähle eine Vorlage für sofortiges Pacing- und Balance-Feedback.",
        pickerTitle = "Übung wählen",
        pickerSub = "Nach Name, Muster oder Equipment suchen",
        safeOnlyToggle = "Nur sicheres & verfügbares Equipment",
        allPatterns = "Alle",
        inspectCritique = "Kritik",
        previewAndStart = "Vorschau & Start",
        critiqueButton = "Kritik",
        editCustom = "Bearbeiten",
        critiqueTitle = "Workout-Kritik",
        profileCheckLabel = "Mein Equipment & Verletzungen prüfen",
        profileCheckSub = "Ausschalten für reine Trainingsdesign-Analyse",
        gradeDialedIn = "Optimal abgestimmt",
        gradeSolid = "Solide mit Feinschliff",
        gradeNeedsWork = "Nachbesserung nötig",
        gradeHighRisk = "Hohes Risiko",
        estTimeLabel = "Geschätzte Zeit",
        capUtilizationLabel = "Zeitbudget",
        perRoundLabel = "Pro Runde",
        avgStationLabel = "Schnitt / Min",
        patternsTitle = "Bewegungsmuster",
        clashTimelineTitle = "Ermüdungs-Übergänge",
        noClashesLabel = "Saubere Übergänge — keine doppelten Muster oder Clash-Tags.",
        muscleSetsTitle = "Arbeitssätze pro Muskel",
        totalSetsFmt = "%d Sätze gesamt",
        sectionCritical = "Kritische Punkte",
        sectionWarnings = "Warnungen",
        sectionSuggestions = "Coaching-Tipps",
        sectionStrengths = "Das passt bereits",
        applyAllFixesFmt = "Alle %d Fixes anwenden",
        undoLastFix = "Rückgängig",
        scoreDeltaNoticeFmt = "Fixes angewendet: Score %d -> %d",
        fixAppliedNotice = "Fix angewendet",
        fixRevertedNotice = "Letzten Fix rückgängig gemacht",
        draftClearedNotice = "Entwurf geleert",
        clonedToBuilderNotice = "Im Editor geladen",
        addAtLeastOneMove = "Füge zuerst mindestens eine Übung hinzu",
        runInPreview = "Vorschau & Start",
        saveBlueprint = "Speichern",
        roundsLabel = "Runden",
        timeCapLabel = "Zeitlimit",
        setsLabel = "Sätze",
        restLabel = "Pause",
        supersetNone = "Keiner",
        fixRemoveBuyIn = "Buy-In entfernen",
        fixKeepSingleMove = "Auf 1 Übung kürzen",
        fixConvertEmom = "Zu EMOM wechseln",
        fixSwapFmt = "Tausch -> %s",
        fixRemoveDuplicate = "Duplikat entfernen",
        fixReorder = "Neu ordnen",
        fixScaleToFmt = "Skalieren -> %s",
        fixSetRoundsFmt = "%d Runden",
        fixSetCapFmt = "%d Min",
        fixSetLadderFmt = "%s nutzen",
        fixApplySubs = "Skalierungen anwenden",
        fixAlignGoal = "An Ziel anpassen",
        fixUnlinkSupersetFmt = "Supersatz %s lösen",
        fixAttachWarmup = "Warmup hinzufügen"
    )

    private val es = en.copy(
        subModeAuto = "Automático",
        subModeCustom = "Propio y Crítica",
        customBuilderTitle = "Constructor y Crítica",
        customBuilderSub = "Arma cualquier entreno desde la biblioteca y analízalo sin conexión.",
        workoutTitleHint = "Nombre del entreno (opcional)",
        addMovement = "Añadir ejercicio",
        addBuyIn = "Añadir Buy-In",
        removeBuyIn = "Quitar Buy-In",
        clearDraft = "Limpiar",
        cloneCurrent = "Clonar último WOD",
        starterLabel = "Plantilla rápida",
        emptyBuilderTitle = "Construye tu entreno",
        emptyBuilderHint = "Añade ejercicios de la biblioteca o elige una plantilla rápida para recibir análisis instantáneo.",
        pickerTitle = "Elegir ejercicio",
        pickerSub = "Busca por nombre, patrón o equipo",
        safeOnlyToggle = "Solo equipo disponible y seguro",
        allPatterns = "Todos",
        inspectCritique = "Analizar",
        previewAndStart = "Vista previa",
        critiqueButton = "Crítica",
        editCustom = "Editar",
        critiqueTitle = "Crítica del Entreno",
        profileCheckLabel = "Verificar mi equipo y lesiones",
        profileCheckSub = "Desactívalo para evaluar solo el diseño",
        gradeDialedIn = "Muy bien equilibrado",
        gradeSolid = "Sólido con ajustes",
        gradeNeedsWork = "Necesita ajustes",
        gradeHighRisk = "Riesgo alto",
        estTimeLabel = "Tiempo estimado",
        capUtilizationLabel = "Ajuste al límite",
        patternsTitle = "Patrones de movimiento",
        clashTimelineTitle = "Transiciones de fatiga",
        noClashesLabel = "Transiciones limpias sin choques consecutivos.",
        muscleSetsTitle = "Series por músculo",
        totalSetsFmt = "%d series totales",
        sectionCritical = "Problemas críticos",
        sectionWarnings = "Advertencias",
        sectionSuggestions = "Sugerencias",
        sectionStrengths = "Puntos fuertes",
        applyAllFixesFmt = "Aplicar %d mejoras",
        undoLastFix = "Deshacer",
        scoreDeltaNoticeFmt = "Mejoras aplicadas: Nota %d -> %d",
        fixAppliedNotice = "Mejora aplicada",
        fixRevertedNotice = "Última mejora deshecha",
        draftClearedNotice = "Borrador borrado",
        clonedToBuilderNotice = "Cargado en el editor",
        addAtLeastOneMove = "Añade al menos un ejercicio primero",
        runInPreview = "Vista previa y empezar",
        saveBlueprint = "Guardar plantilla",
        roundsLabel = "Rondas",
        timeCapLabel = "Límite",
        setsLabel = "Series",
        restLabel = "Descanso",
        supersetNone = "Ninguna",
        fixRemoveBuyIn = "Quitar Buy-In",
        fixKeepSingleMove = "Dejar 1 ejercicio",
        fixConvertEmom = "Cambiar a EMOM",
        fixSwapFmt = "Cambiar -> %s",
        fixRemoveDuplicate = "Quitar duplicado",
        fixReorder = "Reordenar",
        fixScaleToFmt = "Ajustar -> %s",
        fixSetRoundsFmt = "Poner %d rondas",
        fixSetCapFmt = "Poner %d min",
        fixSetLadderFmt = "Usar %s",
        fixApplySubs = "Aplicar sustituciones",
        fixAlignGoal = "Ajustar al objetivo",
        fixUnlinkSupersetFmt = "Separar superserie %s",
        fixAttachWarmup = "Añadir calentamiento"
    )

    private val fr = en.copy(
        subModeAuto = "Automatique",
        subModeCustom = "Perso & Analyse",
        customBuilderTitle = "Atelier Perso",
        customBuilderSub = "Créez votre séance depuis la bibliothèque et analysez-la hors ligne.",
        workoutTitleHint = "Nom de la séance (optionnel)",
        addMovement = "Ajouter un exercice",
        addBuyIn = "Ajouter un Buy-In",
        removeBuyIn = "Retirer le Buy-In",
        clearDraft = "Effacer",
        cloneCurrent = "Cloner le dernier WOD",
        starterLabel = "Modèle rapide",
        emptyBuilderTitle = "Créez votre séance",
        emptyBuilderHint = "Ajoutez des mouvements de la bibliothèque ou choisissez un modèle rapide pour obtenir une analyse instantanée.",
        pickerTitle = "Choisir un mouvement",
        pickerSub = "Rechercher par nom, schéma ou matériel",
        safeOnlyToggle = "Matériel disponible et sûr uniquement",
        allPatterns = "Tous",
        inspectCritique = "Analyser",
        previewAndStart = "Aperçu & Lancer",
        critiqueButton = "Analyse",
        editCustom = "Modifier",
        critiqueTitle = "Analyse de la séance",
        profileCheckLabel = "Vérifier mon matériel & blessures",
        profileCheckSub = "Désactivez pour évaluer la séance seule",
        gradeDialedIn = "Bien calibré",
        gradeSolid = "Solide avec ajustements",
        gradeNeedsWork = "À rééquilibrer",
        gradeHighRisk = "Risque élevé",
        estTimeLabel = "Temps estimé",
        capUtilizationLabel = "Charge / limite",
        patternsTitle = "Schémas moteurs",
        clashTimelineTitle = "Transitions de fatigue",
        noClashesLabel = "Transitions fluides sans surcharge consécutive.",
        muscleSetsTitle = "Séries par muscle",
        totalSetsFmt = "%d séries au total",
        sectionCritical = "Points critiques",
        sectionWarnings = "Avertissements",
        sectionSuggestions = "Suggestions",
        sectionStrengths = "Points forts",
        applyAllFixesFmt = "Appliquer les %d corrections",
        undoLastFix = "Annuler",
        scoreDeltaNoticeFmt = "Corrections appliquées : Score %d -> %d",
        fixAppliedNotice = "Correction appliquée",
        fixRevertedNotice = "Dernière correction annulée",
        draftClearedNotice = "Brouillon effacé",
        clonedToBuilderNotice = "Chargé dans l'atelier",
        addAtLeastOneMove = "Ajoutez au moins un exercice",
        runInPreview = "Aperçu & Lancer",
        saveBlueprint = "Enregistrer",
        roundsLabel = "Tours",
        timeCapLabel = "Limite",
        setsLabel = "Séries",
        restLabel = "Repos",
        supersetNone = "Aucun",
        fixRemoveBuyIn = "Retirer Buy-In",
        fixKeepSingleMove = "Garder 1 exo",
        fixConvertEmom = "Passer en EMOM",
        fixSwapFmt = "Remplacer -> %s",
        fixRemoveDuplicate = "Supprimer doublon",
        fixReorder = "Réordonner",
        fixScaleToFmt = "Adapter -> %s",
        fixSetRoundsFmt = "%d tours",
        fixSetCapFmt = "%d min",
        fixSetLadderFmt = "Utiliser %s",
        fixApplySubs = "Appliquer adaptations",
        fixAlignGoal = "Aligner sur l'objectif",
        fixUnlinkSupersetFmt = "Séparer superset %s",
        fixAttachWarmup = "Ajouter échauffement"
    )

    private val pt = en.copy(
        subModeAuto = "Automático",
        subModeCustom = "Personalizar",
        customBuilderTitle = "Montar e Criticar",
        customBuilderSub = "Monte qualquer treino da biblioteca e receba uma análise offline.",
        workoutTitleHint = "Nome do treino (opcional)",
        addMovement = "Adicionar exercício",
        addBuyIn = "Adicionar Buy-In",
        removeBuyIn = "Remover Buy-In",
        clearDraft = "Limpar",
        cloneCurrent = "Clonar último WOD",
        starterLabel = "Modelo rápido",
        emptyBuilderTitle = "Monte seu treino",
        emptyBuilderHint = "Adicione exercícios da biblioteca ou escolha um modelo rápido para receber análise instantânea.",
        pickerTitle = "Escolher exercício",
        pickerSub = "Buscar por nome, padrão ou equipamento",
        safeOnlyToggle = "Apenas equipamento disponível e seguro",
        allPatterns = "Todos",
        inspectCritique = "Criticar",
        previewAndStart = "Ver e Iniciar",
        critiqueButton = "Crítica",
        editCustom = "Editar",
        critiqueTitle = "Crítica do Treino",
        profileCheckLabel = "Checar meu equipamento e lesões",
        profileCheckSub = "Desative para avaliar apenas o treino",
        gradeDialedIn = "Muito bem ajustado",
        gradeSolid = "Sólido com ajustes",
        gradeNeedsWork = "Precisa de ajustes",
        gradeHighRisk = "Alto risco",
        estTimeLabel = "Tempo estimado",
        capUtilizationLabel = "Uso do tempo",
        patternsTitle = "Padrões de movimento",
        clashTimelineTitle = "Transições de fadiga",
        noClashesLabel = "Transições limpas sem sobrecarga consecutiva.",
        muscleSetsTitle = "Séries por músculo",
        totalSetsFmt = "%d séries no total",
        sectionCritical = "Problemas críticos",
        sectionWarnings = "Alertas",
        sectionSuggestions = "Sugestões",
        sectionStrengths = "Pontos positivos",
        applyAllFixesFmt = "Aplicar %d correções",
        undoLastFix = "Desfazer",
        scoreDeltaNoticeFmt = "Correções aplicadas: Nota %d -> %d",
        fixAppliedNotice = "Correção aplicada",
        fixRevertedNotice = "Última correção desfeita",
        draftClearedNotice = "Rascunho limpo",
        clonedToBuilderNotice = "Carregado no editor",
        addAtLeastOneMove = "Adicione pelo menos um exercício",
        runInPreview = "Ver e Iniciar",
        saveBlueprint = "Salvar modelo",
        roundsLabel = "Rounds",
        timeCapLabel = "Tempo limite",
        setsLabel = "Séries",
        restLabel = "Descanso",
        supersetNone = "Nenhum",
        fixRemoveBuyIn = "Remover Buy-In",
        fixKeepSingleMove = "Manter 1 exercício",
        fixConvertEmom = "Mudar para EMOM",
        fixSwapFmt = "Trocar -> %s",
        fixRemoveDuplicate = "Remover duplicado",
        fixReorder = "Reordenar",
        fixScaleToFmt = "Ajustar -> %s",
        fixSetRoundsFmt = "%d rounds",
        fixSetCapFmt = "%d min",
        fixSetLadderFmt = "Usar %s",
        fixApplySubs = "Aplicar substituições",
        fixAlignGoal = "Ajustar ao objetivo",
        fixUnlinkSupersetFmt = "Desvincular superset %s",
        fixAttachWarmup = "Adicionar aquecimento"
    )

    fun get(lang: String): CritiqueUiStrings = when (lang) {
        "de" -> de
        "es" -> es
        "fr" -> fr
        "pt" -> pt
        else -> en
    }

    fun gradeLabel(grade: CritiqueGrade, c: CritiqueUiStrings): String = when (grade) {
        CritiqueGrade.DIALED_IN -> c.gradeDialedIn
        CritiqueGrade.SOLID -> c.gradeSolid
        CritiqueGrade.NEEDS_WORK -> c.gradeNeedsWork
        CritiqueGrade.HIGH_RISK -> c.gradeHighRisk
    }

    fun formatDuration(seconds: Int): String {
        val safe = maxOf(0, seconds)
        val m = safe / 60
        val s = safe % 60
        return if (m > 0) "${m}:${s.toString().padStart(2, '0')}" else "${s}s"
    }

    fun formatFixLabel(
        fix: CritiqueFix?,
        exerciseMap: Map<String, Exercise>,
        lang: String
    ): String? {
        if (fix == null) return null
        val c = get(lang)
        return when (fix) {
            is CritiqueFix.RemoveInvalidBuyIn -> c.fixRemoveBuyIn
            is CritiqueFix.TrimDeathByToSingle -> c.fixKeepSingleMove
            is CritiqueFix.ConvertDeathByToEmom -> c.fixConvertEmom
            is CritiqueFix.SwapExercise -> {
                val repName = EngineUtils.getExerciseName(exerciseMap[fix.replacementId], lang).ifEmpty { fix.replacementId }
                String.format(c.fixSwapFmt, repName)
            }
            is CritiqueFix.RemoveDuplicate -> c.fixRemoveDuplicate
            is CritiqueFix.ReorderForFlow -> c.fixReorder
            is CritiqueFix.ScaleReps -> {
                val ex = null
                String.format(c.fixScaleToFmt, ScalingEngine.formatReps(fix.newReps, ex))
            }
            is CritiqueFix.AdjustRounds -> String.format(c.fixSetRoundsFmt, fix.newRounds)
            is CritiqueFix.AdjustTimeCap -> String.format(c.fixSetCapFmt, fix.newTimeCap)
            is CritiqueFix.AdjustLadderScheme -> String.format(c.fixSetLadderFmt, fix.scheme)
            is CritiqueFix.ApplyDifficultySubstitutions -> c.fixApplySubs
            is CritiqueFix.AlignStrengthPrescription -> c.fixAlignGoal
            is CritiqueFix.UnlinkClashingSuperset -> String.format(c.fixUnlinkSupersetFmt, fix.groupPrefix)
            is CritiqueFix.AttachWarmup -> c.fixAttachWarmup
        }
    }

    fun formatFinding(
        finding: CritiqueFinding,
        exerciseMap: Map<String, Exercise>,
        lang: String
    ): FormattedFinding {
        val ui = LocalesUi.get(lang)
        val exName: (Int) -> String = { idx ->
            finding.exerciseIds.getOrNull(idx)?.let { id ->
                EngineUtils.getExerciseName(exerciseMap[id], lang).ifEmpty { id }
            }.orEmpty()
        }
        val fixLabel = formatFixLabel(finding.fix, exerciseMap, lang)
        val (title, detail) = when (finding.code) {
            CritiqueFindingCode.EMPTY_WORKOUT ->
                "No movements added" to "Add at least one movement from the library to generate a critique."

            CritiqueFindingCode.INJURY_CONFLICT -> {
                val area = finding.textArg.ifEmpty { "Injury Filter" }
                val tags = finding.tags.joinToString(", ")
                "Injury conflict: ${exName(0)}" to
                    "Triggers your $area filter via [$tags]. Swap to a joint-friendly alternative before starting."
            }

            CritiqueFindingCode.MISSING_EQUIPMENT -> {
                val eqLabel = ui.equipmentNames[finding.textArg] ?: finding.textArg
                "Missing gear: ${exName(0)}" to
                    "Requires $eqLabel, which is currently disabled in your equipment profile."
            }

            CritiqueFindingCode.MISSING_BENCH ->
                "Bench required: ${exName(0)}" to
                    "This movement needs a Bench, which is currently disabled in your equipment profile."

            CritiqueFindingCode.DUPLICATE_EXERCISE ->
                "Duplicate movement: ${exName(0)}" to
                    "Appears more than once in the workout, stacking redundant local fatigue."

            CritiqueFindingCode.INVALID_BUY_IN_FORMAT ->
                "Buy-In incompatible with ${finding.textArg}" to
                    "Interval clocks (${finding.textArg}) do not support a Buy-In opener. Remove it to keep timing clean."

            CritiqueFindingCode.BUY_IN_EXCLUDED_MOVE ->
                "High-strain Buy-In: ${exName(0)}" to
                    "Plyometric or high-strain openers spike fatigue before Part B even begins. Prefer monostructural cardio or controlled core."

            CritiqueFindingCode.BUY_IN_TOO_LONG ->
                "Buy-In eats too much clock" to
                    "Estimated ${formatDuration(finding.primaryValue)} exceeds 25% of your ${formatDuration(finding.secondaryValue)} cap."

            CritiqueFindingCode.DEATH_BY_MULTI_MOVE ->
                "Death By needs 1 movement" to
                    "You have ${finding.primaryValue} movements. Death By escalates +1 rep/min on a single scalable movement."

            CritiqueFindingCode.DEATH_BY_FIXED_MOVE ->
                "Non-scalable Death By move: ${exName(0)}" to
                    "Distance, time-hold, or fixed-prescription exercises cannot escalate +1 rep every minute."

            CritiqueFindingCode.DEATH_BY_HIGH_SKILL ->
                "High-skill Death By move: ${exName(0)}" to
                    "High-skill or VeryHigh intensity movements fail prematurely under Death By fatigue."

            CritiqueFindingCode.DEATH_BY_LONG_CAP ->
                "Death By cap too long (${finding.primaryValue} min)" to
                    "Recommended maximum is ${finding.secondaryValue} min so total escalating volume stays realistic."

            CritiqueFindingCode.TABATA_SLOW_MOVE ->
                "Slow setup for Tabata: ${exName(0)}" to
                    "Heavy barbell or slow-transition movements waste the 20s sprint / 10s rest Tabata window."

            CritiqueFindingCode.TABATA_CAP_OUT_OF_RANGE ->
                "Tabata duration out of range (${finding.primaryValue} min)" to
                    "Standard Tabata runs between 4 and 20 minutes (8–40 intervals of 20s/10s)."

            CritiqueFindingCode.INTERVAL_UNREACHED_STATIONS ->
                "Unreached stations in ${finding.textArg}" to
                    "${finding.primaryValue} movements exceed ${finding.secondaryValue} total intervals — later stations will never be performed."

            CritiqueFindingCode.INTERVAL_UNEVEN_ROTATION ->
                "Uneven ${finding.textArg} station turns" to
                    "${finding.primaryValue} intervals do not divide evenly across ${finding.secondaryValue} stations, so early stations get extra rounds."

            CritiqueFindingCode.EMOM_STATION_OVER_BUDGET ->
                "EMOM station too dense: ${exName(0)}" to
                    "Estimated ~${finding.primaryValue}s of work per minute exceeds the ${finding.secondaryValue}s cap, leaving too little rest/transition."

            CritiqueFindingCode.WORKOUT_OVER_CAP ->
                "Volume likely exceeds time cap" to
                    "Estimated ${formatDuration(finding.primaryValue)} vs. ${formatDuration(finding.secondaryValue)} cap. Trim reps, lower rounds, or extend the clock."

            CritiqueFindingCode.WORKOUT_UNDER_CAP ->
                "Light volume for time cap" to
                    "Estimated ${formatDuration(finding.primaryValue)} uses under 40% of your ${formatDuration(finding.secondaryValue)} cap."

            CritiqueFindingCode.AMRAP_ROUND_TOO_LONG ->
                "AMRAP round is too long (~${formatDuration(finding.primaryValue)})" to
                    "Target under ${formatDuration(finding.secondaryValue)} per round so athletes cycle multiple rounds cleanly."

            CritiqueFindingCode.AMRAP_ROUND_TOO_SHORT ->
                "Very fast AMRAP round (~${formatDuration(finding.primaryValue)})" to
                    "Rounds under 25s turn into constant transitions; consider slightly higher reps or another movement."

            CritiqueFindingCode.LADDER_FIXED_HEAVY ->
                "Heavy fixed movement in Ladder" to
                    "Cap per-round distances or calories across high-round ladders."

            CritiqueFindingCode.ADJACENT_SAME_PATTERN -> {
                val pat = ui.patternNames[finding.textArg] ?: finding.textArg
                "Back-to-back $pat: ${exName(0)} -> ${exName(1)}" to
                    "Consecutive movements share the $pat pattern, accelerating local muscular bottlenecking."
            }

            CritiqueFindingCode.ADJACENT_CLASH_TAGS -> {
                val tags = finding.tags.joinToString(", ")
                "Fatigue clash [$tags]: ${exName(0)} -> ${exName(1)}" to
                    "Both consecutive movements tax [$tags]. Reordering spreads interference and sustains output."
            }

            CritiqueFindingCode.PUSH_PULL_IMBALANCE ->
                "Push / Pull skew (${finding.primaryValue} Push : ${finding.secondaryValue} Pull)" to
                    "Unbalanced upper-body volume can overload one side of the shoulder girdle."

            CritiqueFindingCode.SINGLE_PATTERN_STACK -> {
                val pat = ui.patternNames[finding.textArg] ?: finding.textArg
                "Heavy $pat stacking (${finding.primaryValue}/${finding.secondaryValue} moves)" to
                    "Over half of this balanced session loads $pat. Mix in complementary patterns."
            }

            CritiqueFindingCode.DIFFICULTY_SKILL_MISMATCH ->
                "Movement exceeds ${finding.textArg} scale" to
                    "${finding.exerciseIds.size} movement(s) (${exName(0)}) are high-skill or VeryHigh intensity for ${finding.textArg}. Apply recommended Skill Substitutions."

            CritiqueFindingCode.DIFFICULTY_VERY_HIGH_EXCESS ->
                "Too many VeryHigh moves (${finding.primaryValue} / max ${finding.secondaryValue})" to
                    "Stacking multiple VeryHigh intensity movements degrades form under metabolic fatigue."

            CritiqueFindingCode.STRENGTH_METCON_LEAK ->
                "Conditioning drill in Strength: ${exName(0)}" to
                    "Metcon/cardio drills compromise force production in a structured Strength session."

            CritiqueFindingCode.STRENGTH_ORDER_INVERTED ->
                "Lift order inverted: ${exName(0)} before ${exName(1)}" to
                    "Place heavier primary/compound lifts before ${finding.textArg} work while neural drive is fresh."

            CritiqueFindingCode.STRENGTH_SUPERSET_CLASH ->
                "Agonist superset clash (Group ${finding.textArg})" to
                    "${exName(0)} and ${exName(1)} hit overlapping muscles/patterns. Pair antagonist groups instead or run straight sets."

            CritiqueFindingCode.STRENGTH_GOAL_MISMATCH ->
                "Prescription off ${finding.textArg} target: ${exName(0)}" to
                    "Sets, rep range, or rest period drift from optimal ${finding.textArg} parameters."

            CritiqueFindingCode.STRENGTH_DURATION_OVER ->
                "Session exceeds target time" to
                    "Estimated ${formatDuration(finding.primaryValue)} (sets + rest) exceeds your ${formatDuration(finding.secondaryValue)} window."

            CritiqueFindingCode.STRENGTH_DURATION_UNDER ->
                "Session shorter than target" to
                    "Estimated ${formatDuration(finding.primaryValue)} leaves substantial unused time in your ${formatDuration(finding.secondaryValue)} window."

            CritiqueFindingCode.STRENGTH_MUSCLE_OVERLOAD ->
                "High single-muscle volume (${finding.primaryValue} sets)" to
                    "Exceeds 16 hard sets on ${finding.textArg.replace('_', ' ')} in one session — risk of junk volume."

            CritiqueFindingCode.STRENGTH_ANTAGONIST_IMBALANCE ->
                "Push / Pull imbalance (${finding.primaryValue} Push : ${finding.secondaryValue} Pull)" to
                    "Include opposing pulling or pushing work for balanced joint health."

            CritiqueFindingCode.RECENT_HISTORY_OVERLAP ->
                "Repeated from last 3 sessions (${finding.primaryValue})" to
                    "${exName(0)} appeared in your recent Logbook entries. Swapping keeps stimulus fresh and aids recovery."

            CritiqueFindingCode.MISSING_WARMUP ->
                "No Warmup Protocol attached" to
                    "Attach a pattern-matched warmup sequence to prime joints and ramp heart rate before starting."

            CritiqueFindingCode.PASS_SAFETY ->
                "Joint & equipment safe" to
                    "Every movement fits your active Injury Filters and available equipment."

            CritiqueFindingCode.PASS_PACING ->
                "Realistic pacing & format fit" to
                    "Work density, interval rotation, and time cap align cleanly for this format."

            CritiqueFindingCode.PASS_FLOW ->
                "Clean fatigue flow" to
                    "No consecutive Movement Pattern repeats or Clash Tag collisions."

            CritiqueFindingCode.PASS_STRENGTH_ORDER ->
                "Smart lift sequencing" to
                    "Exercises progress cleanly from primary compounds to accessories/isolations without clashing supersets."

            CritiqueFindingCode.PASS_BALANCE ->
                "Well-balanced movement profile" to
                    "Healthy distribution across patterns without severe Push/Pull or single-muscle overload."

            CritiqueFindingCode.PASS_VARIETY ->
                "Fresh movement variety" to
                    "Zero overlap with movements logged in your last 3 Logbook sessions."
        }
        return FormattedFinding(title = title, detail = detail, fixLabel = fixLabel)
    }
}
