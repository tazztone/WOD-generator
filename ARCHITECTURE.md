# Architecture

Technical reference for **WOD Gen** (native Android Kotlin + Jetpack Compose, package `com.wodgen.ultimate`). Domain vocabulary lives in [GLOSSARY.md](GLOSSARY.md); dependency versions live in [gradle/libs.versions.toml](gradle/libs.versions.toml).

## System Overview

```mermaid
flowchart LR
    UI["MainActivity + Compose UI"] --> VM["WodViewModel + Coordinators (WodUiState)"]
    VM --> Engine["engine/ (pure Kotlin)"]
    VM --> Storage["storage/WodStorage (SharedPreferences + SAF)"]
    VM --> Audio["audio/AudioCoach (AudioTrack, TTS, Vibrator)"]
    VM --> Repo["data/ExerciseRepository"]
    Repo --> Assets["assets/exercises.json + injuries.json"]
```

## Package & Data Map

| Path | Responsibility |
|---|---|
| `app/src/main/java/com/wodgen/ultimate/MainActivity.kt` | Edge-to-edge host, top/bottom nav shell, screen dispatch, `onStop()` timer/strength checkpoint flush |
| `ui/WodViewModel.kt` | Public state holder (`WodUiState`) delegating to cohesive coordinators: `ActiveSessionCoordinator` (100 ms WOD/Strength loops, `TimerService`, `AudioCoach`), `CustomBuilderCoordinator` (drafts, paste import, gym profiles, custom exercises), `CritiqueCoordinator` (analysis, auto-fix & undo stack), `WodUiModels`, and `WorkoutShareFormatter` |
| `ui/screens/` | Modular Compose screens: `ConfigScreen` (+ `WodAutoConfigSection`, `StrengthConfigSection`, `GymAndSafetySection`, `CustomBuilderSection`, `CustomBuilderParams`, `CustomMovementEditors`), `PreviewScreen`, `ActiveTimerScreen`, `ActiveStrengthScreen`, `CritiqueScreen` (+ `CritiqueScreenSections`), `GuideScreen` (+ `GuideScreenComponents`), `HistoryScreen` (+ `HistoryScreenComponents`, `HistoryModals`), `OneRepMaxScreen` |
| `ui/components/` | `WodComponents`, `PreferencesSheet` (including in-app Open-Source Notices), `ExercisePickerModal`, `PasteWorkoutModal`, `CustomExerciseModal`, `ExerciseAnimationStage`, `ExerciseAnimationThumbnail` |
| `ui/animation3d/` | App-scoped Google Filament (`1.75.1`) + `gltfio` runtime (`FilamentRuntime`, `FilamentStageHost`, `StageOverlay2D`, `GltfManifestRepository`) |
| `ui/theme/Theme.kt` | `WodColors` (`#090B0E` canvas, `#D2FF3A` volt, `#FF8A3D` strength amber, `#38BDF8` rest, `#FBBF24` amber, `#FF5B5B` coral) + `LocalModeAccent` + typography |
| `engine/` | Pure Kotlin logic (zero `android.*`/`androidx.*` imports): `WorkoutGenerator`, `StrengthGenerator`, `Pipeline`, `ScalingEngine`, `Strategies`, `FlowRules`, `EngineUtils`, `TimerEngine`, `StrengthSessionEngine`, `WorkoutTextParser`, `WeeklyLoadAnalyzer`, `WorkoutAnalyzer` (+ `WodWorkoutAnalyzer`, `StrengthWorkoutAnalyzer`, `WorkoutAnalyzerSupport`), `Calculator`, `animation/` (`AnimationEnums`, `gltf/GltfAnimationManifest`) |
| `data/` | Serializable models (`Models.kt`, `StrengthModels.kt`), constants/substitutions (`WorkoutConfigConstants.kt`), `ExerciseRepository`, `Locales`, `LocalesUi`, `LocalesCritique`, `LocalesExtras`, `ExerciseGuideData`, `WorkoutGuideData` |
| `storage/WodStorage.kt` | `SharedPreferences` persistence, SAF JSON backup export/import (`version = 3`), formula-safe CSV export |
| `timer/` | `TimerBus` (in-process `StateFlow`/`SharedFlow`) + `TimerService` (foreground `health` service, wake lock, notification) |
| `audio/AudioCoach.kt` | Synthesized PCM tones (`AudioTrack`), `TextToSpeech`, haptics (`Vibrator`/`VibratorManager`) |
| `app/src/main/assets/` | `exercises.json` (150 exercises), `injuries.json`, `animations/` (15 deduplicated glTF 2.0 `.glb` packs, shared props, `manifest.json`, 150 `224×224` WebP thumbnails) |
| `tools/blender/` | Headless Blender 4.x authoring, packing (`pack_gltf_assets.py`), Cycles CPU thumbnail baking (`render_thumbnails.py`), and round-trip validation (`validate_roundtrip.sh`) |
| `app/src/main/res/font/` | Bundled `barlow_condensed.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf` |
| `app/src/test/java/com/wodgen/ultimate/` | Pure-Kotlin JUnit 4 engine tests (`engine/`) and Robolectric UI/flow tests (`ui/CustomCritiqueFlowRobolectricTest`) |

## Workout Generation Pipeline

Implemented in [WorkoutGenerator.kt](app/src/main/java/com/wodgen/ultimate/engine/WorkoutGenerator.kt), [Pipeline.kt](app/src/main/java/com/wodgen/ultimate/engine/Pipeline.kt), and [FlowRules.kt](app/src/main/java/com/wodgen/ultimate/engine/FlowRules.kt).

```mermaid
flowchart TD
    Cfg["WorkoutConfig"] --> Static["buildForbiddenTags + isExerciseValid"]
    Static --> Skill["skillFilter (Beginner) + focusRelevanceFilter (Gymnastics)"]
    Skill --> Resolve["ScalingEngine.resolveExercise"]
    Resolve --> Reval["Re-validate, distinctBy(id), re-check focusRelevanceFilter"]
    Reval --> FormatPool["formatPoolFilter (Death By scalable; Tabata fast-transition)"]
    FormatPool --> BuyIn["Optional Buy-In (continuous formats only, duration > 10, 20% chance)"]
    BuyIn --> Loop["For each slot (Death By = 1; per-WOD VeryHigh cap)"]
    Loop --> Overlap["overlapFilter (2-stage: pattern+clash -> pattern-only -> unused)"]
    Overlap --> Score["scoreCandidates + weightedPick"]
    Score --> Scale["ScalingEngine.scale"]
    Scale --> Loop
    Loop --> Pace["Time-budget pacing (RFT rounds, Chipper/AMRAP trim, Ladder scheme fit)"]
    Pace --> Flow["FlowRules: warmup + Part A strength"]
```

- **Substitution before scoring**: resolving `ScalingEngine.resolveExercise()` with equipment-, injury-, and focus-aware fallback chains *before* deduplicating prevents duplicate substitutions and stops heavy-implement substitutions leaking into `Gymnastics`.
- **Gymnastics exclusion**: `focus == "Gymnastics"` drops `Barbell`, `Dumbbell`, `Kettlebell`, `Machine`.
- **Buy-In**: Continuous-clock formats only (`AMRAP`, `RFT`, `Chipper`, `Ladder`; never `EMOM`, `Tabata`, or `Death By`), `BUY_IN_MIN_DURATION = 10`, `BUY_IN_CHANCE = 0.2`. Patterns oppose focus, preferring IDs not in the last 3 logged sessions. Reps scale by intensity (`High 25 / Medium 35 / Low 50`), difficulty (`Rx 1.0× / Scaled 0.8× / Beginner 0.6×`), and time cap (`<= 22%` of `timeCap`). Pool excludes `skill`, `VeryHigh`, `BUY_IN_EXCLUDED_IDS` (plyo, crawls, high-strain core), and fixed-prescription moves other than runs/machines. Buy-In exercise ID is excluded from main slots.
- **Per-WOD `VeryHigh` cap**: `Rx <= 2` (`<= 1` when `duration <= 10`, `targetCount <= 3`, `Tabata`, or `Death By`); `Scaled = 0`; `Beginner = 0`.
- **Overlap filter**: Two-stage relaxation: (1) rejects same `pattern`, same `id`, and overlapping `CLASH_TAGS` (`shoulders`, `legs`, `grip`, `core`, `overhead`); (2) relaxes clash tags while still preventing adjacent same `pattern`; (3) falls back to unselected pool only when unavoidable.
- **Candidate scoring (`Pipeline.scoreCandidates`)**:
  - Base weight: `10.0 / maxOf(1.0, poolCount^0.65)` (normalizes oversized pools).
  - Focus match: `× 2.8` when `pattern` is in `FOCUS_PATTERNS[focus]`.
  - Push/Pull rebalance: when `push != pull`, lagging pattern `× 4.5`, leading pattern `× 0.25`; when tied, `Pull × 1.3`.
  - Repeat decay: `× 0.45^usedCount` for patterns already chosen.
  - Recent-session decay: `× 0.3 / 0.5 / 0.7` for IDs in last 3 logged sessions (strongest penalty wins; main slots only).
  - Floor: `maxOf(0.05, weight)`.
- **Warmup & Strength (`FlowRules`)**: warmup emits `cardioEasy` (3 min Easy) or `dynamicCardio|<duration>|<intensity>`, plus pattern cues (`airSquats`, `hingeWarmup`, `pushWarmup`, `pullWarmup`) and `calfRaises` for `run|jump|^du$`. Part A strength picks from pattern-matched `STRENGTH_CANDIDATES`, falling back through `SAFE_FALLBACK_ORDER` then `deadBugHold`, filtering on equipment and `forbiddenTags` (excluding `overheadSquat`/`powerClean` for `Beginner` and `overheadSquat` for `Scaled`).
- **Swap (`WorkoutGenerator.swapExercise`)**: returns immutable `Workout` copy with config-aware substitution, scaled reps (Ladder reapplies `ladderScheme` or caps fixed moves for the round count; Death By rejects fixed-prescription moves), and recomputed warmup/strength. In `PreviewScreen`, candidates match `ex.pattern == current.pattern`, `focusRelevanceFilter`, format exclusions (`Tabata`/`Death By`), and `isExerciseValid`.

## Strength Mode, Custom Builder & Workout Critique

- **Strength Generator ([StrengthGenerator.kt](app/src/main/java/com/wodgen/ultimate/engine/StrengthGenerator.kt))**: Generates structured strength sessions across split programs (`Full Body`, `Upper/Lower`, `Push/Pull/Legs`, `Bro Split`), training goals (`Hypertrophy`, `Strength`, `Endurance`), optional muscle emphasis, and optional accessory superset pairing (`A1`/`A2`, `B1`/`B2`), while suggesting the next split day from recent history.
- **Strength Session Engine ([StrengthSessionEngine.kt](app/src/main/java/com/wodgen/ultimate/engine/StrengthSessionEngine.kt))**: Pure-Kotlin state machine tracking per-exercise sets, logged weight/reps/RPE, live Epley 1RM PR detection against `LiftPR` history, epoch-diff rest countdowns, and `StrengthSessionCheckpoint` persistence (`wod_strength_session_v1`).
- **Custom Builder & Text Parser ([WorkoutTextParser.kt](app/src/main/java/com/wodgen/ultimate/engine/WorkoutTextParser.kt))**: Parses pasted freeform workout text into structured WOD or Strength drafts (detecting formats, time caps, rounds, ladder schemes, sets × reps, and fuzzy-matched exercises across built-in and custom exercise pools). `CustomBuilderCoordinator` persists independent WOD/Strength drafts and supports in-place blueprint editing.
- **Offline Workout Critique & Auto-Fixer ([WorkoutAnalyzer.kt](app/src/main/java/com/wodgen/ultimate/engine/WorkoutAnalyzer.kt), [WodWorkoutAnalyzer.kt](app/src/main/java/com/wodgen/ultimate/engine/WodWorkoutAnalyzer.kt), [StrengthWorkoutAnalyzer.kt](app/src/main/java/com/wodgen/ultimate/engine/StrengthWorkoutAnalyzer.kt), [WorkoutAnalyzerSupport.kt](app/src/main/java/com/wodgen/ultimate/engine/WorkoutAnalyzerSupport.kt))**: Evaluates WOD and Strength workouts on a 0–100 score across format pacing/time-cap utilization, movement pattern & push/pull balance, adjacent fatigue clashes, equipment/injury compatibility, and 7-day weekly recovery (`WeeklyLoadAnalyzer`), emitting structured `CritiqueFinding`s and deterministic `CritiqueFix` actions with an undo stack in `CritiqueCoordinator`.
- **Weekly Load Analyzer ([WeeklyLoadAnalyzer.kt](app/src/main/java/com/wodgen/ultimate/engine/WeeklyLoadAnalyzer.kt))**: Aggregates the last 7 days of logged sessions to compute sessions/days trained, push/pull ratio, per-pattern volume, and consecutive-day fatigue hotspots surfaced in both Critique and Logbook screens.

## Strategies & Scaling

Implemented in [Strategies.kt](app/src/main/java/com/wodgen/ultimate/engine/Strategies.kt), [ScalingEngine.kt](app/src/main/java/com/wodgen/ultimate/engine/ScalingEngine.kt), and [WorkoutConfigConstants.kt](app/src/main/java/com/wodgen/ultimate/data/WorkoutConfigConstants.kt).

| Format | Rounds / Time Cap | Rep Scaling |
|---|---|---|
| `AMRAP` | `rounds = null`, `timeCap = duration` | Caps numeric reps at `10` (>25 min), `8` (>45 min), `6` (>80 min); jump rope and machine calories exempt; trims round if > `min(55% cap, 5 min)` |
| `RFT` | Computed post-selection from actual movement work time + Buy-In (`2..8` rounds targeting `<= 85%` cap) | Base reps; trimmed proportionally if even 2 rounds exceed budget |
| `EMOM` | `rounds = timeCap = duration`; movements capped at `rounds` | Per-minute work capped to `<= 40s` (`<= 35s` Beginner): runs `150/120/100m`, `sled_drag`/`sled_push` `20/15m`, `farmers_walk` `30/20m`, `bear_crawl` `15/10m`, `hswalk` `25ft`, holds `35/30/25s` (`l_sit` `20/15s`), machines `12/10/8`, `du`/`su` `35/50` (scaled down by tier), `tgu` `2/1`, `rope_climb`/`wall_walk` `2/1`, counts pace-capped |
| `Chipper` | Always `1` sequential round under `timeCap` | Smooth duration-tiered distances (no blind doubling), monotonic machine calories (`20/30/40/50` × tier), intensity-tiered multipliers (`VeryHigh` 2× cap 12, `High` 2.5× cap 30, `Medium` 3× cap 45, `Low` 4× cap 60), post-selection trim to `<= 85%` of `timeCap` |
| `Tabata` | `timeCap = duration.coerceIn(4, 20)`, `rounds = timeCap * 2` (20s work / 10s rest); movements capped at `rounds` | Always `"Max"` for every station; excludes slow-setup / heavy barbell lifts when alternatives exist |
| `Ladder` | Scheme chosen post-selection from 15–84 rep catalog (`109`-rep pyramid removed) to fit `<= 85%` of `timeCap` | Shared `ladderScheme` label across countable slots; fixed-prescription moves keep base prescription capped for multi-round ladders (`>= 5` rounds) |
| `Death By` | `rounds = timeCap = min(duration, 15)` solo (`20` Partner) | `"1 + 1 every min"`, 1 scalable movement; fixed-prescription, `skill`, and `VeryHigh` moves excluded from pool |

- **Base reps**: `15` default, `10` (`High`), `6` (`VeryHigh`), `8` (`inchworm`). Special cases: `run`/`shuttle_run` (`200m`–`1000m`, scaled down for Beginner), time-based holds incl. `stair_climb` (`45s`/`40s`/`30s`), `bear_crawl` (`15m`–`30m`), `sled_drag`/`sled_push` (`20m`–`100m`), calorie machines (`10`–`25` × tier), `rope_climb`/`wall_walk` (`3`/`2`), `tgu` (`6`/`4`), `farmers_walk` (`50m`/`30m`), `hswalk` (`50ft`), `l_sit` (`30s`/`20s`/`15s`), `du` (`40`), `su` (`60`/`45`/`30`).
- **Difficulty rules**:
  - `Rx`: no substitutions, `1.0×` reps, max 2 `VeryHigh` moves per WOD.
  - `Scaled`: equipment-aware `SUBSTITUTIONS["Scaled"]`, `0.8×` reps, excludes `VeryHigh` intensity.
  - `Beginner`: equipment-aware `SUBSTITUTIONS["Beginner"]`, `0.6×` reps (jump ropes capped at `30`), excludes `VeryHigh` intensity and unsubstitutable `skill` tags.
- **Partner Edition**: `RepValue.doubledIfNumeric()` doubles numeric counts on continuous-clock formats only (never `EMOM`, `Tabata`, or `Death By`); labels stay unchanged.

## 1RM Lab Calculations

[Calculator.kt](app/src/main/java/com/wodgen/ultimate/engine/Calculator.kt):

- **Epley 1RM**: `round(weight * (1 + reps / 30))` for `reps > 1`; `round(weight)` for `reps == 1`. Returns `0` for non-finite or out-of-range input.
- **Percentage grid**: `100%` down to `50%` in `5%` increments.
- **Unit conversion**: `KG_PER_LB = 0.45359237`, rounded to 1 decimal place.
- **Plate loader**: greedy per-side breakdown with remainder. Standard bars: `20 kg` (`25, 20, 15, 10, 5, 2.5, 1.25`) and `45 lb` (`45, 35, 25, 15, 10, 5, 2.5`).

## Timer Engine, Audio & Lifecycle

- **State machine ([TimerEngine.kt](app/src/main/java/com/wodgen/ultimate/engine/TimerEngine.kt))**: `pre` (10 s) → `work` (and `rest` for Tabata) → `finished`. `ActiveSessionCoordinator` drives ticks every `100 ms`.
- **Interval cueing**: `TimerEngine.currentExerciseIndex()` maps `EMOM`/`Tabata` `currentRound` to `(currentRound - 1) % exercises.size` and emits `SPEAK_CURRENT_MOVEMENT` on work rollover (suppressed during catch-up or when announcements are off). `Death By` keeps all movements per minute and displays `"<round> reps"`.
- **Catch-up**: `tick(now)` consumes `now - lastTickTime` in 1-second steps, capped at `(timeCap > 0 ? timeCap * 60 : 3600) + 15` s. `isCatchup = passed > 1` suppresses backlog audio/haptics while fast-forwarding.
- **Checkpoints**: `TimerCheckpoint` embeds the active `workout` and persists to `wod_timer_v1` on status/round/pause change, every `5 s` while running, and on `MainActivity.onStop()`. Active Strength sessions similarly checkpoint to `wod_strength_session_v1`.
- **Wake lock & foreground service**: `ActiveTimerScreen` and `ActiveStrengthScreen` set `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` for screen lifetime. While running, `TimerService` (`foregroundServiceType="health"`, `HIGH_SAMPLING_RATE_SENSORS`, 4 h `PARTIAL_WAKE_LOCK`) keeps the process/CPU alive and mirrors `TimerBus.notice` into a silent ongoing notification with a Pause/Resume action; `POST_NOTIFICATIONS` is requested once on first Start (API 33+, tracked via `wod_notif_asked`).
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
| `wod_strength_session_v1` | `StrengthSessionCheckpoint` | 1 |
| `wod_custom_wod_draft_v1` | `Workout` | 1 |
| `wod_custom_strength_draft_v1` | `Workout` | 1 |
| `wod_gym_profiles_v1` | `List<EquipmentProfile>` | `MAX_GYM_PROFILES = 20` (plus built-in presets) |
| `wod_custom_exercises_v1` | `List<Exercise>` | `MAX_CUSTOM_EXERCISES = 100` |
| `wod_lang` / `wod_unit` | `String` | `"en"` / `"kg"` defaults |

- **`RepValueSerializer`** ([Models.kt](app/src/main/java/com/wodgen/ultimate/data/Models.kt)): serializes `Count` as JSON number and `Label` as JSON string for parity with legacy web backups.
- **SAF JSON backup**: `BackupPayload` (`version = 3`, backwards-compatible with `v1` and `v2`), `20 MB` import cap (`MAX_BACKUP_BYTES`), includes history, saved blueprints, lift PRs, config, custom gym profiles, and custom exercises. Empty arrays in an imported backup do not overwrite existing local lists; non-empty sections replace their key after sanitization and ID validation.
- **CSV export**: escapes quotes/commas/newlines and prefixes cells starting with `=`, `+`, `-`, `@`, `\t`, or `\r` with `'` to prevent spreadsheet formula injection.

## Common Extension Recipes

- **Add an exercise**: append to `app/src/main/assets/exercises.json` with accurate `pattern`, `equipment`, `intensity`, `tags` (critical for injury filtering), and optional `name_de`.
- **Add an injury filter**: add tag mapping in `app/src/main/assets/injuries.json`, add toggle label to `GymAndSafetySection.kt` (around the `Shoulders`/`Knees`/`Back` list), and add keys to `parts` in all 5 locales in `Locales.kt`.
- **Adjust scaling or formats**: edit `WorkoutConfigConstants.kt`, `ScalingEngine.kt`, or `Strategies.kt`, then run `./gradlew testDebugUnitTest`.
- **Sanity eval**: [WorkoutSanityEvalTest.kt](app/src/test/java/com/wodgen/ultimate/engine/WorkoutSanityEvalTest.kt) runs 10k seeded random configs (template, difficulty, focus, 5–120 min, equipment profile, injuries, partner) through `generateWorkout` and asserts hard invariants (R1–R8, R10–R17: count, equipment, injury tags, Beginner/Scaled safety, unique IDs, Gymnastics implements, fixed-prescription unit fit + EMOM HS walk cap, rep bounds, buy-in sanity, template params, no adjacent pattern in unconstrained pools, interval coverage, distance labels, Chipper duration volume, strength block validity, warmup safety), plus R9 (machine calories never decrease with duration) and a 500-workout `swapExercise` + `TimerEngine.currentExerciseIndex` fuzz check. Statistical rates (focus share, adjacency, buy-in mix) and 40 sample workouts go to `app/build/reports/wod-eval/report.txt`; they are not asserted because the engine uses unseeded `SecureRandom`. Add a rule to `rules` when fixing a generation bug.
- **Release checklist**: ensure new `@Serializable` models keep fields under [app/proguard-rules.pro](app/proguard-rules.pro) (`isMinifyEnabled = true`, `isShrinkResources = true`); `mapping-<tag>.txt` is attached to each GitHub Release for crash deobfuscation; never commit `*.keystore` or `keystore-base64.txt` (gitignored).

## Known Gaps

- **Partial localization**: `Locales.kt`, `LocalesUi.kt`, `LocalesCritique.kt`, and `LocalesExtras.kt` cover `en`, `de`, `es`, `fr`, `pt`, while `app/src/main/res/values/strings.xml` remains English-only, and `EngineUtils.getExerciseName()` localizes exercise names only for `de` (`name_de`).
- **Focus share capped by overlap filter**: banning back-to-back patterns limits single-pattern focus (`Cardio`, `Core`) to roughly 26–36% of picks; see sanity eval report.
