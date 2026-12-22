## Architecture & State Rules

- All files under `app/src/main/java/com/wodgen/ultimate/engine/` must be pure Kotlin (no Android or Compose imports).
- Treat `Workout` and `TimerState` data classes as immutable; produce fresh copies via `.copy()`, `swapExercise`, or `generateWorkout` instead of mutating in-place.

## Timing Engine

- Update timer state in `TimerEngine` using epoch timestamp differences (`now - lastTickTime`) to support background throttling and catch-up.
- Keep tick calculations side-effect free; return `TimerEvent`s from `tick()` to be processed by `WodViewModel`/`AudioCoach` rather than invoking audio or Android APIs directly.
