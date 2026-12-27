package com.wodgen.ultimate.data

data class TooltipSheetData(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String,
    val highlights: List<Pair<String, String>> = emptyList(),
    val openGuideFormatsAction: Boolean = false
)

object TermId {
    const val STRENGTH_SPLITS = "strength_splits"
    const val MUSCLE_EMPHASIS = "muscle_emphasis"
    const val STRENGTH_GOALS = "strength_goals"
    const val RPE = "rpe"
    const val SUPERSETS = "supersets"
    const val DIFFICULTY = "difficulty"
    const val WOD_FOCUS = "wod_focus"
    const val PART_A = "part_a"
    const val PART_B = "part_b"
    const val BUY_IN = "buy_in"
    const val PARTNER = "partner"
    const val WARMUP = "warmup"
    const val INJURIES = "injuries"
    const val PATTERNS = "patterns"
    const val SKILL = "skill"
    const val EXERCISE_ROLES = "exercise_roles"
    const val AUTO_COUNT = "auto_count"
    const val ONE_RM = "one_rm"
}

object GlossaryCatalog {

    fun get(termId: String, lang: String): TooltipSheetData? =
        tableFor(lang)[termId] ?: en[termId]

    fun fromPlainText(title: String, badge: String, body: String): TooltipSheetData =
        TooltipSheetData(
            id = "custom",
            title = title,
            badge = badge,
            summary = body
        )

    private fun tableFor(lang: String): Map<String, TooltipSheetData> = when (lang) {
        "de" -> de
        "es" -> es
        "fr" -> fr
        "pt" -> pt
        else -> en
    }

    private val en: Map<String, TooltipSheetData> = listOf(
        TooltipSheetData(
            id = TermId.STRENGTH_SPLITS,
            title = "Training Splits",
            badge = "Strength Structure",
            summary = "Pick a weekly split program, then choose today's day. Multi-day splits highlight your suggested NEXT day based on your last logged strength session.",
            highlights = listOf(
                "Full Body" to "Hits squat, hinge, push, pull, and core in one balanced session.",
                "Upper / Lower" to "Alternates upper-body push/pull days with lower-body squat/hinge days.",
                "Push / Pull / Legs" to "Splits pressing, pulling, and lower body into dedicated high-focus days."
            )
        ),
        TooltipSheetData(
            id = TermId.MUSCLE_EMPHASIS,
            title = "Optional Muscle Emphasis",
            badge = "Targeted Bias",
            summary = "Leave unselected for a balanced session, or pick one muscle group compatible with today's day to bias 2–3 movements toward it (e.g., Lower + Glutes).",
            highlights = listOf(
                "Balanced (default)" to "Even coverage across all patterns in your chosen day.",
                "With Emphasis" to "Prioritizes primary movers for that muscle while keeping your split intact."
            )
        ),
        TooltipSheetData(
            id = TermId.STRENGTH_GOALS,
            title = "Training Goals Explained",
            badge = "Sets · Reps · Rest",
            summary = "Your goal sets rep ranges, rest timers, and effort (RPE) across every lift in the session.",
            highlights = listOf(
                "Strength" to "Heavy loads (3–6 reps) with 2–3 min rest to maximize peak force.",
                "Hypertrophy" to "Moderate loads (8–12 reps) with 60–90s rest to maximize muscle growth.",
                "Powerbuilding" to "Hybrid: heavy strength sets (4–6 reps) on main lifts, plus hypertrophy volume (8–15 reps) on accessories.",
                "Endurance" to "Lighter loads (15–25 reps) with short 40–60s rests to build muscular stamina."
            )
        ),
        TooltipSheetData(
            id = TermId.RPE,
            title = "RPE (Effort Scale)",
            badge = "1–10 Intensity",
            summary = "Rate of Perceived Exertion tells you how hard a set should feel based on how many clean reps you still have left in reserve.",
            highlights = listOf(
                "RPE 7–7.5" to "Challenging but controlled — about 2–3 clean reps left in the tank.",
                "RPE 8–8.5" to "Hard working set — about 1–2 reps left before form breaks down.",
                "RPE 9" to "Near-max effort — maybe 1 rep left, typically used on safe isolations."
            )
        ),
        TooltipSheetData(
            id = TermId.SUPERSETS,
            title = "Accessory Supersets",
            badge = "A1 / A2 Pairing",
            summary = "Pairs secondary lifts back-to-back (e.g., A1 + A2) to save gym time while keeping your primary heavy compound lifts as straight sets.",
            highlights = listOf(
                "How Rest Works" to "Complete A1, move straight to A2, and your automatic rest countdown starts once both partner sets are checked off."
            )
        ),
        TooltipSheetData(
            id = TermId.DIFFICULTY,
            title = "Difficulty Level",
            badge = "Rx · Scaled · Beginner",
            summary = "Adjusts volume, movement complexity, and intensity caps automatically without needing to rebuild your workout.",
            highlights = listOf(
                "Rx" to "100% prescribed volume with full movement pool and no automatic substitutions.",
                "Scaled" to "80% volume, swaps advanced skills for intermediate progressions, excludes extreme-intensity moves.",
                "Beginner" to "60% volume, accessible progressions, and lighter starting set counts in Strength mode."
            )
        ),
        TooltipSheetData(
            id = TermId.WOD_FOCUS,
            title = "WOD Conditioning Focus",
            badge = "Movement Bias",
            summary = "Steers movement selection toward your chosen conditioning style while still preventing back-to-back fatigue clashes.",
            highlights = listOf(
                "Balanced" to "Even mix across squat, hinge, push, pull, core, and cardio.",
                "Cardio / Core" to "Biases engine builders or trunk work throughout the clock.",
                "Strength / Gymnastics" to "Favors loaded lifts or bodyweight/bar/ring skills (Gymnastics drops heavy implements)."
            )
        ),
        TooltipSheetData(
            id = TermId.PART_A,
            title = "Part A (Pre-WOD Strength)",
            badge = "Strength Primer",
            summary = "An optional heavy compound lift performed before your Part B conditioning block, chosen to complement the movement patterns in Part B.",
            highlights = listOf(
                "Smart Pairing" to "If Part B is squat-heavy, Part A prioritizes a complementary push, pull, or hinge lift."
            )
        ),
        TooltipSheetData(
            id = TermId.PART_B,
            title = "Part B (Conditioning)",
            badge = "Main Metcon",
            summary = "Your primary timed conditioning block formatted as AMRAP, RFT, EMOM, Chipper, Tabata, Ladder, or Death By.",
            openGuideFormatsAction = true
        ),
        TooltipSheetData(
            id = TermId.BUY_IN,
            title = "Buy-In Opener",
            badge = "One-Time Entry",
            summary = "A single exercise performed once right at the start of continuous-clock workouts (AMRAP, RFT, Chipper, Ladder) before beginning your main rounds.",
            highlights = listOf(
                "Time-Budgeted" to "Automatically capped to fit comfortably inside your total time cap and never duplicated in the main workout."
            )
        ),
        TooltipSheetData(
            id = TermId.PARTNER,
            title = "Partner Edition",
            badge = "2× Volume · Split Work",
            summary = "Designed for two athletes sharing one workout clock. One partner works while the other rests, splitting reps however you like.",
            highlights = listOf(
                "Smart Scaling" to "Doubles countable rep targets on continuous formats while keeping EMOM/Tabata intervals, distances, and holds realistic."
            )
        ),
        TooltipSheetData(
            id = TermId.WARMUP,
            title = "Targeted Warmup",
            badge = "Movement-Matched",
            summary = "Generates a quick mobility and activation sequence matched directly to the joints, patterns, and heavy lifts in your session.",
            highlights = listOf(
                "Strength Mode" to "Includes targeted joint prep plus progressive ramp-up sets before your first working weight."
            )
        ),
        TooltipSheetData(
            id = TermId.INJURIES,
            title = "Injury Protection Filters",
            badge = "Joint Safety",
            summary = "Excludes exercises tagged with aggravating mechanics for any selected area across WODs, Part A lifts, Strength sessions, and swap lists.",
            highlights = listOf(
                "Shoulders / Knees / Back" to "Combine multiple filters anytime; the generator automatically substitutes safer alternatives."
            )
        ),
        TooltipSheetData(
            id = TermId.PATTERNS,
            title = "Movement Patterns",
            badge = "6 Biomechanical Groups",
            summary = "Every exercise is categorized into Squat, Hinge, Push, Pull, Core, or Cardio so sessions stay balanced and avoid back-to-back fatigue clashes."
        ),
        TooltipSheetData(
            id = TermId.SKILL,
            title = "Skill Movement",
            badge = "High Technique",
            summary = "Indicates an advanced gymnastics, Olympic lifting, or coordination movement (e.g., Double-Unders, Muscle-Ups, Handstand Walks).",
            highlights = listOf(
                "Auto-Substitution" to "Included in Rx; automatically swapped for accessible progressions in Scaled and Beginner modes."
            )
        ),
        TooltipSheetData(
            id = TermId.EXERCISE_ROLES,
            title = "Lift Order & Roles",
            badge = "Session Flow",
            summary = "Strength workouts automatically order lifts from heaviest compound movements down to targeted finishers so you lift freshest when it matters most.",
            highlights = listOf(
                "Primary Compound" to "Your anchor multi-joint lift with the highest load and longest rest.",
                "Compound / Accessory" to "Secondary multi-joint lifts that build strength and volume.",
                "Isolation" to "Single-joint finishers targeting specific muscles safely near fatigue."
            )
        ),
        TooltipSheetData(
            id = TermId.AUTO_COUNT,
            title = "Auto Exercise Count",
            badge = "Duration-Matched",
            summary = "Automatically picks the ideal number of exercises (3–8) for your session duration and training goal so you finish on time without rushing rest periods."
        ),
        TooltipSheetData(
            id = TermId.ONE_RM,
            title = "Estimated 1RM (Epley)",
            badge = "Strength Benchmark",
            summary = "Estimates your one-rep max from any submaximal set using the Epley formula: Weight × (1 + Reps ÷ 30), then generates 50%–100% training loads.",
            highlights = listOf(
                "Tip" to "Tap any percentage tile below to send that weight straight into the Olympic Plate Loader."
            )
        )
    ).associateBy { it.id }

    private val de: Map<String, TooltipSheetData> = listOf(
        TooltipSheetData(
            id = TermId.STRENGTH_SPLITS,
            title = "Trainings-Splits",
            badge = "Kraft-Struktur",
            summary = "Wähle zuerst ein Split-Programm und dann den heutigen Trainingstag. Mehrtägige Splits markieren den nächsten empfohlenen Tag anhand deines Logbuchs.",
            highlights = listOf(
                "Ganzkörper" to "Trainiert Kniebeuge, Hüftbeuge, Drücken, Ziehen und Core in einer Einheit.",
                "Ober- / Unterkörper" to "Wechselt zwischen Oberkörper- und Unterkörper-Tagen.",
                "Push / Pull / Beine" to "Trennt Drücken, Ziehen und Beine in fokussierte Einheiten."
            )
        ),
        TooltipSheetData(
            id = TermId.MUSCLE_EMPHASIS,
            title = "Optionaler Muskel-Fokus",
            badge = "Gezielter Schwerpunkt",
            summary = "Ohne Auswahl bleibt der Tag ausgewogen. Wähle optional eine passende Muskelgruppe, um 2–3 Übungen gezielt darauf auszurichten (z. B. Unterkörper + Gesäß)."
        ),
        TooltipSheetData(
            id = TermId.STRENGTH_GOALS,
            title = "Trainingsziele im Vergleich",
            badge = "Sätze · Wdh · Pause",
            summary = "Dein Ziel steuert Wiederholungsbereiche, Pausenzeiten und Anstrengung (RPE) für alle Übungen.",
            highlights = listOf(
                "Kraft" to "Schwere Lasten (3–6 Wdh) mit 2–3 Min Pause für Maximalkraft.",
                "Hypertrophie" to "Moderate Lasten (8–12 Wdh) mit 60–90s Pause für Muskelaufbau.",
                "Powerbuilding" to "Hybrid: schwere Grundübungen (4–6 Wdh) plus Hypertrophie-Volumen (8–15 Wdh) bei Nebenübungen.",
                "Ausdauer" to "Leichtere Lasten (15–25 Wdh) mit 40–60s Pause für Kraftausdauer."
            )
        ),
        TooltipSheetData(
            id = TermId.RPE,
            title = "RPE (Anstrengungsskala)",
            badge = "Skala 1–10",
            summary = "RPE beschreibt, wie hart ein Satz sich anfühlt – gemessen an den sauberen Wiederholungen in Reserve.",
            highlights = listOf(
                "RPE 7–7.5" to "Fordernd, aber kontrolliert – ca. 2–3 Wdh Reserve.",
                "RPE 8–8.5" to "Harter Arbeitssatz – ca. 1–2 Wdh Reserve.",
                "RPE 9" to "Fast maximal – noch ca. 1 Wdh möglich."
            )
        ),
        TooltipSheetData(
            id = TermId.SUPERSETS,
            title = "Assistenz-Supersätze",
            badge = "A1 / A2 Paarung",
            summary = "Koppelt Nebenübungen paarweise (A1 + A2), während schwere Grundübungen regulär bleiben. Der Pausentimer startet erst nach beiden Partner-Sätzen."
        ),
        TooltipSheetData(
            id = TermId.DIFFICULTY,
            title = "Schwierigkeitsgrad",
            badge = "Rx · Scaled · Anfänger",
            summary = "Passt Volumen, Technikanspruch und Intensität automatisch an dein Niveau an.",
            highlights = listOf(
                "Rx" to "100 % Volumen ohne Ersatzübungen.",
                "Scaled" to "80 % Volumen, ersetzt anspruchsvolle Skills.",
                "Anfänger" to "60 % Volumen mit zugänglichen Alternativen."
            )
        ),
        TooltipSheetData(
            id = TermId.WOD_FOCUS,
            title = "WOD-Fokus",
            badge = "Schwerpunkt",
            summary = "Gewichtet die Übungsauswahl Richtung Ausdauer, Kraft, Gymnastik oder Core – ohne direkte Überlastung gleicher Muster."
        ),
        TooltipSheetData(
            id = TermId.PART_A,
            title = "Teil A (Kraftblock)",
            badge = "Vor dem WOD",
            summary = "Optionale schwere Grundübung vor Teil B, gezielt komplementär zum Haupt-WOD gewählt."
        ),
        TooltipSheetData(
            id = TermId.PART_B,
            title = "Teil B (Conditioning)",
            badge = "Haupt-Metcon",
            summary = "Dein zeitgesteuertes Haupt-Workout als AMRAP, RFT, EMOM, Chipper, Tabata, Leiter oder Death By.",
            openGuideFormatsAction = true
        ),
        TooltipSheetData(
            id = TermId.BUY_IN,
            title = "Buy-In Auftakt",
            badge = "Einmalig zu Beginn",
            summary = "Eine optionale Übung einmalig vor den Hauptrunden bei fortlaufenden Formaten (AMRAP, RFT, Chipper, Leiter), passend zum Zeitlimit skaliert."
        ),
        TooltipSheetData(
            id = TermId.PARTNER,
            title = "Partner-Edition",
            badge = "2× Volumen · Teilen",
            summary = "Verdoppelt zählbare Wiederholungen in fortlaufenden Formaten, damit zwei Athleten sich die Arbeit teilen können."
        ),
        TooltipSheetData(
            id = TermId.WARMUP,
            title = "Gezieltes Aufwärmen",
            badge = "Passend zur Einheit",
            summary = "Erstellt Mobilitäts- und Aktivierungsübungen passend zu den Bewegungsmustern und Grundübungen deiner Einheit."
        ),
        TooltipSheetData(
            id = TermId.INJURIES,
            title = "Verletzungsfilter",
            badge = "Gelenkschutz",
            summary = "Blendet belastende Bewegungen für Schultern, Knie oder Rücken im gesamten Workout sowie bei Tauschvorschlägen aus."
        ),
        TooltipSheetData(
            id = TermId.PATTERNS,
            title = "Bewegungsmuster",
            badge = "6 Kategorien",
            summary = "Jede Übung gehört zu Kniebeuge, Hüftbeuge, Drücken, Ziehen, Core oder Cardio – für ausgewogene Sessions ohne Überlastung."
        ),
        TooltipSheetData(
            id = TermId.SKILL,
            title = "Skill-Übung",
            badge = "Hohe Technik",
            summary = "Kennzeichnet technisch anspruchsvolle Bewegungen. In Rx enthalten, in Scaled und Anfänger automatisch ersetzt."
        ),
        TooltipSheetData(
            id = TermId.EXERCISE_ROLES,
            title = "Übungsreihenfolge & Rollen",
            badge = "Ablauf",
            summary = "Kraft-Sessions starten mit schweren Grundübungen (Primary Compound) und schließen mit gezielten Neben- und Isolationsübungen ab."
        ),
        TooltipSheetData(
            id = TermId.AUTO_COUNT,
            title = "Automatische Übungsanzahl",
            badge = "Zeitangepasst",
            summary = "Wählt automatisch 3–8 Übungen passend zu deiner Dauer und den Pausen deines Trainingsziels."
        ),
        TooltipSheetData(
            id = TermId.ONE_RM,
            title = "Geschätztes 1RM (Epley)",
            badge = "Kraft-Referenz",
            summary = "Berechnet dein geschätztes 1-Wdh-Maximum mit Gewicht × (1 + Wdh ÷ 30) und leitet 50–100 %-Trainingsgewichte ab."
        )
    ).associateBy { it.id }

    private val es: Map<String, TooltipSheetData> = listOf(
        TooltipSheetData(
            id = TermId.STRENGTH_SPLITS,
            title = "Divisiones de Fuerza",
            badge = "Estructura",
            summary = "Elige un programa de división y luego el día de hoy. Las divisiones de varios días marcan el siguiente día recomendado según tu historial.",
            highlights = listOf(
                "Cuerpo Completo" to "Trabaja sentadilla, bisagra, empuje, tirón y core en una sesión.",
                "Superior / Inferior" to "Alterna días de tren superior con días de tren inferior.",
                "Empuje / Tirón / Piernas" to "Separa empuje, tirón y piernas en sesiones dedicadas."
            )
        ),
        TooltipSheetData(
            id = TermId.MUSCLE_EMPHASIS,
            title = "Énfasis Muscular Opcional",
            badge = "Enfoque Extra",
            summary = "Déjalo sin seleccionar para una sesión equilibrada, o elige un músculo compatible con el día actual para priorizar 2–3 ejercicios (p. ej., Inferior + Glúteos)."
        ),
        TooltipSheetData(
            id = TermId.STRENGTH_GOALS,
            title = "Objetivos de Entrenamiento",
            badge = "Series · Reps · Descanso",
            summary = "Tu objetivo define las repeticiones, descansos y esfuerzo (RPE) de cada ejercicio.",
            highlights = listOf(
                "Fuerza" to "Cargas altas (3–6 reps) con 2–3 min de descanso para fuerza máxima.",
                "Hipertrofia" to "Cargas medias (8–12 reps) con 60–90s de descanso para masa muscular.",
                "Powerbuilding" to "Híbrido: compuestos pesados (4–6 reps) más volumen de hipertrofia (8–15 reps) en accesorios.",
                "Resistencia" to "Cargas ligeras (15–25 reps) con descansos cortos de 40–60s."
            )
        ),
        TooltipSheetData(
            id = TermId.RPE,
            title = "RPE (Escala de Esfuerzo)",
            badge = "Intensidad 1–10",
            summary = "Indica qué tan exigente debe sentirse cada serie según las repeticiones limpias que quedan en reserva.",
            highlights = listOf(
                "RPE 7–7.5" to "Controlado — unas 2–3 reps en reserva.",
                "RPE 8–8.5" to "Serie exigente — unas 1–2 reps en reserva.",
                "RPE 9" to "Casi al máximo — solo ~1 rep en reserva."
            )
        ),
        TooltipSheetData(
            id = TermId.SUPERSETS,
            title = "Superseries de Accesorios",
            badge = "Parejas A1 / A2",
            summary = "Agrupa ejercicios secundarios en pares consecutivos (A1 + A2) para ahorrar tiempo. El descanso automático empieza al completar ambos."
        ),
        TooltipSheetData(
            id = TermId.DIFFICULTY,
            title = "Nivel de Dificultad",
            badge = "Rx · Escalado · Principiante",
            summary = "Adapta automáticamente volumen, complejidad técnica e intensidad.",
            highlights = listOf(
                "Rx" to "100 % volumen estándar sin sustituciones.",
                "Escalado" to "80 % volumen y progresiones accesibles en habilidades avanzadas.",
                "Principiante" to "60 % volumen con ejercicios seguros y manejables."
            )
        ),
        TooltipSheetData(
            id = TermId.WOD_FOCUS,
            title = "Enfoque del WOD",
            badge = "Sesgo Metcon",
            summary = "Orienta la selección hacia Cardio, Fuerza, Gimnasia o Core manteniendo el equilibrio entre patrones."
        ),
        TooltipSheetData(
            id = TermId.PART_A,
            title = "Parte A (Fuerza Previa)",
            badge = "Fuerza Pre-WOD",
            summary = "Levantamiento compuesto opcional antes de la Parte B, emparejado para complementar los patrones del WOD."
        ),
        TooltipSheetData(
            id = TermId.PART_B,
            title = "Parte B (Acondicionamiento)",
            badge = "Bloque Principal",
            summary = "Tu bloque principal cronometrado en formato AMRAP, RFT, EMOM, Chipper, Tabata, Escalera o Death By.",
            openGuideFormatsAction = true
        ),
        TooltipSheetData(
            id = TermId.BUY_IN,
            title = "Buy-In (Apertura)",
            badge = "Una Sola Vez",
            summary = "Un ejercicio realizado una sola vez al empezar formatos continuos (AMRAP, RFT, Chipper, Escalera), ajustado al límite de tiempo."
        ),
        TooltipSheetData(
            id = TermId.PARTNER,
            title = "Modo Pareja",
            badge = "2× Volumen · Repartir",
            summary = "Duplica las repeticiones numéricas en formatos continuos para repartir el trabajo entre dos atletas."
        ),
        TooltipSheetData(
            id = TermId.WARMUP,
            title = "Calentamiento Dirigido",
            badge = "A Medida",
            summary = "Genera movilidad y series de aproximación adaptadas exactamente a los movimientos de tu sesión."
        ),
        TooltipSheetData(
            id = TermId.INJURIES,
            title = "Filtros de Lesiones",
            badge = "Protección Articular",
            summary = "Excluye ejercicios exigentes para Hombros, Rodillas o Espalda en todo el entrenamiento y en los intercambios."
        ),
        TooltipSheetData(
            id = TermId.PATTERNS,
            title = "Patrones de Movimiento",
            badge = "6 Categorías",
            summary = "Cada ejercicio pertenece a Sentadilla, Bisagra, Empuje, Tirón, Core o Cardio para evitar fatiga repetida."
        ),
        TooltipSheetData(
            id = TermId.SKILL,
            title = "Movimiento Técnico (Skill)",
            badge = "Alta Técnica",
            summary = "Señala habilidades avanzadas que se mantienen en Rx y se sustituyen automáticamente en Escalado y Principiante."
        ),
        TooltipSheetData(
            id = TermId.EXERCISE_ROLES,
            title = "Orden y Roles",
            badge = "Estructura",
            summary = "Las sesiones ordenan primero los compuestos principales pesados y cierran con accesorios y aislamientos."
        ),
        TooltipSheetData(
            id = TermId.AUTO_COUNT,
            title = "Ejercicios Automáticos",
            badge = "Ajuste de Tiempo",
            summary = "Calcula de 3 a 8 ejercicios según la duración y los descansos de tu objetivo."
        ),
        TooltipSheetData(
            id = TermId.ONE_RM,
            title = "1RM Estimado (Epley)",
            badge = "Referencia",
            summary = "Calcula tu máximo a 1 repetición con Peso × (1 + Reps ÷ 30) y genera cargas del 50 % al 100 %."
        )
    ).associateBy { it.id }

    private val fr: Map<String, TooltipSheetData> = listOf(
        TooltipSheetData(
            id = TermId.STRENGTH_SPLITS,
            title = "Splits de Force",
            badge = "Structure",
            summary = "Choisissez un programme puis la séance du jour. Les splits multi-jours mettent en avant le jour suivant selon votre historique.",
            highlights = listOf(
                "Full Body" to "Travaille tout le corps en une séance équilibrée.",
                "Haut / Bas" to "Alterne séances Haut du corps et Bas du corps.",
                "Push / Pull / Jambes" to "Sépare poussée, tirage et jambes sur des séances dédiées."
            )
        ),
        TooltipSheetData(
            id = TermId.MUSCLE_EMPHASIS,
            title = "Priorité Musculaire Optionnelle",
            badge = "Accent Ciblé",
            summary = "Laissez vide pour un équilibre global, ou sélectionnez un muscle compatible avec le jour choisi pour orienter 2 à 3 exercices (ex. Bas + Fessiers)."
        ),
        TooltipSheetData(
            id = TermId.STRENGTH_GOALS,
            title = "Objectifs d'Entraînement",
            badge = "Séries · Reps · Repos",
            summary = "Votre objectif définit les plages de répétitions, temps de repos et l'effort (RPE).",
            highlights = listOf(
                "Force" to "Charges lourdes (3–6 reps) et repos de 2–3 min pour la force maximale.",
                "Hypertrophie" to "Charges modérées (8–12 reps) et repos de 60–90s pour le volume musculaire.",
                "Powerbuilding" to "Hybride : polyarticulaires lourds (4–6 reps) plus accessoires en hypertrophie (8–15 reps).",
                "Endurance" to "Charges légères (15–25 reps) avec repos courts de 40–60s."
            )
        ),
        TooltipSheetData(
            id = TermId.RPE,
            title = "RPE (Échelle d'Effort)",
            badge = "Intensité 1–10",
            summary = "Indique la difficulté cible d'une série selon le nombre de répétitions propres encore en réserve.",
            highlights = listOf(
                "RPE 7–7.5" to "Solide et contrôlé — environ 2–3 reps en réserve.",
                "RPE 8–8.5" to "Série intense — environ 1–2 reps en réserve.",
                "RPE 9" to "Quasi-maximal — ~1 rep en réserve."
            )
        ),
        TooltipSheetData(
            id = TermId.SUPERSETS,
            title = "Supersets Accessoires",
            badge = "Paires A1 / A2",
            summary = "Enchaîne deux exercices secondaires (A1 + A2) pour gagner du temps. Le repos démarre une fois les deux validés."
        ),
        TooltipSheetData(
            id = TermId.DIFFICULTY,
            title = "Niveau de Difficulté",
            badge = "Rx · Adapté · Débutant",
            summary = "Ajuste automatiquement volume, technicité et intensité.",
            highlights = listOf(
                "Rx" to "100 % du volume sans substitution.",
                "Adapté" to "80 % du volume et remplacements techniques.",
                "Débutant" to "60 % du volume avec progressions accessibles."
            )
        ),
        TooltipSheetData(
            id = TermId.WOD_FOCUS,
            title = "Focus WOD",
            badge = "Orientation",
            summary = "Oriente la séance vers Cardio, Force, Gymnastique ou Gainage tout en évitant la surcharge consécutive."
        ),
        TooltipSheetData(
            id = TermId.PART_A,
            title = "Partie A (Force)",
            badge = "Force Pré-WOD",
            summary = "Exercice polyarticulaire lourd optionnel choisi en complément de la Partie B."
        ),
        TooltipSheetData(
            id = TermId.PART_B,
            title = "Partie B (Conditioning)",
            badge = "Metcon Principal",
            summary = "Votre bloc principal chronométré (AMRAP, RFT, EMOM, Chipper, Tabata, Pyramide ou Death By).",
            openGuideFormatsAction = true
        ),
        TooltipSheetData(
            id = TermId.BUY_IN,
            title = "Buy-In",
            badge = "Entrée Unique",
            summary = "Exercice effectué une seule fois au début d'un format continu (AMRAP, RFT, Chipper, Pyramide)."
        ),
        TooltipSheetData(
            id = TermId.PARTNER,
            title = "Mode Partenaire",
            badge = "Volume ×2 · Partage",
            summary = "Double les répétitions chiffrées des formats continus pour partager l'effort à deux."
        ),
        TooltipSheetData(
            id = TermId.WARMUP,
            title = "Échauffement Ciblé",
            badge = "Adapté",
            summary = "Prépare les articulations et inclut des séries de montée en charge adaptées à votre séance."
        ),
        TooltipSheetData(
            id = TermId.INJURIES,
            title = "Filtres Blessures",
            badge = "Protection",
            summary = "Écarte les mouvements contraignants pour Épaules, Genoux ou Dos dans toute la séance."
        ),
        TooltipSheetData(
            id = TermId.PATTERNS,
            title = "Schémas Moteurs",
            badge = "6 Catégories",
            summary = "Squat, Charnière, Poussée, Tirage, Gainage et Cardio pour garder chaque séance équilibrée."
        ),
        TooltipSheetData(
            id = TermId.SKILL,
            title = "Mouvement Technique",
            badge = "Skill",
            summary = "Signale un mouvement exigeant techniquement, conservé en Rx et remplacé automatiquement en Adapté et Débutant."
        ),
        TooltipSheetData(
            id = TermId.EXERCISE_ROLES,
            title = "Ordre & Rôles",
            badge = "Progression",
            summary = "Commence par les exercices polyarticulaires lourds puis termine par les accessoires et isolations."
        ),
        TooltipSheetData(
            id = TermId.AUTO_COUNT,
            title = "Nombre Auto",
            badge = "Calibré",
            summary = "Choisit automatiquement entre 3 et 8 exercices selon la durée et votre objectif."
        ),
        TooltipSheetData(
            id = TermId.ONE_RM,
            title = "1RM Estimé (Epley)",
            badge = "Référence",
            summary = "Estime votre charge maximale sur 1 répétition via Poids × (1 + Reps ÷ 30) et calcule les pourcentages de 50 % à 100 %."
        )
    ).associateBy { it.id }

    private val pt: Map<String, TooltipSheetData> = listOf(
        TooltipSheetData(
            id = TermId.STRENGTH_SPLITS,
            title = "Divisões de Força",
            badge = "Estrutura",
            summary = "Escolha um programa de divisão e o dia do treino. Divisões de vários dias destacam o próximo dia sugerido pelo seu histórico.",
            highlights = listOf(
                "Corpo Inteiro" to "Treina agachamento, dobradiça, empurrar, puxar e core na mesma sessão.",
                "Superiores / Inferiores" to "Alterna treinos de membros superiores e inferiores.",
                "Push / Pull / Pernas" to "Separa empurrar, puxar e pernas em sessões focadas."
            )
        ),
        TooltipSheetData(
            id = TermId.MUSCLE_EMPHASIS,
            title = "Ênfase Muscular Opcional",
            badge = "Foco Extra",
            summary = "Deixe desmarcado para um treino equilibrado ou escolha um músculo compatível com o dia atual para priorizar 2–3 exercícios (ex.: Inferiores + Glúteos)."
        ),
        TooltipSheetData(
            id = TermId.STRENGTH_GOALS,
            title = "Objetivos de Treino",
            badge = "Séries · Reps · Pausa",
            summary = "Define faixas de repetições, descanso e esforço (RPE) de cada exercício.",
            highlights = listOf(
                "Força" to "Cargas altas (3–6 reps) com 2–3 min de descanso para força máxima.",
                "Hipertrofia" to "Cargas moderadas (8–12 reps) com 60–90s de pausa para ganho muscular.",
                "Powerbuilding" to "Híbrido: compostos pesados (4–6 reps) mais volume de hipertrofia (8–15 reps) nos acessórios.",
                "Resistência" to "Cargas leves (15–25 reps) com pausas curtas de 40–60s."
            )
        ),
        TooltipSheetData(
            id = TermId.RPE,
            title = "RPE (Escala de Esforço)",
            badge = "Intensidade 1–10",
            summary = "Mostra o quão difícil uma série deve ser com base nas repetições limpas restantes na reserva.",
            highlights = listOf(
                "RPE 7–7.5" to "Controlado — cerca de 2–3 reps na reserva.",
                "RPE 8–8.5" to "Série forte — cerca de 1–2 reps na reserva.",
                "RPE 9" to "Quase máximo — cerca de 1 rep restante."
            )
        ),
        TooltipSheetData(
            id = TermId.SUPERSETS,
            title = "Bisets de Acessórios",
            badge = "Pares A1 / A2",
            summary = "Agrupa exercícios secundários em pares (A1 + A2) para economizar tempo. O descanso inicia após concluir ambos."
        ),
        TooltipSheetData(
            id = TermId.DIFFICULTY,
            title = "Nível de Dificuldade",
            badge = "Rx · Adaptado · Iniciante",
            summary = "Ajusta volume, complexidade técnica e intensidade automaticamente.",
            highlights = listOf(
                "Rx" to "100% do volume padrão sem substituições.",
                "Adaptado" to "80% do volume com progressões acessíveis.",
                "Iniciante" to "60% do volume e movimentos seguros."
            )
        ),
        TooltipSheetData(
            id = TermId.WOD_FOCUS,
            title = "Foco do WOD",
            badge = "Tendência",
            summary = "Direciona o condicionamento para Cardio, Força, Ginástica ou Core sem sobrecarregar padrões seguidos."
        ),
        TooltipSheetData(
            id = TermId.PART_A,
            title = "Parte A (Força)",
            badge = "Pré-WOD",
            summary = "Levantamento composto opcional antes da Parte B para equilibrar o treino."
        ),
        TooltipSheetData(
            id = TermId.PART_B,
            title = "Parte B (Condicionamento)",
            badge = "Bloco Principal",
            summary = "Seu bloco principal cronometrado em AMRAP, RFT, EMOM, Chipper, Tabata, Escada ou Death By.",
            openGuideFormatsAction = true
        ),
        TooltipSheetData(
            id = TermId.BUY_IN,
            title = "Buy-In (Abertura)",
            badge = "Entrada Única",
            summary = "Exercício único realizado uma vez no início de formatos contínuos (AMRAP, RFT, Chipper, Escada)."
        ),
        TooltipSheetData(
            id = TermId.PARTNER,
            title = "Modo Parceiro",
            badge = "2× Volume · Dividir",
            summary = "Dobra repetições numéricas em formatos contínuos para duas pessoas dividirem o trabalho."
        ),
        TooltipSheetData(
            id = TermId.WARMUP,
            title = "Aquecimento Direcionado",
            badge = "Personalizado",
            summary = "Prepara as articulações e inclui séries progressivas combinando com seus levantamentos."
        ),
        TooltipSheetData(
            id = TermId.INJURIES,
            title = "Filtros de Lesão",
            badge = "Proteção Articular",
            summary = "Remove movimentos agravantes para Ombros, Joelhos ou Costas em todo o treino."
        ),
        TooltipSheetData(
            id = TermId.PATTERNS,
            title = "Padrões de Movimento",
            badge = "6 Categorias",
            summary = "Agachamento, Dobradiça, Empurrar, Puxar, Core e Cardio mantêm o treino equilibrado."
        ),
        TooltipSheetData(
            id = TermId.SKILL,
            title = "Movimento Técnico (Skill)",
            badge = "Alta Técnica",
            summary = "Indica movimento avançado mantido em Rx e substituído automaticamente em Adaptado e Iniciante."
        ),
        TooltipSheetData(
            id = TermId.EXERCISE_ROLES,
            title = "Ordem e Papéis",
            badge = "Fluxo",
            summary = "Começa pelos compostos principais pesados e finaliza com acessórios e isolamentos."
        ),
        TooltipSheetData(
            id = TermId.AUTO_COUNT,
            title = "Exercícios Automáticos",
            badge = "Ajuste de Tempo",
            summary = "Define automaticamente de 3 a 8 exercícios conforme duração e descanso do seu objetivo."
        ),
        TooltipSheetData(
            id = TermId.ONE_RM,
            title = "1RM Estimado (Epley)",
            badge = "Referência",
            summary = "Calcula sua carga máxima de 1 repetição com Peso × (1 + Reps ÷ 30) e gera zonas de 50% a 100%."
        )
    ).associateBy { it.id }
}
