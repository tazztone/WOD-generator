# Architecture

Technical reference for **WOD Gen** (native Android Kotlin + Jetpack Compose, package `com.wodgen.ultimate`). Domain vocabulary lives in [GLOSSARY.md](GLOSSARY.md); dependency versions live in [gradle/libs.versions.toml](gradle/libs.versions.toml).

## System Overview

```mermaid
flowchart LR
    UI["MainActivity + Compose UI"] --> VM["WodViewModel (WodUiState)"]
    VM --> Engine["engine/ (pure Kotlin)"]
    VM --> Storage["storage/WodStorage (SharedPreferences + SAF)"]
    VM --> Audio["audio/AudioCoach (AudioTrack, TTS, Vibrator)"]
    VM --> Repo["data/ExerciseRepository"]
    Repo --> Assets["assets/exercises.json + injuries.json"]
```

## Package & Data Map

| Path | Responsibility |
|---|---|
| `app/src/main/java/com/wodgen/ultimate/MainActivity.kt` | Edge-to-edge host, top/bottom nav shell, screen dispatch, `onStop()` timer checkpoint flush |
| `ui/WodViewModel.kt` | Single UI state holder (`WodUiState`), 100 ms timer loop, event dispatch to `AudioCoach`, storage coordination |
| `ui/screens/` | `ConfigScreen`, `PreviewScreen`, `ActiveTimerScreen`, `HistoryScreen`, `OneRepMaxScreen` |
| `ui/components/` | `WodComponents`, `PreferencesSheet` |
| `ui/theme/Theme.kt` | `WodColors` (`#090B0E` canvas, `#D2FF3A` volt, `#38BDF8` rest, `#FBBF24` amber, `#FF5B5B` coral) + typography |
| `engine/` | Pure Kotlin logic: `WorkoutGenerator`, `Pipeline`, `ScalingEngine`, `Strategies`, `FlowRules`, `EngineUtils`, `TimerEngine`, `Calculator` |
| `data/` | Serializable models (`Models.kt`), constants/substitutions (`WorkoutConfigConstants.kt`), `ExerciseRepository`, `Locales`, `LocalesExtras` |
| `storage/WodStorage.kt` | `SharedPreferences` persistence, SAF JSON backup export/import, CSV export |
| `timer/` | `TimerBus` (in-process `StateFlow`/`SharedFlow`) + `TimerService` (foreground `health` service, wake lock, notification) |
| `audio/AudioCoach.kt` | Synthesized PCM tones (`AudioTrack`), `TextToSpeech`, haptics (`Vibrator`/`VibratorManager`) |
| `app/src/main/assets/` | `exercises.json` (116 exercises; 6 patterns, 9 equipment types incl. `Bodyweight`, 4 intensities), `injuries.json` (3 body areas) |
| `app/src/main/res/font/` | Bundled `barlow_condensed.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf` |
| `app/src/test/java/com/wodgen/ultimate/engine/` | JUnit 4 tests: `EngineCoreTest`, `WorkoutGeneratorTest`, `TimerEngineTest` |

## Workout Generation Pipeline

Implemented in [WorkoutGenerator.kt](app/src/main/java/com/wodgen/ultimate/engine/WorkoutGenerator.kt), [Pipeline.kt](app/src/main/java/com/wodgen/ultimate/engine/Pipeline.kt), and [FlowRules.kt](app/src/main/java/com/wodgen/ultimate/engine/FlowRules.kt).

```mermaid
flowchart TD
    Cfg["WorkoutConfig"] --> Static["buildForbiddenTags + isExerciseValid"]
    Static --> Skill["skillFilter (Beginner) + focusRelevanceFilter (Gymnastics)"]
    Skill --> Resolve["ScalingEngine.resolveExercise"]
    Resolve --> Reval["Re-validate, distinctBy(id), re-check focusRelevanceFilter"]
    Reval --> BuyIn["Optional Buy-In (duration > 10, 20% chance)"]
    BuyIn --> Loop["For each slot (Death By capped at min(2, numExercises))"]
    Loop --> Overlap["overlapFilter (pattern, id, CLASH_TAGS); fallback to unused pool"]
    Overlap --> Score["scoreCandidates + weightedPick"]
    Score --> Scale["ScalingEngine.scale (or Ladder scheme)"]
    Scale --> Loop
    Loop --> Flow["FlowRules: warmup + Part A strength"]
```

- **Substitution before scoring**: resolving `ScalingEngine.resolveExercise()` *before* deduplicating and re-checking validity/focus prevents duplicate Beginner substitutions and stops heavy-implement substitutions leaking into `Gymnastics`.
- **Gymnastics exclusion**: `focus == "Gymnastics"` drops `Barbell`, `Dumbbell`, `Kettlebell`, `Machine`.
- **Buy-In**: `BUY_IN_MIN_DURATION = 10`, `BUY_IN_CHANCE = 0.2`. Patterns oppose focus (`Cardio → Core`, `Core → Cardio`, `Strength → Cardio`, `Default → Cardio, Core`), preferring IDs not in the last 3 logged sessions when alternatives exist. Reps: runs `400m` (`200m` Beginner) under `20` min and `800m` (`400m` Beginner) at `20+` min, calorie machines `40` Cal, `sled_drag` `40m`, jump rope `100` (`50` Beginner), other `50`; Beginner counts `× 0.6`; counts doubled for Partner Edition. Pool excludes `skill`, `VeryHigh`, `BUY_IN_EXCLUDED_IDS` (`inchworm`, `bear_crawl`, plyo jumps, `high_knees`), and fixed-prescription moves other than runs/machines. Buy-In exercise ID is excluded from main slots.
- **Overlap filter**: rejects same `pattern`, same `id`, or overlapping `CLASH_TAGS` (`shoulders`, `legs`, `grip`, `core`, `overhead`) against previous exercise (or Buy-In for slot 0). Relaxes to unselected pool if empty.
- **Candidate scoring (`Pipeline.scoreCandidates`)**:
  - Base weight: `10.0 / maxOf(1.0, poolCount^0.65)` (normalizes oversized pools).
  - Focus match: `× 2.8` when `pattern` is in `FOCUS_PATTERNS[focus]`.
  - Push/Pull rebalance: when `push != pull`, lagging pattern `× 4.5`, leading pattern `× 0.25`; when tied, `Pull × 1.3`.
  - Repeat decay: `× 0.45^usedCount` for patterns already chosen.
  - Recent-session decay: `× 0.3 / 0.5 / 0.7` for IDs in last 3 logged sessions (strongest penalty wins; main slots only).
  - Floor: `maxOf(0.05, weight)`.
- **Warmup & Strength (`FlowRules`)**: warmup emits `cardioEasy` (3 min Easy) or `dynamicCardio|<duration>|<intensity>`, plus pattern cues (`airSquats`, `hingeWarmup`, `pushWarmup`, `pullWarmup`) and `calfRaises` for `run|jump|^du$`. Part A strength picks from pattern-matched `STRENGTH_CANDIDATES`, falling back through `SAFE_FALLBACK_ORDER` then `deadBugHold`, filtering on equipment and `forbiddenTags` (excluding `overheadSquat`/`powerClean` for `Beginner` and `overheadSquat` for `Scaled`).
- **Swap (`WorkoutGenerator.swapExercise`)**: returns immutable `Workout` copy with resolved substitution, scaled reps (Ladder reapplies `ladderScheme` unless the move uses a fixed prescription; Death By rejects fixed-prescription moves), and recomputed warmup/strength. In `PreviewScreen`, candidates match `ex.pattern == current.pattern` and pass `isExerciseValid`.

## Strategies & Scaling

Implemented in [Strategies.kt](app/src/main/java/com/wodgen/ultimate/engine/Strategies.kt), [ScalingEngine.kt](app/src/main/java/com/wodgen/ultimate/engine/ScalingEngine.kt), and [WorkoutConfigConstants.kt](app/src/main/java/com/wodgen/ultimate/data/WorkoutConfigConstants.kt).

| Format | Rounds / Time Cap | Rep Scaling |
|---|---|---|
| `AMRAP` | `rounds = null`, `timeCap = duration` | Caps numeric reps at `10` (>25 min), `8` (>45 min), `6` (>80 min); jump rope and machine calories exempt |
| `RFT` | `round(duration / max(2.0, numExercises * 0.9))`, tiered upper caps, min `2` | Base reps |
| `EMOM` | `rounds = timeCap = duration`; movements capped at `rounds` | Runs capped at `200m`, `hswalk` at `25ft`, machine cardio at `12`, `du`/`su` at `40`/`60`, other at `10` |
| `Chipper` | `1` (<30 min), `2` (30–44 min), `3` (≥45 min) | Doubles distances; machine cardio `"40/30 cal"`; multiplier `2×` (VeryHigh/muscle-up/`tgu`), `3×` (High/pullup/hspu), `4×` (other); caps VeryHigh at `8`, other at `60`, `du = 100`, `su = 150`; duration tiers halve reps (<15 min, incl. jump rope) and cap non-rope/non-machine reps at `40` (30–44 min) / `30` (≥45 min) |
| `Tabata` | `timeCap = duration.coerceIn(4, 20)`, `rounds = timeCap * 2` (20s work / 10s rest); movements capped at `rounds` | `"Max"` for distances/holds/machines/jump rope; else cap `8` |
| `Ladder` | Bucketed by duration (`<=10`, `<=18`, `19–30`, `>30` min) | Shared `ladderScheme` label across slots; `ScalingEngine.usesFixedPrescription` moves (distance/time/calorie, `rope_climb`, `wall_walk`, `tgu`, `farmers_walk`) keep their base prescription |
| `Death By` | `rounds = timeCap = min(duration, 20)` | `"1 + 1 every min"`, max 2 exercises; fixed-prescription moves excluded from pool and swap |

- **Base reps**: `15` default, `10` (`High`), `6` (`VeryHigh`). Special cases: `run`/`shuttle_run` (`200m`/`400m`/`800m`/`1000m`), time-based holds (`"45s"`), `Machine` (`10`/`15`/`20`/`25`; displayed with `Cal` for `Cardio`), `rope_climb`/`wall_walk` (`3`), `tgu` (`6`, Beginner `4`; Chipper `2×`), `farmers_walk` (`"50m"`), `hswalk` (`"50ft"`), `l_sit` (`"30s"`), `du` (`40`), `su` (`60`).
- **Difficulty rules**:
  - `Rx`: no substitutions, `1.0×` reps.
  - `Scaled`: applies `SUBSTITUTIONS["Scaled"]`, `1.0×` reps.
  - `Beginner`: applies `SUBSTITUTIONS["Beginner"]`, `ceil(reps * 0.6)` (jump ropes capped at `30`), excludes `VeryHigh` intensity and unsubstitutable `skill` tags.
- **Partner Edition**: `RepValue.doubledIfNumeric()` doubles numeric counts only; labels stay unchanged.

## 1RM Lab Calculations

[Calculator.kt](app/src/main/java/com/wodgen/ultimate/engine/Calculator.kt):

- **Epley 1RM**: `round(weight * (1 + reps / 30))` for `reps > 1`; `round(weight)` for `reps == 1`. Returns `0` for non-finite or out-of-range input.
- **Percentage grid**: `100%` down to `50%` in `5%` increments.
- **Unit conversion**: `KG_PER_LB = 0.45359237`, rounded to 1 decimal place.
- **Plate loader**: greedy per-side breakdown with remainder. Standard bars: `20 kg` (`25, 20, 15, 10, 5, 2.5, 1.25`) and `45 lb` (`45, 35, 25, 15, 10, 5, 2.5`).

## Timer Engine, Audio & Lifecycle

- **State machine ([TimerEngine.kt](app/src/main/java/com/wodgen/ultimate/engine/TimerEngine.kt))**: `pre` (10 s) → `work` (and `rest` for Tabata) → `finished`. `WodViewModel` drives ticks every `100 ms`.
- **Interval cueing**: `TimerEngine.currentExerciseIndex()` maps `EMOM`/`Tabata` `currentRound` to `(currentRound - 1) % exercises.size` and emits `SPEAK_CURRENT_MOVEMENT` on work rollover (suppressed during catch-up or when announcements are off). `Death By` keeps all movements per minute and displays `"<round> reps"`.
- **Catch-up**: `tick(now)` consumes `now - lastTickTime` in 1-second steps, capped at `(timeCap > 0 ? timeCap * 60 : 3600) + 15` s. `isCatchup = passed > 1` suppresses backlog audio/haptics while fast-forwarding.
- **Checkpoints**: `TimerCheckpoint` embeds the active `workout` and persists to `wod_timer_v1` on status/round/pause change, every `5 s` while running, and on `MainActivity.onStop()`.
- **Wake lock & foreground service**: `ActiveTimerScreen` sets `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` for screen lifetime. While running, `TimerService` (`foregroundServiceType="health"`, `HIGH_SAMPLING_RATE_SENSORS`, 4 h `PARTIAL_WAKE_LOCK`) keeps the process/CPU alive and mirrors `TimerBus.notice` into a silent ongoing notification with a Pause/Resume action; `POST_NOTIFICATIONS` is requested once on first Start (API 33+, tracked via `wod_notif_asked`).
- **Audio & haptics ([AudioCoach.kt](app/src/main/java/com/wodgen/ultimate/audio/AudioCoach.kt))**: single-thread executor synthesizes 22.05 kHz 16-bit mono PCM sine/square tones via `AudioTrack`; `TextToSpeech` requires `<action android:name="android.intent.action.TTS_SERVICE" />` inside `<queries>` in [AndroidManifest.xml](app/src/main/AndroidManifest.xml); `Vibrator`/`VibratorManager` handles haptics; `release()` runs in `WodViewModel.onCleared()`.

## Storage, Backup & Export

[WodStorage.kt](app/src/main/java/com/wodgen/ultimate/storage/WodStorage.kt) stores JSON via `kotlinx.serialization` in `SharedPreferences` (`wod_gen_storage`). `android:allowBackup="false"` disables cloud Auto Backup.

| Key | Type | Limit |
|---|---|---|
| `wod_config_v1` | `WorkoutConfig` | 1 |
| `wod_history_v7` | `List<HistoryEntry>` | `MAX_HISTORY = 2000` (warns at `1900`) |
| `wod_saved_v1` | `List<Workout>` | `MAX_SAVED_WORKOUTS = 50` |
| `wod_lift_prs_v1` | `List<LiftPR>` | `MAX_PRS = 200` |
| `wod_timer_v1` | `TimerCheckpoint` | 1 |
| `wod_lang` / `wod_unit` | `String` | `"en"` / `"kg"` defaults |

- **`RepValueSerializer`** ([Models.kt](app/src/main/java/com/wodgen/ultimate/data/Models.kt)): serializes `Count` as JSON number and `Label` as JSON string for parity with legacy web backups.
- **SAF JSON backup**: `BackupPayload` (`version = 2`), `20 MB` import cap. Empty arrays in an imported backup do not overwrite existing local lists; non-empty sections replace their key after filtering invalid IDs.
- **CSV export**: escapes quotes/commas/newlines and prefixes cells starting with `=`, `+`, `-`, `@`, `\t`, or `\r` with `'` to prevent spreadsheet formula injection.

## Common Extension Recipes

- **Add an exercise**: append to `app/src/main/assets/exercises.json` with accurate `pattern`, `equipment`, `intensity`, `tags` (critical for injury filtering), and optional `name_de`.
- **Add an injury filter**: add tag mapping in `app/src/main/assets/injuries.json`, add toggle label to `ConfigScreen.kt` (around the `Shoulders`/`Knees`/`Back` list), and add keys to `parts` in all 5 locales in `Locales.kt`.
- **Adjust scaling or formats**: edit `WorkoutConfigConstants.kt`, `ScalingEngine.kt`, or `Strategies.kt`, then run `./gradlew testDebugUnitTest`.
- **Sanity eval**: [WorkoutSanityEvalTest.kt](app/src/test/java/com/wodgen/ultimate/engine/WorkoutSanityEvalTest.kt) runs 10k seeded random configs (template, difficulty, focus, 5–120 min, equipment profile, injuries, partner) through `generateWorkout` and asserts hard invariants (R1–R8, R10–R17: count, equipment, injury tags, Beginner/Scaled safety, unique IDs, Gymnastics implements, fixed-prescription unit fit + EMOM HS walk cap, rep bounds, buy-in sanity, template params, no adjacent pattern in unconstrained pools, interval coverage, distance labels, Chipper duration volume, strength block validity, warmup safety), plus R9 (machine calories never decrease with duration) and a 500-workout `swapExercise` + `TimerEngine.currentExerciseIndex` fuzz check. Statistical rates (focus share, adjacency, buy-in mix) and 40 sample workouts go to `app/build/reports/wod-eval/report.txt`; they are not asserted because the engine uses unseeded `SecureRandom`. Add a rule to `rules` when fixing a generation bug.
- **Release checklist**: ensure new `@Serializable` models keep fields under [app/proguard-rules.pro](app/proguard-rules.pro) (`isMinifyEnabled = true`, `isShrinkResources = true`); `mapping-<tag>.txt` is attached to each GitHub Release for crash deobfuscation; never commit `*.keystore` or `keystore-base64.txt` (gitignored).

## Known Gaps

- **Partial localization**: `Locales.kt` and `LocalesExtras.kt` cover `en`, `de`, `es`, `fr`, `pt`, while `app/src/main/res/values/strings.xml` and some UI screen literals remain English-only, and `EngineUtils.getExerciseName()` localizes exercise names only for `de` (`name_de`).
- **Focus share capped by overlap filter**: banning back-to-back patterns limits single-pattern focus (`Cardio`, `Core`) to roughly 26–36% of picks; see sanity eval report.
