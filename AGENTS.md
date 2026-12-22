## Architecture & State Invariants

- Keep all files under `app/src/main/java/com/wodgen/ultimate/engine/` pure Kotlin (only `com.wodgen.ultimate.data.*`, `java.*`, `kotlin.*` imports; zero Android or Compose imports).
- Treat `Workout` and `TimerState` as immutable; produce fresh copies via `.copy()`, `WorkoutGenerator.swapExercise()`, or `WorkoutGenerator.generateWorkout()`.
- Update `TimerEngine` via epoch diffs (`now - lastTickTime`) so background throttling catches up accurately; keep `tick()` side-effect free and return `TimerEvent`s for `WodViewModel`/`AudioCoach` to execute.
- Preserve `@kotlinx.serialization.Serializable` fields in `app/proguard-rules.pro` when adding or renaming persisted models (`isMinifyEnabled = true` in release).

## Verify

- Unit tests: `./gradlew testDebugUnitTest`
- Debug build: `./gradlew assembleDebug`
- Device reinstall: `./scripts/adb-reinstall.sh`

## Docs

- `ARCHITECTURE.md` — read before modifying engine scoring, strategies, scaling, timer lifecycle, storage keys/limits, backup/CSV formats, or release signing.
- `GLOSSARY.md` — read before naming or changing workout formats, difficulty levels, or domain terms.
- `README.md` — user-facing feature summary, build/release prerequisites, and CI triggers.
