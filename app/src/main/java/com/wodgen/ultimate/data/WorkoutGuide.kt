package com.wodgen.ultimate.data

data class StyleGuideItem(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String,
    val howItWorks: String
)

data class TermGuideItem(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String
)

data class WorkoutGuideContent(
    val styles: List<StyleGuideItem>,
    val randomSummary: String,
    val terms: List<TermGuideItem>
) {
    fun styleById(id: String): StyleGuideItem? = styles.firstOrNull { it.id == id }
}

object WorkoutGuide {
    private val en = WorkoutGuideContent(
        styles = listOf(
            StyleGuideItem(
                id = "AMRAP",
                title = "AMRAP",
                badge = "Fixed Time · Max Rounds",
                summary = "As Many Rounds As Possible within a fixed time cap. Cycle continuously through the listed movements until the clock hits zero.",
                howItWorks = "Work is variable while time is fixed. Longer caps automatically trim per-round reps so you can hold a steady aerobic pace."
            ),
            StyleGuideItem(
                id = "RFT",
                title = "RFT (Rounds For Time)",
                badge = "Fixed Rounds · Race Clock",
                summary = "Complete a fixed number of rounds as fast as possible before the time cap expires.",
                howItWorks = "Total rounds scale to your target duration and movement count. Finish early to log your completion time as your score."
            ),
            StyleGuideItem(
                id = "EMOM",
                title = "EMOM",
                badge = "Every Minute · Built-in Rest",
                summary = "Every Minute on the Minute. Perform the scheduled movement at the top of each minute and rest for whatever time remains.",
                howItWorks = "Movements rotate one per minute across the full duration, with capped reps so you earn recovery before the next beep."
            ),
            StyleGuideItem(
                id = "Chipper",
                title = "Chipper",
                badge = "1 Round · Sequential",
                summary = "A single high-volume sequential pass where you finish all reps of one movement before moving on to the next.",
                howItWorks = "Always 1 round scaled to fit your time cap. Break big sets early so you keep chipping away steadily."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Max · 10s Rest",
                summary = "High-intensity interval training alternating 20 seconds of all-out max reps with 10 seconds of rest.",
                howItWorks = "Duration (4–20 min) sets total intervals at 2 rounds per minute (8 minimum). Every station is Max reps with fast-transition movements."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Ladder",
                badge = "Ascending · Descending · Pyramid",
                summary = "A structured rep scheme (such as 21-15-9 or 2-4-6-8-10) shared across movements to vary pacing and fatigue.",
                howItWorks = "The rep progression adapts to your time cap, movement count, and difficulty. Distance, calorie, and hold movements keep capped prescriptions."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 Every Min · Max 15 Min",
                summary = "Start with 1 rep in minute 1, 2 reps in minute 2, and add 1 rep each minute until you cannot finish within the minute.",
                howItWorks = "Uses 1 scalable movement capped at 15 minutes solo (20 minutes in Partner Edition). Early minutes feel light, then rest vanishes quickly."
            )
        ),
        randomSummary = "Surprise Me picks one of the 7 workout formats automatically (AMRAP, RFT, EMOM, Chipper, Tabata, Ladder, or Death By) tuned to your selected duration and equipment.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Difficulty Scale (Rx / Scaled / Beginner)",
                badge = "Scaling",
                summary = "Rx uses 100% standard volume with no substitutions. Scaled reduces volume to 80%, substitutes high-skill moves, and excludes very-high-intensity movements. Beginner reduces volume to 60% with accessible progressions."
            ),
            TermGuideItem(
                id = "part_a",
                title = "Part A (Strength)",
                badge = "Pre-WOD Lift",
                summary = "An optional heavy compound lift paired to complement Part B. If your conditioning block is squat-heavy, Part A prioritizes a complementary push, pull, or hinge lift."
            ),
            TermGuideItem(
                id = "buy_in",
                title = "Buy-In",
                badge = "One-Time Opener",
                summary = "An optional single movement performed once at the start of continuous-clock formats (AMRAP, RFT, Chipper, Ladder), scaled to fit inside your time cap."
            ),
            TermGuideItem(
                id = "partner",
                title = "Partner Edition",
                badge = "2× Volume · Split Work",
                summary = "Doubles numeric rep targets on continuous-clock workouts (keeping interval windows, distances, and holds realistic) so two athletes can split repetitions."
            ),
            TermGuideItem(
                id = "patterns",
                title = "Movement Patterns",
                badge = "6 Categories",
                summary = "Every exercise belongs to Squat, Hinge, Push, Pull, Core, or Cardio. The generator avoids back-to-back pattern or fatigue-tag clashes to keep workouts balanced."
            ),
            TermGuideItem(
                id = "injuries",
                title = "Injury Filters",
                badge = "Joint Protection",
                summary = "Selecting Shoulders, Knees, or Back excludes movements tagged with aggravating mechanics across both the main WOD and Part A strength."
            ),
            TermGuideItem(
                id = "strength_splits",
                title = "Strength Splits",
                badge = "Strength Mode",
                summary = "Choose Full Body, Upper, Lower, Push, Pull, or Legs. Sessions order lifts from heavy primary compounds down to targeted accessories and isolations."
            ),
            TermGuideItem(
                id = "strength_goals",
                title = "Rep Schemes & RPE",
                badge = "Strength Mode",
                summary = "Strength targets 3–6 reps with 2.5–3 min rest, Hypertrophy targets 8–12 reps, Powerbuilding mixes heavy compounds with hypertrophy accessories, and Endurance targets 15+ reps with short rests."
            ),
            TermGuideItem(
                id = "supersets",
                title = "Accessory Supersets",
                badge = "A1 / A2 Pairing",
                summary = "When enabled, secondary lifts pair into back-to-back stations (A1/A2). Complete both partner sets before the automatic rest countdown begins."
            )
        )
    )

    private val de = WorkoutGuideContent(
        styles = listOf(
            StyleGuideItem(
                id = "AMRAP",
                title = "AMRAP",
                badge = "Feste Zeit · Max Runden",
                summary = "As Many Rounds As Possible: absolviere so viele Runden wie möglich innerhalb des festen Zeitlimits.",
                howItWorks = "Die Zeit steht fest, das Arbeitspensum ist offen. Längere Zeitlimits reduzieren die Wiederholungen pro Runde für konstantes Tempo."
            ),
            StyleGuideItem(
                id = "RFT",
                title = "RFT (Runden auf Zeit)",
                badge = "Feste Runden · Gegen die Uhr",
                summary = "Absolviere eine festgelegte Anzahl Runden so schnell wie möglich vor Ablauf des Zeitlimits.",
                howItWorks = "Die Rundenzahl skaliert automatisch mit Dauer und Übungsanzahl. Bist du früher fertig, ist deine Endzeit dein Score."
            ),
            StyleGuideItem(
                id = "EMOM",
                title = "EMOM",
                badge = "Jede Minute · Eingebaute Pause",
                summary = "Every Minute on the Minute: starte zu jeder vollen Minute die aktuelle Übung und nutze die Restzeit als Pause.",
                howItWorks = "Die Übungen wechseln im Minutentakt über die Gesamtdauer. Begrenzte Wiederholungen sichern dir kurze Erholung vor jedem Signal."
            ),
            StyleGuideItem(
                id = "Chipper",
                title = "Chipper",
                badge = "1 Runde · Sequenziell",
                summary = "Ein einzelner Durchlauf mit hohen Wiederholungszahlen, den du Übung für Übung vollständig abarbeitest.",
                howItWorks = "Immer 1 Runde, passend zum Zeitlimit skaliert. Teile große Sätze frühzeitig klug auf."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Max · 10s Pause",
                summary = "Hochintensives Intervalltraining im Wechsel aus 20 Sekunden maximalen Wiederholungen und 10 Sekunden Pause.",
                howItWorks = "Die Dauer (4–20 Min) bestimmt die Intervalle mit 2 Runden pro Minute (mindestens 8). Jede Station läuft auf Max Reps."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Leiter (Ladder)",
                badge = "Aufsteigend · Absteigend · Pyramide",
                summary = "Ein gemeinsames Wiederholungsschema (z. B. 21-15-9 oder 2-4-6-8-10), das Tempo und Ermüdung gezielt steuert.",
                howItWorks = "Die Progression passt sich Zeitlimit, Übungsanzahl und Level an. Distanz-, Kalorien- und Halteübungen behalten begrenzte Vorgaben."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 pro Min · Max 15 Min",
                summary = "Starte mit 1 Wiederholung in Minute 1, 2 in Minute 2 und steigere jede Minute um +1, bis du das Ziel nicht mehr schaffst.",
                howItWorks = "Nutzt 1 skalierbare Übung bis maximal 15 Minuten solo (20 Min im Partner-Modus). Die Pause schrumpft rasant zum Sprint."
            )
        ),
        randomSummary = "Zufällig wählt automatisch eines der 7 Workout-Formate (AMRAP, RFT, EMOM, Chipper, Tabata, Leiter oder Death By), passend zu Dauer und Ausrüstung.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Level (Rx / Scaled / Anfänger)",
                badge = "Skalierung",
                summary = "Rx nutzt 100 % Standardvolumen ohne Ersatzübungen. Scaled reduziert auf 80 %, tauscht anspruchsvolle Skills und schließt extrem intensive Übungen aus. Anfänger senkt auf 60 % mit zugänglichen Alternativen."
            ),
            TermGuideItem(
                id = "part_a",
                title = "Teil A (Kraft)",
                badge = "Kraftblock vorab",
                summary = "Optionale schwere Grundübung vor Teil B, gezielt komplementär gewählt – etwa Drücken oder Hüftbeuge vor einem beinlastigen Metcon."
            ),
            TermGuideItem(
                id = "buy_in",
                title = "Buy-In",
                badge = "Einmaliger Auftakt",
                summary = "Optionale Einzelübung einmalig zu Beginn von AMRAP, RFT, Chipper oder Leiter, passend zum Zeitlimit skaliert."
            ),
            TermGuideItem(
                id = "partner",
                title = "Partner-Edition",
                badge = "2× Volumen · Aufteilen",
                summary = "Verdoppelt numerische Wiederholungsziele bei fortlaufenden Formaten (Intervallfenster, Distanzen und Zeiten bleiben realistisch), um die Arbeit zu zweit zu teilen."
            ),
            TermGuideItem(
                id = "patterns",
                title = "Bewegungsmuster",
                badge = "6 Kategorien",
                summary = "Jede Übung gehört zu Kniebeuge, Hüftbeuge, Drücken, Ziehen, Core oder Cardio. Der Generator vermeidet direkte Überlastungen gleicher Muster hintereinander."
            ),
            TermGuideItem(
                id = "injuries",
                title = "Verletzungsfilter",
                badge = "Gelenkschutz",
                summary = "Die Wahl von Schultern, Knien oder Rücken blendet belastende Bewegungen sowohl im Haupt-WOD als auch im Kraftteil aus."
            ),
            TermGuideItem(
                id = "strength_splits",
                title = "Kraft-Splits",
                badge = "Kraft-Modus",
                summary = "Wähle Ganzkörper, Oberkörper, Unterkörper, Push, Pull oder Beine. Übungen starten mit schweren Grundübungen und schließen mit gezielter Isolation ab."
            ),
            TermGuideItem(
                id = "strength_goals",
                title = "Wiederholungsbereiche & RPE",
                badge = "Kraft-Modus",
                summary = "Kraft zielt auf 3–6 Wdh mit langen Pausen, Hypertrophie auf 8–12 Wdh, Powerbuilding kombiniert beides und Kraftausdauer nutzt 15+ Wdh mit kurzen Pausen."
            ),
            TermGuideItem(
                id = "supersets",
                title = "Supersätze (A1 / A2)",
                badge = "Zeitsparend",
                summary = "Wenn aktiv, werden Assistenzübungen paarweise gekoppelt. Der automatische Pausentimer startet erst nach Abschluss beider Partner-Sätze."
            )
        )
    )

    private val es = WorkoutGuideContent(
        styles = listOf(
            StyleGuideItem(
                id = "AMRAP",
                title = "AMRAP",
                badge = "Tiempo Fijo · Máx Rondas",
                summary = "Tantas Rondas Como Sea Posible dentro de un límite de tiempo fijo. Recorre los ejercicios sin parar hasta que el reloj llegue a cero.",
                howItWorks = "El tiempo es fijo y el trabajo variable. En sesiones largas se ajustan las repeticiones por ronda para sostener un ritmo constante."
            ),
            StyleGuideItem(
                id = "RFT",
                title = "RFT (Rondas por Tiempo)",
                badge = "Rondas Fijas · Contra Reloj",
                summary = "Completa un número fijo de rondas lo más rápido posible antes de alcanzar el límite de tiempo.",
                howItWorks = "Las rondas se adaptan a tu duración y cantidad de ejercicios. Terminar antes te permite registrar tu tiempo final como marca."
            ),
            StyleGuideItem(
                id = "EMOM",
                title = "EMOM",
                badge = "Cada Minuto · Descanso Integrado",
                summary = "Every Minute on the Minute: realiza el ejercicio asignado al iniciar cada minuto y descansa el tiempo sobrante.",
                howItWorks = "Los movimientos rotan uno por minuto durante toda la sesión, con repeticiones acotadas para darte recuperación entre avisos."
            ),
            StyleGuideItem(
                id = "Chipper",
                title = "Chipper",
                badge = "1 Ronda · Secuencial",
                summary = "Una sola pasada de alto volumen donde terminas todas las repeticiones de un movimiento antes de pasar al siguiente.",
                howItWorks = "Siempre 1 ronda ajustada a tu límite de tiempo. Divide las series largas desde el inicio para mantener el ritmo."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Máx · 10s Descanso",
                summary = "Entrenamiento interválico alternando 20 segundos de máximas repeticiones con 10 segundos de pausa.",
                howItWorks = "La duración (4–20 min) define el total a razón de 2 intervalos por minuto (mínimo 8). Cada estación es a máximas repeticiones."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Escalera (Ladder)",
                badge = "Ascendente · Descendente · Pirámide",
                summary = "Esquema progresivo de repeticiones (como 21-15-9 o 2-4-6-8-10) compartido entre ejercicios para modular fatiga y ritmo.",
                howItWorks = "El esquema se adapta al tiempo, número de ejercicios y nivel. Distancias, calorías y tiempos mantienen prescripciones acotadas."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 Cada Min · Máx 15 Min",
                summary = "Empieza con 1 repetición en el minuto 1, 2 en el minuto 2 y suma 1 cada minuto hasta no poder completarlo a tiempo.",
                howItWorks = "Usa 1 movimiento escalable con tope de 15 minutos solo (20 min en Modo Pareja). Comienza suave y acaba en sprint."
            )
        ),
        randomSummary = "Sorpréndeme elige automáticamente uno de los 7 formatos (AMRAP, RFT, EMOM, Chipper, Tabata, Escalera o Death By) adaptado a tu tiempo y equipo.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Nivel (Rx / Escalado / Principiante)",
                badge = "Escalado",
                summary = "Rx usa 100 % del volumen sin cambios. Escalado reduce al 80 %, sustituye habilidades complejas y excluye movimientos muy intensos. Principiante reduce al 60 % con progresiones accesibles."
            ),
            TermGuideItem(
                id = "part_a",
                title = "Parte A (Fuerza)",
                badge = "Levantamiento Previo",
                summary = "Levantamiento compuesto opcional emparejado para complementar la Parte B y equilibrar los patrones musculares."
            ),
            TermGuideItem(
                id = "buy_in",
                title = "Buy-In",
                badge = "Apertura Única",
                summary = "Un solo ejercicio opcional realizado una vez al empezar formatos continuos (AMRAP, RFT, Chipper, Escalera), ajustado al límite de tiempo."
            ),
            TermGuideItem(
                id = "partner",
                title = "Modo Pareja",
                badge = "2× Volumen · Repartir",
                summary = "Duplica las repeticiones numéricas en formatos continuos (sin sobrecargar intervalos, distancias ni tiempos) para dividir el trabajo entre dos."
            ),
            TermGuideItem(
                id = "patterns",
                title = "Patrones de Movimiento",
                badge = "6 Categorías",
                summary = "Cada ejercicio pertenece a Sentadilla, Bisagra, Empuje, Tirón, Core o Cardio. El generador evita solapamientos seguidos para mantener el equilibrio."
            ),
            TermGuideItem(
                id = "injuries",
                title = "Filtros de Lesiones",
                badge = "Protección Articular",
                summary = "Activar Hombros, Rodillas o Espalda excluye ejercicios que sobrecargan esas zonas tanto en el WOD como en la Parte A."
            ),
            TermGuideItem(
                id = "strength_splits",
                title = "Divisiones de Fuerza",
                badge = "Modo Fuerza",
                summary = "Elige Cuerpo Completo, Tren Superior, Tren Inferior, Empuje, Tirón o Piernas. Las sesiones ordenan los compuestos pesados antes que accesorios y aislamientos."
            ),
            TermGuideItem(
                id = "strength_goals",
                title = "Rangos y RPE",
                badge = "Modo Fuerza",
                summary = "Fuerza usa 3–6 reps con descansos largos, Hipertrofia 8–12 reps, Powerbuilding combina ambos y Resistencia trabaja 15+ reps con pausas cortas."
            ),
            TermGuideItem(
                id = "supersets",
                title = "Superseries (A1 / A2)",
                badge = "Ahorro de Tiempo",
                summary = "Al activarse, empareja ejercicios accesorios consecutivos. El descanso automático comienza al completar la serie de ambos ejercicios."
            )
        )
    )

    private val fr = WorkoutGuideContent(
        styles = listOf(
            StyleGuideItem(
                id = "AMRAP",
                title = "AMRAP",
                badge = "Temps Fixe · Max Tours",
                summary = "As Many Rounds As Possible : enchaînez un maximum de tours dans le temps imparti jusqu'au coup de sifflet final.",
                howItWorks = "Le temps est fixe et le travail libre. Sur les formats longs, les répétitions par tour sont ajustées pour tenir un rythme soutenu."
            ),
            StyleGuideItem(
                id = "RFT",
                title = "RFT (Tours au Temps)",
                badge = "Tours Fixes · Contre la Montre",
                summary = "Terminez un nombre défini de tours aussi vite que possible avant la fin du temps limite.",
                howItWorks = "Le nombre de tours s'adapte à la durée et au nombre de mouvements. Finissez avant le cap pour enregistrer votre chrono."
            ),
            StyleGuideItem(
                id = "EMOM",
                title = "EMOM",
                badge = "Chaque Minute · Repos Intégré",
                summary = "Every Minute on the Minute : démarrez le mouvement prévu au début de chaque minute et récupérez le temps restant.",
                howItWorks = "Les mouvements alternent chaque minute sur toute la durée, avec un volume plafonné pour garantir une récupération."
            ),
            StyleGuideItem(
                id = "Chipper",
                title = "Chipper",
                badge = "1 Tour · Séquentiel",
                summary = "Un seul passage à fort volume où vous terminez toutes les répétitions d'un exercice avant de passer au suivant.",
                howItWorks = "Toujours 1 tour ajusté à votre temps limite. Fractionnez tôt les grosses séries pour garder un rythme régulier."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Max · 10s Repos",
                summary = "Fractionné haute intensité alternant 20 secondes de répétitions maximales et 10 secondes de récupération.",
                howItWorks = "La durée (4–20 min) fixe 2 intervalles par minute (8 minimum). Chaque station se fait en Max reps."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Pyramide / Échelle (Ladder)",
                badge = "Croissant · Décroissant · Pyramide",
                summary = "Un schéma progressif (comme 21-15-9 ou 2-4-6-8-10) partagé entre mouvements pour varier l'allure et la fatigue.",
                howItWorks = "La progression s'adapte à la durée, au nombre d'exercices et au niveau. Distances, calories et gainages restent plafonnés."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 / Min · Max 15 Min",
                summary = "Commencez à 1 répétition à la minute 1, 2 à la minute 2 et ajoutez +1 chaque minute jusqu'à ne plus pouvoir finir dans la minute.",
                howItWorks = "Utilise 1 mouvement évolutif plafonné à 15 minutes en solo (20 min en Mode Partenaire). Les débuts sont faciles avant un final intense."
            )
        ),
        randomSummary = "Surprends-moi sélectionne automatiquement l'un des 7 formats (AMRAP, RFT, EMOM, Chipper, Tabata, Pyramide ou Death By) selon votre temps et équipement.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Niveau (Rx / Adapté / Débutant)",
                badge = "Adaptation",
                summary = "Rx applique 100 % du volume sans substitution. Adapté réduit à 80 %, remplace les mouvements techniques et retire les exercices très intenses. Débutant réduit à 60 % avec des progressions accessibles."
            ),
            TermGuideItem(
                id = "part_a",
                title = "Partie A (Force)",
                badge = "Force Pré-WOD",
                summary = "Un mouvement de force optionnel choisi en complément de la Partie B afin d'équilibrer la séance."
            ),
            TermGuideItem(
                id = "buy_in",
                title = "Buy-In",
                badge = "Entrée Unique",
                summary = "Un exercice optionnel effectué une seule fois au début des formats continus (AMRAP, RFT, Chipper, Échelle), calibré pour le temps limite."
            ),
            TermGuideItem(
                id = "partner",
                title = "Mode Partenaire",
                badge = "Volume ×2 · Partage",
                summary = "Double les répétitions numériques des formats continus (sans surcharger intervalles, distances ni maintiens) pour partager la charge à deux."
            ),
            TermGuideItem(
                id = "patterns",
                title = "Schémas Moteurs",
                badge = "6 Catégories",
                summary = "Chaque exercice appartient à Squat, Charnière, Poussée, Tirage, Gainage ou Cardio. Le générateur évite les enchaînements redondants."
            ),
            TermGuideItem(
                id = "injuries",
                title = "Filtres Blessures",
                badge = "Protection Articulaire",
                summary = "Sélectionner Épaules, Genoux ou Dos écarte les mouvements contraignants dans le WOD principal comme dans la Partie A."
            ),
            TermGuideItem(
                id = "strength_splits",
                title = "Splits de Force",
                badge = "Mode Force",
                summary = "Choisissez Full Body, Haut, Bas, Push, Pull ou Jambes. Les exercices commencent par les polyarticulaires lourds puis les isolations."
            ),
            TermGuideItem(
                id = "strength_goals",
                title = "Schémas & RPE",
                badge = "Mode Force",
                summary = "Force vise 3–6 reps avec repos longs, Hypertrophie 8–12 reps, Powerbuilding combine les deux et Endurance 15+ reps avec repos courts."
            ),
            TermGuideItem(
                id = "supersets",
                title = "Supersets (A1 / A2)",
                badge = "Gain de Temps",
                summary = "Associe les exercices secondaires par paires. Le compte à rebours de repos démarre après avoir validé la série des deux exercices."
            )
        )
    )

    private val pt = WorkoutGuideContent(
        styles = listOf(
            StyleGuideItem(
                id = "AMRAP",
                title = "AMRAP",
                badge = "Tempo Fixo · Máx Rodadas",
                summary = "As Many Rounds As Possible: complete o maior número possível de rodadas dentro do limite de tempo definido.",
                howItWorks = "O tempo é fixo e o trabalho variável. Sessões mais longas ajustam as repetições por rodada para manter ritmo constante."
            ),
            StyleGuideItem(
                id = "RFT",
                title = "RFT (Rodadas por Tempo)",
                badge = "Rodadas Fixas · Contra o Relógio",
                summary = "Complete um número fixo de rodadas o mais rápido possível antes do fim do tempo limite.",
                howItWorks = "As rodadas escalam conforme a duração e quantidade de movimentos. Termine antes do limite para registrar seu tempo."
            ),
            StyleGuideItem(
                id = "EMOM",
                title = "EMOM",
                badge = "Todo Minuto · Pausa Embutida",
                summary = "Every Minute on the Minute: execute o movimento indicado no início de cada minuto e descanse no tempo restante.",
                howItWorks = "Os movimentos alternam a cada minuto ao longo da sessão, com repetições limitadas para garantir breve recuperação."
            ),
            StyleGuideItem(
                id = "Chipper",
                title = "Chipper",
                badge = "1 Rodada · Sequencial",
                summary = "Uma única passagem de alto volume onde você conclui todas as repetições de um exercício antes de passar ao próximo.",
                howItWorks = "Sempre 1 rodada ajustada ao limite de tempo. Quebre séries grandes cedo para manter o ritmo."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Máx · 10s Descanso",
                summary = "Treino intervalado alternando 20 segundos de repetições máximas com 10 segundos de pausa.",
                howItWorks = "A duração (4–20 min) define os intervalos em 2 por minuto (mínimo 8). Cada estação é de repetições máximas."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Escada (Ladder)",
                badge = "Crescente · Decrescente · Pirâmide",
                summary = "Esquema progressivo de repetições (como 21-15-9 ou 2-4-6-8-10) compartilhado entre exercícios para variar fadiga e ritmo.",
                howItWorks = "A progressão se adapta ao tempo, quantidade de movimentos e nível. Distâncias, calorias e tempos mantêm prescrições limitadas."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 por Min · Máx 15 Min",
                summary = "Comece com 1 repetição no minuto 1, 2 no minuto 2 e some 1 a cada minuto até não conseguir concluir dentro do minuto.",
                howItWorks = "Usa 1 exercício escalável com limite de 15 minutos solo (20 min no Modo Parceiro). Começa leve e vira sprint rapidamente."
            )
        ),
        randomSummary = "Surpreenda-me escolhe automaticamente um dos 7 formatos (AMRAP, RFT, EMOM, Chipper, Tabata, Escada ou Death By) ajustado ao seu tempo e equipamento.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Nível (Rx / Adaptado / Iniciante)",
                badge = "Escala",
                summary = "Rx usa 100% do volume padrão sem substituições. Adaptado reduz para 80%, troca habilidades avançadas e remove movimentos de altíssima intensidade. Iniciante reduz para 60% com progressões acessíveis."
            ),
            TermGuideItem(
                id = "part_a",
                title = "Parte A (Força)",
                badge = "Força Pré-WOD",
                summary = "Levantamento composto opcional pareado para complementar a Parte B e equilibrar os padrões de movimento."
            ),
            TermGuideItem(
                id = "buy_in",
                title = "Buy-In",
                badge = "Abertura Única",
                summary = "Exercício opcional único realizado uma vez no início de formatos contínuos (AMRAP, RFT, Chipper, Escada), ajustado ao limite de tempo."
            ),
            TermGuideItem(
                id = "partner",
                title = "Modo Parceiro",
                badge = "2× Volume · Dividir",
                summary = "Dobra metas numéricas em formatos contínuos (sem sobrecarregar intervalos, distâncias ou tempos) para dois atletas dividirem o trabalho."
            ),
            TermGuideItem(
                id = "patterns",
                title = "Padrões de Movimento",
                badge = "6 Categorias",
                summary = "Cada exercício pertence a Agachamento, Dobradiça, Empurrar, Puxar, Core ou Cardio. O gerador evita repetições seguidas para manter equilíbrio."
            ),
            TermGuideItem(
                id = "injuries",
                title = "Filtros de Lesão",
                badge = "Proteção Articular",
                summary = "Selecionar Ombros, Joelhos ou Costas remove movimentos agravantes tanto no WOD principal quanto na Parte A."
            ),
            TermGuideItem(
                id = "strength_splits",
                title = "Divisões de Força",
                badge = "Modo Força",
                summary = "Escolha Corpo Inteiro, Superiores, Inferiores, Push, Pull ou Pernas. Os treinos ordenam compostos pesados antes dos acessórios e isolamentos."
            ),
            TermGuideItem(
                id = "strength_goals",
                title = "Faixas e RPE",
                badge = "Modo Força",
                summary = "Força foca 3–6 reps com descansos longos, Hipertrofia 8–12 reps, Powerbuilding mistura ambos e Resistência usa 15+ reps com pausas curtas."
            ),
            TermGuideItem(
                id = "supersets",
                title = "Bisets (A1 / A2)",
                badge = "Agilidade",
                summary = "Agrupa exercícios acessórios em pares consecutivos. O descanso automático começa após concluir a série de ambos os exercícios."
            )
        )
    )

    fun get(lang: String): WorkoutGuideContent = when (lang) {
        "de" -> de
        "es" -> es
        "fr" -> fr
        "pt" -> pt
        else -> en
    }
}
