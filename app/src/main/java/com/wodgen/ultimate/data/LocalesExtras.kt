package com.wodgen.ultimate.data

object LocalesExtras {
    private val strengthNames = mapOf(
        "deadlift" to mapOf("en" to "Deadlift", "de" to "Kreuzheben", "es" to "Peso Muerto", "fr" to "Soulevé de Terre", "pt" to "Levantamento Terra"),
        "backSquat" to mapOf("en" to "Back Squat", "de" to "Kniebeuge (hinten)", "es" to "Sentadilla Trasera", "fr" to "Squat Arrière", "pt" to "Agachamento Costas"),
        "frontSquat" to mapOf("en" to "Front Squat", "de" to "Frontkniebeuge", "es" to "Sentadilla Frontal", "fr" to "Squat Avant", "pt" to "Agachamento Frontal"),
        "pushPress" to mapOf("en" to "Push Press", "de" to "Push Press", "es" to "Push Press", "fr" to "Push Press", "pt" to "Push Press"),
        "romanianDeadlift" to mapOf("en" to "Romanian Deadlift", "de" to "Rumänisches Kreuzheben", "es" to "Peso Muerto Rumano", "fr" to "Soulevé de Terre Roumain", "pt" to "Levantamento Terra Romeno"),
        "strictPress" to mapOf("en" to "Strict Press", "de" to "Schulterdrücken", "es" to "Press Estricto", "fr" to "Press Strict", "pt" to "Press Estrito"),
        "benchPress" to mapOf("en" to "Bench Press", "de" to "Bankdrücken", "es" to "Press de Banca", "fr" to "Développé Couché", "pt" to "Supino"),
        "floorPress" to mapOf("en" to "Floor Press", "de" to "Bodendrücken", "es" to "Press de Suelo", "fr" to "Floor Press", "pt" to "Floor Press"),
        "overheadSquat" to mapOf("en" to "Overhead Squat", "de" to "Reißkniebeuge", "es" to "Sentadilla sobre la cabeza", "fr" to "Overhead Squat", "pt" to "Overhead Squat"),
        "gobletSquat" to mapOf("en" to "Goblet Squat", "de" to "Goblet Kniebeuge", "es" to "Sentadilla Goblet", "fr" to "Goblet Squat", "pt" to "Agachamento Goblet"),
        "powerClean" to mapOf("en" to "Power Clean", "de" to "Power Clean", "es" to "Power Clean", "fr" to "Power Clean", "pt" to "Power Clean"),
        "sumoDeadlift" to mapOf("en" to "Sumo Deadlift", "de" to "Sumo-Kreuzheben", "es" to "Peso Muerto Sumo", "fr" to "Soulevé de Terre Sumo", "pt" to "Levantamento Terra Sumô"),
        "gluteBridge" to mapOf("en" to "Glute Bridge", "de" to "Glute Bridge", "es" to "Puente de Glúteos", "fr" to "Pont Fessier", "pt" to "Ponte de Glúteos"),
        "tempoPushup" to mapOf("en" to "Tempo Push-Up", "de" to "Tempo Liegestütz", "es" to "Flexión con Tempo", "fr" to "Pompe Tempo", "pt" to "Flexão com Tempo"),
        "splitSquat" to mapOf("en" to "Split Squat", "de" to "Ausfallschritt-Kniebeuge", "es" to "Sentadilla Dividida", "fr" to "Squat Fendu", "pt" to "Agachamento Dividido"),
        "invertedRow" to mapOf("en" to "Inverted Row", "de" to "Umgekehrtes Rudern", "es" to "Remo Invertido", "fr" to "Tirage Inversé", "pt" to "Remada Invertida"),
        "deadBugHold" to mapOf("en" to "Dead Bug Hold", "de" to "Dead Bug Hold", "es" to "Hold Dead Bug", "fr" to "Gainage Dead Bug", "pt" to "Isometria Dead Bug")
    )

    private val strengthNotes = mapOf(
        "heavyForm" to mapOf("en" to "Heavy, Perfect Form", "de" to "Schwer, Fokus Technik", "es" to "Pesado, Forma Perfecta", "fr" to "Lourd, Forme Parfaite", "pt" to "Pesado, Forma Perfeita"),
        "building" to mapOf("en" to "Building weight", "de" to "Aufbauend", "es" to "Aumentando peso", "fr" to "Montée en charge", "pt" to "Aumentando peso"),
        "uprightTorso" to mapOf("en" to "Focus on upright torso", "de" to "Fokus auf aufrechte Haltung", "es" to "Enfoque en torso erguido", "fr" to "Focus sur buste droit", "pt" to "Foco em tronco ereto"),
        "explosiveHips" to mapOf("en" to "Explosive from the hips", "de" to "Explosiv aus der Hüfte", "es" to "Explosivo desde la cadera", "fr" to "Explosif des hanches", "pt" to "Explosivo dos quadris"),
        "controlledDescent" to mapOf("en" to "Controlled descent", "de" to "Kontrolliert abwärts", "es" to "Descenso controlado", "fr" to "Descente contrôlée", "pt" to "Descida controlada"),
        "tightCore" to mapOf("en" to "Tight core, no legs", "de" to "Rumpf fest, kein Beineinsatz", "es" to "Core apretado, sin piernas", "fr" to "Gainage, sans les jambes", "pt" to "Core firme, sem pernas")
    )

    private val warmupMap = mapOf(
        "cardioEasy" to mapOf("en" to "3 min Cardio (Easy)", "de" to "3 min Cardio (Easy)", "es" to "3 min Cardio (Fácil)", "fr" to "3 min Cardio (Facile)", "pt" to "3 min Cardio (Fácil)"),
        "dynamicCardio" to mapOf("en" to "Dynamic Cardio", "de" to "Dynamisches Cardio", "es" to "Cardio Dinámico", "fr" to "Cardio Dynamique", "pt" to "Cardio Dinâmico"),
        "airSquats" to mapOf("en" to "10 Air Squats", "de" to "10 Kniebeugen", "es" to "10 Sentadillas al aire", "fr" to "10 Air Squats", "pt" to "10 Agachamentos"),
        "hingeWarmup" to mapOf("en" to "10 Glute Bridges + 10 Good Mornings", "de" to "10 Glute Bridges + 10 Good Mornings", "es" to "10 Puentes de glúteo + 10 Buenos días", "fr" to "10 Ponts fessiers + 10 Good Mornings", "pt" to "10 Pontes de glúteo + 10 Bom dia"),
        "pushWarmup" to mapOf("en" to "10 Scap Push-ups + 5 Inchworms", "de" to "10 Scap Push-ups + 5 Inchworms", "es" to "10 Flexiones escapulares + 5 Orugas", "fr" to "10 Pompes scapulaires + 5 Inchworms", "pt" to "10 Flexões escapulares + 5 Minhocas"),
        "pullWarmup" to mapOf("en" to "10 Ring Rows / Scap Pulls", "de" to "10 Ring Rows / Scap Pulls", "es" to "10 Remos en anillas / Dominadas escapulares", "fr" to "10 Tirages anneaux / Scap Pulls", "pt" to "10 Remadas nas argolas / Barras escapulares"),
        "calfRaises" to mapOf("en" to "20 Calf Raises", "de" to "20 Wadenheben", "es" to "20 Elevaciones de pantorrilla", "fr" to "20 Extensions mollets", "pt" to "20 Elevações de panturrilha"),
        "gluteBridgesWarmup" to mapOf("en" to "10 Glute Bridges + 10 Clamshells / side", "de" to "10 Glute Bridges + 10 Clamshells / Seite", "es" to "10 Puentes de glúteo + 10 Almejas / lado", "fr" to "10 Ponts fessiers + 10 Coquillages / côté", "pt" to "10 Pontes de glúteo + 10 Ostras / lado"),
        "hipActivationWarmup" to mapOf("en" to "10 Bird-Dogs + 10 Glute Bridges", "de" to "10 Bird-Dogs + 10 Glute Bridges", "es" to "10 Bird-Dogs + 10 Puentes de glúteo", "fr" to "10 Bird-Dogs + 10 Ponts fessiers", "pt" to "10 Bird-Dogs + 10 Pontes de glúteo"),
        "thoracicMobilityWarmup" to mapOf("en" to "10 Cat-Cow + 10 Thoracic Rotations", "de" to "10 Cat-Cow + 10 Brustwirbel-Rotationen", "es" to "10 Gato-Vaca + 10 Rotaciones torácicas", "fr" to "10 Chat-Vache + 10 Rotations thoraciques", "pt" to "10 Gato-Vaca + 10 Rotações torácicas"),
        "postureWarmup" to mapOf("en" to "10 Dead Bugs + 10 Scapular Squeezes", "de" to "10 Dead Bugs + 10 Schulterblatt-Züge", "es" to "10 Dead Bugs + 10 Contracciones escapulares", "fr" to "10 Dead Bugs + 10 Resserrements scapulaires", "pt" to "10 Dead Bugs + 10 Contrações escapulares"),
        "str_wu_shoulders" to mapOf("en" to "2 × 12 Band Pull-Aparts + Shoulder Circles", "de" to "2 × 12 Band Pull-Aparts + Schulterkreisen", "es" to "2 × 12 Aperturas con banda + Círculos de hombros", "fr" to "2 × 12 Écartés élastique + Cercles d'épaules", "pt" to "2 × 12 Aberturas com elástico + Círculos de ombros"),
        "str_wu_thoracic" to mapOf("en" to "10 Thoracic Openers + 10 Scapular Push-Ups", "de" to "10 Brustwirbel-Öffner + 10 Scapular Push-Ups", "es" to "10 Aperturas torácicas + 10 Flexiones escapulares", "fr" to "10 Ouvertures thoraciques + 10 Pompes scapulaires", "pt" to "10 Aberturas torácicas + 10 Flexões escapulares"),
        "str_wu_hips" to mapOf("en" to "2 × 8 World's Greatest Stretch + 10 Leg Swings / side", "de" to "2 × 8 World's Greatest Stretch + 10 Beinschwünge / Seite", "es" to "2 × 8 Estiramiento completo + 10 Balanceos de pierna / lado", "fr" to "2 × 8 World's Greatest Stretch + 10 Balanciers de jambe / côté", "pt" to "2 × 8 Alongamento dinâmico + 10 Balanços de perna / lado"),
        "str_wu_glutes" to mapOf("en" to "2 × 12 Glute Bridges + 10 Bodyweight Squats", "de" to "2 × 12 Glute Bridges + 10 Kniebeugen ohne Gewicht", "es" to "2 × 12 Puentes de glúteo + 10 Sentadillas sin peso", "fr" to "2 × 12 Ponts fessiers + 10 Squats au poids du corps", "pt" to "2 × 12 Pontes de glúteo + 10 Agachamentos livres"),
        "str_wu_rampup" to mapOf("en" to "2–3 Ramp-Up Sets on Primary Lift (50% × 8, 70% × 5, 85% × 2)", "de" to "2–3 Aufwärmsätze bei der Hauptübung (50% × 8, 70% × 5, 85% × 2)", "es" to "2–3 Series de aproximación en el levantamiento principal (50% × 8, 70% × 5, 85% × 2)", "fr" to "2–3 Séries de montée en charge sur l'exercice principal (50% × 8, 70% × 5, 85% × 2)", "pt" to "2–3 Séries de aquecimento no exercício principal (50% × 8, 70% × 5, 85% × 2)")
    )

    fun strengthName(block: StrengthBlock, lang: String): String {
        val key = block.nameKey ?: return block.name.orEmpty()
        return strengthNames[key]?.get(lang) ?: strengthNames[key]?.get("en") ?: key
    }

    fun strengthNote(block: StrengthBlock, lang: String): String {
        val key = block.noteKey ?: return block.notes.orEmpty()
        return strengthNotes[key]?.get(lang) ?: strengthNotes[key]?.get("en") ?: key
    }

    fun warmupLine(raw: String, lang: String, locale: AppLocale): String {
        val parts = raw.split("|")
        val key = parts[0]
        if (key == "dynamicCardio" && parts.size >= 3) {
            val intensity = when (parts[2]) {
                "Easy" -> locale.easy
                "Moderate" -> locale.moderate
                "Hard" -> locale.hard
                else -> parts[2]
            }
            return "${parts[1]} min Cardio ($intensity)"
        }
        return warmupMap[key]?.get(lang) ?: warmupMap[key]?.get("en") ?: raw
    }
}
