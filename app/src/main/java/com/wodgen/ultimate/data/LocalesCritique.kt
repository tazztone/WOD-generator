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
    val fixAttachWarmup: String,
    val fixAllShort: String,
    // Paste-to-Parse sheet
    val pasteWorkoutButton: String,
    val pasteModalTitle: String,
    val pasteModalSub: String,
    val pasteInputHint: String,
    val pasteFromClipboard: String,
    val pastePreviewTitle: String,
    val pasteDetectedFmt: String,
    val pasteUnmatchedHint: String,
    val pasteSkip: String,
    val pasteUnskip: String,
    val pastePick: String,
    val pasteReplaceDraft: String,
    val pasteAppendDraft: String,
    val pasteImportButton: String,
    val pasteNoMovesDetected: String,
    val pasteImportedNoticeFmt: String,
    val pasteSampleCouplet: String,
    val pasteSampleEmom: String,
    val pasteSampleStrength: String,
    val pasteBuyInBadge: String,
    val pasteSkippedBadge: String,
    // 7-day Weekly Load & Recovery
    val weeklyToggleLabel: String,
    val weeklyToggleSub: String,
    val weeklyLoadTitle: String,
    val weeklyDaysTrainedFmt: String,
    val weeklyNoHistory: String,
    val weeklyHotspotsTitle: String,
    val weeklyPushPullFmt: String,
    val weeklyBalancedNote: String,
    val logbookWeeklyTitle: String,
    // Gym Equipment Profiles
    val gymProfilesLabel: String,
    val profileFullBox: String,
    val profileHomeDumbbells: String,
    val profileHotelBodyweight: String,
    val saveProfileButton: String,
    val updateProfileButton: String,
    val newProfileTitle: String,
    val profileNameHint: String,
    val deleteProfileLabel: String,
    val profileSavedNoticeFmt: String,
    val profileUpdatedNoticeFmt: String,
    val profileAppliedNoticeFmt: String,
    val profileCustomUnsaved: String,
    val switchGymProfileLabel: String,
    // Custom Exercises
    val newCustomExercise: String,
    val editCustomExercise: String,
    val customExerciseBadge: String,
    val exerciseNameLabel: String,
    val exerciseNameHint: String,
    val patternLabel: String,
    val equipmentLabel: String,
    val intensityLabel: String,
    val modesLabel: String,
    val roleLabel: String,
    val tagsLabel: String,
    val saveExerciseButton: String,
    val deleteExerciseButton: String,
    val customExerciseSavedNotice: String,
    val customExerciseDeletedNotice: String,
    // In-place Blueprint Editing
    val editingBlueprintBannerFmt: String,
    val saveBlueprintChanges: String,
    val saveAsCopy: String,
    val cancelBlueprintEdit: String,
    val blueprintUpdatedNotice: String,
    val blueprintCopiedNotice: String,
    val editBlueprintAction: String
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
        fixAttachWarmup = "Add Warmup",
        fixAllShort = "Fix All",
        pasteWorkoutButton = "Paste Text",
        pasteModalTitle = "Paste Workout Text",
        pasteModalSub = "Parse whiteboard WODs or strength logs offline in seconds.",
        pasteInputHint = "e.g. 21-15-9 Thrusters, Pull-ups\nor EMOM 12: 15 KB Swings / 10 Burpees",
        pasteFromClipboard = "Paste",
        pastePreviewTitle = "Parsed Preview",
        pasteDetectedFmt = "%s · %d min · %d/%d matched",
        pasteUnmatchedHint = "Unmatched — tap a suggestion, pick from library, or skip",
        pasteSkip = "Skip",
        pasteUnskip = "Restore",
        pastePick = "Pick",
        pasteReplaceDraft = "Replace draft",
        pasteAppendDraft = "Append",
        pasteImportButton = "Import to Builder",
        pasteNoMovesDetected = "Paste or type at least one recognizable movement.",
        pasteImportedNoticeFmt = "Imported %d movement(s)",
        pasteSampleCouplet = "21-15-9 Fran",
        pasteSampleEmom = "EMOM 12",
        pasteSampleStrength = "4×8 Strength",
        pasteBuyInBadge = "BUY-IN",
        pasteSkippedBadge = "SKIPPED",
        weeklyToggleLabel = "Check 7-day Logbook load",
        weeklyToggleSub = "Flag consecutive-day stacking & weekly Push/Pull gaps",
        weeklyLoadTitle = "7-Day Load & Recovery",
        weeklyDaysTrainedFmt = "%d/7 days · %d sessions",
        weeklyNoHistory = "Log workouts in the Logbook to unlock 7-day load & recovery coaching.",
        weeklyHotspotsTitle = "Recent Fatigue Hotspots",
        weeklyPushPullFmt = "7d Push %d : Pull %d",
        weeklyBalancedNote = "No multi-day overuse hotspots detected this week.",
        logbookWeeklyTitle = "7-Day Training Load",
        gymProfilesLabel = "Gym Profiles",
        profileFullBox = "Full Box",
        profileHomeDumbbells = "Home Dumbbells",
        profileHotelBodyweight = "Hotel Bodyweight",
        saveProfileButton = "Save Profile",
        updateProfileButton = "Update",
        newProfileTitle = "Save Gym Profile",
        profileNameHint = "Profile name (e.g. Garage Gym)",
        deleteProfileLabel = "Delete profile",
        profileSavedNoticeFmt = "Saved profile: %s",
        profileUpdatedNoticeFmt = "Updated profile: %s",
        profileAppliedNoticeFmt = "Switched to %s",
        profileCustomUnsaved = "Custom gear",
        switchGymProfileLabel = "Gym profile",
        newCustomExercise = "New Exercise",
        editCustomExercise = "Edit Exercise",
        customExerciseBadge = "CUSTOM",
        exerciseNameLabel = "Movement Name",
        exerciseNameHint = "e.g. Sandbag Over Shoulder",
        patternLabel = "Movement Pattern",
        equipmentLabel = "Equipment",
        intensityLabel = "Intensity",
        modesLabel = "Modes",
        roleLabel = "Strength Role",
        tagsLabel = "Joint & Fatigue Tags",
        saveExerciseButton = "Save Exercise",
        deleteExerciseButton = "Delete",
        customExerciseSavedNotice = "Custom exercise saved",
        customExerciseDeletedNotice = "Custom exercise deleted",
        editingBlueprintBannerFmt = "Editing Blueprint: %s",
        saveBlueprintChanges = "Save Changes",
        saveAsCopy = "Save Copy",
        cancelBlueprintEdit = "Cancel",
        blueprintUpdatedNotice = "Blueprint updated in place",
        blueprintCopiedNotice = "Saved as a new Blueprint",
        editBlueprintAction = "Edit"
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
        fixAttachWarmup = "Warmup hinzufügen",
        fixAllShort = "Alle fixen",
        pasteWorkoutButton = "Text einfügen",
        pasteModalTitle = "Workout-Text einfügen",
        pasteModalSub = "Whiteboard-WODs oder Kraftpläne offline in Sekunden importieren.",
        pasteInputHint = "z.B. 21-15-9 Thrusters, Pull-ups\noder EMOM 12: 15 KB Swings / 10 Burpees",
        pasteFromClipboard = "Einfügen",
        pastePreviewTitle = "Erkannte Vorschau",
        pasteDetectedFmt = "%s · %d Min · %d/%d erkannt",
        pasteUnmatchedHint = "Nicht erkannt — Vorschlag wählen, suchen oder überspringen",
        pasteSkip = "Überspringen",
        pasteUnskip = "Wiederherstellen",
        pastePick = "Wählen",
        pasteReplaceDraft = "Entwurf ersetzen",
        pasteAppendDraft = "Anhängen",
        pasteImportButton = "In Editor übernehmen",
        pasteNoMovesDetected = "Füge mindestens eine erkennbare Übung ein.",
        pasteImportedNoticeFmt = "%d Übung(en) importiert",
        pasteSampleCouplet = "21-15-9 Fran",
        pasteSampleEmom = "EMOM 12",
        pasteSampleStrength = "4×8 Kraft",
        weeklyToggleLabel = "7-Tage-Logbuchlast prüfen",
        weeklyToggleSub = "Erkennt Folgetag-Überlastung & fehlendes Zugvolumen",
        weeklyLoadTitle = "7-Tage-Last & Erholung",
        weeklyDaysTrainedFmt = "%d/7 Tage · %d Einheiten",
        weeklyNoHistory = "Protokolliere Einheiten im Logbuch für 7-Tage-Belastungsanalysen.",
        weeklyHotspotsTitle = "Aktuelle Ermüdungspunkte",
        weeklyPushPullFmt = "7T Push %d : Pull %d",
        weeklyBalancedNote = "Keine mehrtägige Überlastung in dieser Woche.",
        logbookWeeklyTitle = "7-Tage-Trainingslast",
        gymProfilesLabel = "Gym-Profile",
        profileFullBox = "Volle Box",
        profileHomeDumbbells = "Home-Kurzhanteln",
        profileHotelBodyweight = "Hotel-Bodyweight",
        saveProfileButton = "Profil speichern",
        updateProfileButton = "Aktualisieren",
        newProfileTitle = "Gym-Profil speichern",
        profileNameHint = "Profilname (z.B. Garagen-Gym)",
        deleteProfileLabel = "Profil löschen",
        profileSavedNoticeFmt = "Profil gespeichert: %s",
        profileUpdatedNoticeFmt = "Profil aktualisiert: %s",
        profileAppliedNoticeFmt = "Gewechselt zu %s",
        profileCustomUnsaved = "Eigene Auswahl",
        switchGymProfileLabel = "Gym-Profil",
        newCustomExercise = "Neue Übung",
        editCustomExercise = "Übung bearbeiten",
        customExerciseBadge = "EIGEN",
        exerciseNameLabel = "Übungsname",
        exerciseNameHint = "z.B. Sandbag Clean",
        patternLabel = "Bewegungsmuster",
        equipmentLabel = "Equipment",
        intensityLabel = "Intensität",
        modesLabel = "Modi",
        roleLabel = "Kraft-Rolle",
        tagsLabel = "Gelenk- & Ermüdungs-Tags",
        saveExerciseButton = "Übung speichern",
        deleteExerciseButton = "Löschen",
        customExerciseSavedNotice = "Eigene Übung gespeichert",
        customExerciseDeletedNotice = "Eigene Übung gelöscht",
        editingBlueprintBannerFmt = "Vorlage bearbeiten: %s",
        saveBlueprintChanges = "Änderungen speichern",
        saveAsCopy = "Als Kopie",
        cancelBlueprintEdit = "Abbrechen",
        blueprintUpdatedNotice = "Vorlage direkt aktualisiert",
        blueprintCopiedNotice = "Als neue Vorlage gespeichert",
        editBlueprintAction = "Bearbeiten"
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
        fixAttachWarmup = "Añadir calentamiento",
        fixAllShort = "Corregir todo",
        pasteWorkoutButton = "Pegar texto",
        pasteModalTitle = "Pegar texto del entreno",
        pasteModalSub = "Convierte WODs de pizarra o rutinas de fuerza sin conexión.",
        pasteInputHint = "ej. 21-15-9 Thrusters, Pull-ups\no EMOM 12: 15 KB Swings / 10 Burpees",
        pasteFromClipboard = "Pegar",
        pastePreviewTitle = "Vista previa",
        pasteDetectedFmt = "%s · %d min · %d/%d reconocidos",
        pasteUnmatchedHint = "Sin coincidencia — elige sugerencia, busca u omite",
        pasteSkip = "Omitir",
        pasteUnskip = "Restaurar",
        pastePick = "Elegir",
        pasteReplaceDraft = "Reemplazar",
        pasteAppendDraft = "Añadir",
        pasteImportButton = "Importar al editor",
        pasteNoMovesDetected = "Pega o escribe al menos un ejercicio reconocible.",
        pasteImportedNoticeFmt = "%d ejercicio(s) importados",
        pasteSampleStrength = "4×8 Fuerza",
        weeklyToggleLabel = "Analizar carga de 7 días",
        weeklyToggleSub = "Detecta sobrecarga consecutiva y déficit de tracción",
        weeklyLoadTitle = "Carga y recuperación (7 días)",
        weeklyDaysTrainedFmt = "%d/7 días · %d sesiones",
        weeklyNoHistory = "Registra entrenos en el diario para ver el análisis de 7 días.",
        weeklyHotspotsTitle = "Zonas de fatiga reciente",
        weeklyPushPullFmt = "7d Empuje %d : Tirón %d",
        weeklyBalancedNote = "Sin acumulación excesiva en días consecutivos.",
        logbookWeeklyTitle = "Carga semanal (7 días)",
        gymProfilesLabel = "Perfiles de gimnasio",
        profileFullBox = "Box completo",
        profileHomeDumbbells = "Mancuernas casa",
        profileHotelBodyweight = "Hotel sin equipo",
        saveProfileButton = "Guardar perfil",
        updateProfileButton = "Actualizar",
        newProfileTitle = "Guardar perfil de equipo",
        profileNameHint = "Nombre (ej. Gimnasio casa)",
        deleteProfileLabel = "Eliminar perfil",
        profileSavedNoticeFmt = "Perfil guardado: %s",
        profileUpdatedNoticeFmt = "Perfil actualizado: %s",
        profileAppliedNoticeFmt = "Cambiado a %s",
        profileCustomUnsaved = "Equipo propio",
        switchGymProfileLabel = "Perfil de gym",
        newCustomExercise = "Nuevo ejercicio",
        editCustomExercise = "Editar ejercicio",
        customExerciseBadge = "PROPIO",
        exerciseNameLabel = "Nombre del ejercicio",
        exerciseNameHint = "ej. Cargada con saco",
        patternLabel = "Patrón motor",
        equipmentLabel = "Equipo",
        intensityLabel = "Intensidad",
        modesLabel = "Modos",
        roleLabel = "Rol de fuerza",
        tagsLabel = "Etiquetas de fatiga/articulación",
        saveExerciseButton = "Guardar ejercicio",
        deleteExerciseButton = "Eliminar",
        customExerciseSavedNotice = "Ejercicio propio guardado",
        customExerciseDeletedNotice = "Ejercicio propio eliminado",
        editingBlueprintBannerFmt = "Editando plantilla: %s",
        saveBlueprintChanges = "Guardar cambios",
        saveAsCopy = "Guardar copia",
        cancelBlueprintEdit = "Cancelar",
        blueprintUpdatedNotice = "Plantilla actualizada",
        blueprintCopiedNotice = "Guardada como nueva plantilla",
        editBlueprintAction = "Editar"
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
        fixAttachWarmup = "Ajouter échauffement",
        fixAllShort = "Tout corriger",
        pasteWorkoutButton = "Coller texte",
        pasteModalTitle = "Coller un texte de séance",
        pasteModalSub = "Importez vos WODs ou séances de force hors ligne en quelques secondes.",
        pasteInputHint = "ex. 21-15-9 Thrusters, Pull-ups\nou EMOM 12: 15 KB Swings / 10 Burpees",
        pasteFromClipboard = "Coller",
        pastePreviewTitle = "Aperçu analysé",
        pasteDetectedFmt = "%s · %d min · %d/%d reconnus",
        pasteUnmatchedHint = "Non reconnu — choisissez une suggestion, recherchez ou ignorez",
        pasteSkip = "Ignorer",
        pasteUnskip = "Rétablir",
        pastePick = "Choisir",
        pasteReplaceDraft = "Remplacer",
        pasteAppendDraft = "Ajouter",
        pasteImportButton = "Importer dans l'atelier",
        pasteNoMovesDetected = "Collez ou saisissez au moins un exercice reconnu.",
        pasteImportedNoticeFmt = "%d exercice(s) importé(s)",
        pasteSampleStrength = "4×8 Force",
        weeklyToggleLabel = "Analyser la charge sur 7 jours",
        weeklyToggleSub = "Signale les surcharges consécutives et le manque de tirage",
        weeklyLoadTitle = "Charge & Récupération (7 j)",
        weeklyDaysTrainedFmt = "%d/7 jours · %d séances",
        weeklyNoHistory = "Enregistrez vos séances dans le journal pour débloquer l'analyse 7 jours.",
        weeklyHotspotsTitle = "Zones de fatigue récentes",
        weeklyPushPullFmt = "7j Poussée %d : Tirage %d",
        weeklyBalancedNote = "Aucune surcharge sur jours consécutifs cette semaine.",
        logbookWeeklyTitle = "Charge sur 7 jours",
        gymProfilesLabel = "Profils de salle",
        profileFullBox = "Box complète",
        profileHomeDumbbells = "Haltères maison",
        profileHotelBodyweight = "Hôtel poids du corps",
        saveProfileButton = "Sauver profil",
        updateProfileButton = "Mettre à jour",
        newProfileTitle = "Enregistrer un profil matériel",
        profileNameHint = "Nom (ex. Garage Gym)",
        deleteProfileLabel = "Supprimer le profil",
        profileSavedNoticeFmt = "Profil enregistré : %s",
        profileUpdatedNoticeFmt = "Profil mis à jour : %s",
        profileAppliedNoticeFmt = "Basculé sur %s",
        profileCustomUnsaved = "Matériel perso",
        switchGymProfileLabel = "Profil salle",
        newCustomExercise = "Nouvel exercice",
        editCustomExercise = "Modifier l'exercice",
        customExerciseBadge = "PERSO",
        exerciseNameLabel = "Nom de l'exercice",
        exerciseNameHint = "ex. Sandbag Carry",
        patternLabel = "Schéma moteur",
        equipmentLabel = "Matériel",
        intensityLabel = "Intensité",
        modesLabel = "Modes",
        roleLabel = "Rôle force",
        tagsLabel = "Tags articulaires & fatigue",
        saveExerciseButton = "Enregistrer l'exercice",
        deleteExerciseButton = "Supprimer",
        customExerciseSavedNotice = "Exercice perso enregistré",
        customExerciseDeletedNotice = "Exercice perso supprimé",
        editingBlueprintBannerFmt = "Modification du modèle : %s",
        saveBlueprintChanges = "Enregistrer",
        saveAsCopy = "Copier",
        cancelBlueprintEdit = "Annuler",
        blueprintUpdatedNotice = "Modèle mis à jour",
        blueprintCopiedNotice = "Enregistré comme nouveau modèle",
        editBlueprintAction = "Modifier"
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
        fixAttachWarmup = "Adicionar aquecimento",
        fixAllShort = "Corrigir tudo",
        pasteWorkoutButton = "Colar texto",
        pasteModalTitle = "Colar texto do treino",
        pasteModalSub = "Converta WODs de lousa ou treinos de força offline em segundos.",
        pasteInputHint = "ex. 21-15-9 Thrusters, Pull-ups\nou EMOM 12: 15 KB Swings / 10 Burpees",
        pasteFromClipboard = "Colar",
        pastePreviewTitle = "Prévia analisada",
        pasteDetectedFmt = "%s · %d min · %d/%d reconhecidos",
        pasteUnmatchedHint = "Não reconhecido — toque numa sugestão, escolha ou pule",
        pasteSkip = "Pular",
        pasteUnskip = "Restaurar",
        pastePick = "Escolher",
        pasteReplaceDraft = "Substituir",
        pasteAppendDraft = "Adicionar",
        pasteImportButton = "Importar no editor",
        pasteNoMovesDetected = "Cole ou digite ao menos um exercício reconhecível.",
        pasteImportedNoticeFmt = "%d exercício(s) importado(s)",
        pasteSampleStrength = "4×8 Força",
        weeklyToggleLabel = "Analisar carga de 7 dias",
        weeklyToggleSub = "Detecta sobrecarga consecutiva e falta de puxada",
        weeklyLoadTitle = "Carga e recuperação (7 dias)",
        weeklyDaysTrainedFmt = "%d/7 dias · %d sessões",
        weeklyNoHistory = "Registre treinos no diário para ver sua carga semanal de 7 dias.",
        weeklyHotspotsTitle = "Pontos de fadiga recente",
        weeklyPushPullFmt = "7d Empurrar %d : Puxar %d",
        weeklyBalancedNote = "Sem sobrecarga consecutiva detectada nesta semana.",
        logbookWeeklyTitle = "Carga semanal (7 dias)",
        gymProfilesLabel = "Perfis de academia",
        profileFullBox = "Box completo",
        profileHomeDumbbells = "Halteres em casa",
        profileHotelBodyweight = "Hotel sem equipamento",
        saveProfileButton = "Salvar perfil",
        updateProfileButton = "Atualizar",
        newProfileTitle = "Salvar perfil de equipamento",
        profileNameHint = "Nome (ex. Garagem)",
        deleteProfileLabel = "Excluir perfil",
        profileSavedNoticeFmt = "Perfil salvo: %s",
        profileUpdatedNoticeFmt = "Perfil atualizado: %s",
        profileAppliedNoticeFmt = "Alternado para %s",
        profileCustomUnsaved = "Equipamento próprio",
        switchGymProfileLabel = "Perfil de gym",
        newCustomExercise = "Novo exercício",
        editCustomExercise = "Editar exercício",
        customExerciseBadge = "PRÓPRIO",
        exerciseNameLabel = "Nome do exercício",
        exerciseNameHint = "ex. Sandbag Clean",
        patternLabel = "Padrão de movimento",
        equipmentLabel = "Equipamento",
        intensityLabel = "Intensidade",
        modesLabel = "Modos",
        roleLabel = "Papel na força",
        tagsLabel = "Tags articulares e fadiga",
        saveExerciseButton = "Salvar exercício",
        deleteExerciseButton = "Excluir",
        customExerciseSavedNotice = "Exercício próprio salvo",
        customExerciseDeletedNotice = "Exercício próprio excluído",
        editingBlueprintBannerFmt = "Editando modelo: %s",
        saveBlueprintChanges = "Salvar alterações",
        saveAsCopy = "Salvar cópia",
        cancelBlueprintEdit = "Cancelar",
        blueprintUpdatedNotice = "Modelo atualizado",
        blueprintCopiedNotice = "Salvo como novo modelo",
        editBlueprintAction = "Editar"
    )

    fun get(lang: String): CritiqueUiStrings = when (lang) {
        "de" -> de
        "es" -> es
        "fr" -> fr
        "pt" -> pt
        else -> en
    }

    fun profileDisplayName(profile: EquipmentProfile, c: CritiqueUiStrings): String = when (profile.id) {
        EquipmentProfile.ID_FULL_BOX -> c.profileFullBox
        EquipmentProfile.ID_HOME_DUMBBELLS -> c.profileHomeDumbbells
        EquipmentProfile.ID_HOTEL_BODYWEIGHT -> c.profileHotelBodyweight
        else -> profile.name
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

            CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK -> {
                val label = ui.patternNames[finding.textArg]
                    ?: finding.textArg.replace('_', ' ').replaceFirstChar { it.uppercase() }
                "Consecutive-day $label stacking (${finding.primaryValue} days)" to
                    "Your Logbook already loaded $label yesterday (${finding.secondaryValue} weekly load). Swap ${exName(0)} or rotate patterns to protect recovery."
            }

            CritiqueFindingCode.WEEKLY_PULL_NEGLECTED ->
                "Neglected weekly pulling (${finding.primaryValue} Push : ${finding.secondaryValue} Pull)" to
                    "Across the last 7 days plus this session, pushing heavily outweighs pulling. Swap in a rowing or pull-up movement to balance shoulder health."

            CritiqueFindingCode.WEEKLY_HIGH_FREQUENCY_FATIGUE ->
                "High 7-day training frequency (${finding.primaryValue}/7 days)" to
                    "You logged ${finding.primaryValue} training days this week (${finding.secondaryValue} consecutive). Consider scaling intensity or capping duration to avoid accumulated fatigue."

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

            CritiqueFindingCode.PASS_WEEKLY_BALANCE ->
                "Balanced 7-day recovery load" to
                    "This session complements your past 7 days of logged training without consecutive-day overuse."
        }
        return FormattedFinding(title = title, detail = detail, fixLabel = fixLabel)
    }
}
