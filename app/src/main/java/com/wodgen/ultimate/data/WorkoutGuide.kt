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
                badge = "High Reps · Sequential",
                summary = "A high-volume list where you finish all reps of one movement before moving on to the next.",
                howItWorks = "1 round under 30 min, 2 rounds for 30–44 min, and 3 rounds at 45+ min. Break big sets early so you keep chipping away."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Work · 10s Rest",
                summary = "High-intensity interval training alternating 20 seconds of all-out effort with 10 seconds of rest.",
                howItWorks = "Duration (4–20 min) sets total intervals at 2 rounds per minute (8 intervals minimum). Movements rotate every work interval."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Ladder",
                badge = "Ascending · Descending · Pyramid",
                summary = "A structured rep scheme (such as 21-15-9 or 2-4-6-8-10) shared across movements to vary pacing and fatigue.",
                howItWorks = "The rep progression matches your duration bucket. Distance, calorie, and fixed-effort movements keep their base prescription."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 Every Min · Max 20 Min",
                summary = "Start with 1 rep in minute 1, 2 reps in minute 2, and add 1 rep each minute until you cannot finish within the minute.",
                howItWorks = "Uses 1–2 scalable movements capped at 20 minutes. Early minutes feel light, then rest shrinks quickly into a sprint finish."
            )
        ),
        randomSummary = "Surprise Me picks one of the 7 workout formats automatically (AMRAP, RFT, EMOM, Chipper, Tabata, Ladder, or Death By) tuned to your selected duration and equipment.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Difficulty Scale (Rx / Scaled / Beginner)",
                badge = "Scaling",
                summary = "Rx uses 100% standard volume with no substitutions. Scaled keeps standard volume while swapping high-skill moves for accessible progressions. Beginner reduces numeric reps to 60%, applies skill substitutions, and excludes very-high-intensity moves."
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
                summary = "An optional single movement performed once at the start of Part B before main rounds begin, chosen to oppose your workout focus and spike heart rate early."
            ),
            TermGuideItem(
                id = "partner",
                title = "Partner Edition",
                badge = "2× Volume · Split Work",
                summary = "Doubles numeric rep targets (keeping distance and time prescriptions unchanged) so two athletes can split repetitions as desired."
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
                badge = "Hohe Reps · Sequenziell",
                summary = "Eine lange Liste mit hohen Wiederholungszahlen, die du Übung für Übung vollständig abarbeitest.",
                howItWorks = "1 Runde unter 30 Min, 2 Runden bei 30–44 Min und 3 Runden ab 45 Min. Teile große Sätze frühzeitig klug auf."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Arbeit · 10s Pause",
                summary = "Hochintensives Intervalltraining im Wechsel aus 20 Sekunden maximaler Belastung und 10 Sekunden Pause.",
                howItWorks = "Die Dauer (4–20 Min) bestimmt die Intervalle mit 2 Runden pro Minute (mindestens 8). Die Übungen rotieren von Intervall zu Intervall."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Leiter (Ladder)",
                badge = "Aufsteigend · Absteigend · Pyramide",
                summary = "Ein gemeinsames Wiederholungsschema (z. B. 21-15-9 oder 2-4-6-8-10), das Tempo und Ermüdung gezielt steuert.",
                howItWorks = "Die Progression richtet sich nach deiner Trainingsdauer. Distanz-, Kalorien- und Zeitübungen behalten ihre feste Vorgabe."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 pro Min · Max 20 Min",
                summary = "Starte mit 1 Wiederholung in Minute 1, 2 in Minute 2 und steigere jede Minute um +1, bis du das Ziel nicht mehr schaffst.",
                howItWorks = "Nutzt 1–2 skalierbare Übungen bis maximal 20 Minuten. Der Start wirkt locker, doch die Pause schrumpft rasant zum Sprint."
            )
        ),
        randomSummary = "Zufällig wählt automatisch eines der 7 Workout-Formate (AMRAP, RFT, EMOM, Chipper, Tabata, Leiter oder Death By), passend zu Dauer und Ausrüstung.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Level (Rx / Scaled / Anfänger)",
                badge = "Skalierung",
                summary = "Rx nutzt 100 % Standardvolumen ohne Ersatzübungen. Scaled behält das Volumen, tauscht aber anspruchsvolle Skills. Anfänger senkt Wiederholungen auf 60 %, tauscht Skills und schließt extrem intensive Übungen aus."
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
                summary = "Optionale Einzelübung einmalig zu Beginn von Teil B vor den eigentlichen Runden, um den Puls direkt hochzufahren."
            ),
            TermGuideItem(
                id = "partner",
                title = "Partner-Edition",
                badge = "2× Volumen · Aufteilen",
                summary = "Verdoppelt numerische Wiederholungsziele (Distanzen und Zeiten bleiben gleich), sodass sich zwei Athleten die Arbeit frei teilen können."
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
                badge = "Altas Reps · Secuencial",
                summary = "Lista de alto volumen donde terminas todas las repeticiones de un movimiento antes de pasar al siguiente.",
                howItWorks = "1 ronda bajo 30 min, 2 rondas en 30–44 min y 3 rondas desde 45 min. Divide las series largas desde el inicio para no fatigarte."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Trabajo · 10s Descanso",
                summary = "Entrenamiento interválico de alta intensidad alternando 20 segundos de esfuerzo máximo con 10 segundos de pausa.",
                howItWorks = "La duración (4–20 min) define el total a razón de 2 intervalos por minuto (mínimo 8). Los ejercicios rotan en cada bloque."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Escalera (Ladder)",
                badge = "Ascendente · Descendente · Pirámide",
                summary = "Esquema progresivo de repeticiones (como 21-15-9 o 2-4-6-8-10) compartido entre ejercicios para modular fatiga y ritmo.",
                howItWorks = "El esquema se ajusta a tu duración. Distancias, calorías y tiempos fijos conservan su prescripción base."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 Cada Min · Máx 20 Min",
                summary = "Empieza con 1 repetición en el minuto 1, 2 en el minuto 2 y suma 1 cada minuto hasta no poder completarlo a tiempo.",
                howItWorks = "Usa 1–2 movimientos escalables con tope de 20 minutos. Comienza suave y se convierte rápidamente en un sprint al límite."
            )
        ),
        randomSummary = "Sorpréndeme elige automáticamente uno de los 7 formatos (AMRAP, RFT, EMOM, Chipper, Tabata, Escalera o Death By) adaptado a tu tiempo y equipo.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Nivel (Rx / Escalado / Principiante)",
                badge = "Escalado",
                summary = "Rx usa 100 % del volumen sin cambios. Escalado mantiene el volumen sustituyendo habilidades complejas. Principiante reduce repeticiones al 60 %, sustituye habilidades y excluye movimientos muy intensos."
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
                summary = "Un solo ejercicio opcional realizado una vez al empezar la Parte B antes de las rondas principales."
            ),
            TermGuideItem(
                id = "partner",
                title = "Modo Pareja",
                badge = "2× Volumen · Repartir",
                summary = "Duplica las repeticiones numéricas (sin alterar distancias ni tiempos) para dividir el trabajo entre dos atletas."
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
                badge = "Grand Volume · Séquentiel",
                summary = "Un enchaînement à fort volume où vous terminez toutes les répétitions d'un exercice avant de passer au suivant.",
                howItWorks = "1 tour sous 30 min, 2 tours pour 30–44 min et 3 tours dès 45 min. Fractionnez tôt les grosses séries pour avancer régulièrement."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Effort · 10s Repos",
                summary = "Fractionné haute intensité alternant 20 secondes d'effort maximal et 10 secondes de récupération.",
                howItWorks = "La durée (4–20 min) fixe le nombre total à 2 intervalles par minute (8 minimum). Les exercices tournent à chaque intervalle."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Pyramide / Échelle (Ladder)",
                badge = "Croissant · Décroissant · Pyramide",
                summary = "Un schéma progressif (comme 21-15-9 ou 2-4-6-8-10) partagé entre mouvements pour varier l'allure et la fatigue.",
                howItWorks = "La progression suit votre durée cible. Les distances, calories et maintiens conservent leur prescription fixe."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 / Min · Max 20 Min",
                summary = "Commencez à 1 répétition à la minute 1, 2 à la minute 2 et ajoutez +1 chaque minute jusqu'à ne plus pouvoir finir dans la minute.",
                howItWorks = "Utilise 1–2 mouvements évolutifs plafonnés à 20 minutes. Les débuts sont faciles avant un final intense au sprint."
            )
        ),
        randomSummary = "Surprends-moi sélectionne automatiquement l'un des 7 formats (AMRAP, RFT, EMOM, Chipper, Tabata, Pyramide ou Death By) selon votre temps et équipement.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Niveau (Rx / Adapté / Débutant)",
                badge = "Adaptation",
                summary = "Rx applique 100 % du volume sans substitution. Adapté garde le volume en remplaçant les mouvements très techniques. Débutant réduit les répétitions à 60 %, substitue les skills et retire les exercices très intenses."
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
                summary = "Un exercice optionnel effectué une seule fois au tout début de la Partie B avant d'attaquer les tours principaux."
            ),
            TermGuideItem(
                id = "partner",
                title = "Mode Partenaire",
                badge = "Volume ×2 · Partage",
                summary = "Double les répétitions numériques (sans changer distances ni durées) pour partager la charge à deux."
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
                badge = "Alto Volume · Sequencial",
                summary = "Sequência de alto volume onde você conclui todas as repetições de um exercício antes de passar ao próximo.",
                howItWorks = "1 rodada abaixo de 30 min, 2 rodadas em 30–44 min e 3 rodadas a partir de 45 min. Quebre séries grandes cedo."
            ),
            StyleGuideItem(
                id = "Tabata",
                title = "Tabata",
                badge = "20s Trabalho · 10s Descanso",
                summary = "Treino intervalado de alta intensidade alternando 20 segundos de esforço máximo com 10 segundos de pausa.",
                howItWorks = "A duração (4–20 min) define os intervalos em 2 por minuto (mínimo 8). Os movimentos alternam a cada bloco."
            ),
            StyleGuideItem(
                id = "Ladder",
                title = "Escada (Ladder)",
                badge = "Crescente · Decrescente · Pirâmide",
                summary = "Esquema progressivo de repetições (como 21-15-9 ou 2-4-6-8-10) compartilhado entre exercícios para variar fadiga e ritmo.",
                howItWorks = "A progressão acompanha sua faixa de duração. Distâncias, calorias e tempos fixos mantêm a prescrição base."
            ),
            StyleGuideItem(
                id = "Death By",
                title = "Death By",
                badge = "1 + 1 por Min · Máx 20 Min",
                summary = "Comece com 1 repetição no minuto 1, 2 no minuto 2 e some 1 a cada minuto até não conseguir concluir dentro do minuto.",
                howItWorks = "Usa 1–2 exercícios escaláveis com limite de 20 minutos. Começa leve e evolui rapidamente para um sprint final."
            )
        ),
        randomSummary = "Surpreenda-me escolhe automaticamente um dos 7 formatos (AMRAP, RFT, EMOM, Chipper, Tabata, Escada ou Death By) ajustado ao seu tempo e equipamento.",
        terms = listOf(
            TermGuideItem(
                id = "difficulty",
                title = "Nível (Rx / Adaptado / Iniciante)",
                badge = "Escala",
                summary = "Rx usa 100% do volume padrão sem substituições. Adaptado mantém o volume trocando habilidades avançadas. Iniciante reduz repetições para 60%, substitui habilidades e remove movimentos de altíssima intensidade."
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
                summary = "Exercício opcional único realizado uma vez no início da Parte B antes das rodadas principais."
            ),
            TermGuideItem(
                id = "partner",
                title = "Modo Parceiro",
                badge = "2× Volume · Dividir",
                summary = "Dobra metas numéricas de repetições (sem alterar distâncias ou tempos) para dois atletas dividirem o trabalho."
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
