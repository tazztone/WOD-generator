# WOD Gen

Offline native Android (Kotlin + Jetpack Compose) functional fitness workout generator, interval timer, 1RM calculator, barbell plate loader, and athlete logbook.

## Install (Android)

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22com.wodgen.ultimate%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ftazztone%2FWOD-generator%22%2C%22author%22%3A%22tazztone%22%2C%22name%22%3A%22WOD%20Gen%22%2C%22additionalSettings%22%3A%22%7B%7D%22%7D"><img src="assets/badge_obtainium.png" alt="Get it on Obtainium" height="48"></a>

1. **Obtainium (auto-updates):** New to Obtainium? [Install Obtainium first](https://obtainium.imranr.dev/) (free, open-source). Then tap the badge above on Android, confirm the import prompt, and tap **Install**. *(Manual fallback: add `https://github.com/tazztone/WOD-generator` in Obtainium.)*
2. **Direct APK:** Download the latest APK from [Releases](https://github.com/tazztone/WOD-generator/releases/latest) and open it to install.

*If switching from an install signed with a different key (e.g. a Play Store build), uninstall first.*

## Features

- **Workout Builder**: Duration (5–120 min), movement count (2–12), level (`Rx`, `Scaled`, `Beginner`), format (`Random`, `AMRAP`, `RFT`, `EMOM`, `Chipper`, `Tabata`, `Ladder`, `Death By`), focus (`Balanced`, `Cardio`, `Strength`, `Gymnastics`, `Core`), Partner Edition, dynamic warmup protocol, smart Part A strength pairing, 3 injury filters (`Shoulders`, `Knees`, `Back`), 8 equipment toggles with live eligible movement count, and recent-session decay across the last 3 logged workouts.
- **Workout Preview**: Part A Strength, Part B Conditioning, optional Buy-In, and Warmup protocol. Supports movement swapping (matching movement pattern against enabled gear, injury, and difficulty filters), saving/renaming blueprints (up to 50), two-tap confirm reroll, and native Android sharing.
- **Active Interval Timer**: Radial Canvas stopwatch with phase lighting (Get Ready amber, Work volt, Rest blue), screen wake lock, foreground `health` service with ongoing notification and Pause/Resume action (survives background/screen-off), current/next movement cueing and TTS announcements for `EMOM`/`Tabata`, epoch-diff background catch-up with checkpoint restore, round stepper, synthesized `AudioTrack` tones, haptics, Pause/Resume/Finish controls, and post-workout PR/score/notes logging.
- **Athlete Logbook**: KPI strip (Sessions, Minutes, PRs, Day Streak), up to 2,000 sessions (warns at 1,900), search/template/PR filters, entry edit/delete, saved blueprint management, SAF JSON backup export/restore (20 MB cap), and CSV history export.
- **1RM Lab**: Epley 1RM estimator, kg/lbs conversion, interactive 50%–100% percentage grid, Olympic barbell plate loader (20 kg / 45 lb standard bars, per-side breakdown), and local Lift PR Log.
- **Preferences & Localization**: Language (`en`, `de`, `es`, `fr`, `pt`), kg/lbs units, and Audio Coach toggles/volume. `Locales.kt` and `LocalesExtras.kt` cover all 5 languages; `strings.xml` and some screen labels remain English-only, and bundled exercise names localize only for `de` (`name_de`).

## Build, Test & Release

### Prerequisites

- **JDK 21** (CI uses Zulu 21; project compiles with JVM target 17)
- **Android SDK** (`minSdk 24`, `compileSdk 36`, `targetSdk 36`)
- Dependency versions: [gradle/libs.versions.toml](gradle/libs.versions.toml)

### Commands

```bash
# Debug APK
./gradlew assembleDebug

# Unit tests (pure-Kotlin engine suite)
./gradlew testDebugUnitTest

# Clean reinstall & launch on connected device
./scripts/adb-reinstall.sh

# Release bundle & APK (unsigned unless signing env vars are set)
./gradlew bundleRelease assembleRelease
```

### CI & Release Signing

[.github/workflows/ci.yml](.github/workflows/ci.yml) runs `./gradlew testDebugUnitTest` on pushes to `main` and pull requests.

[.github/workflows/android-release.yml](.github/workflows/android-release.yml) publishes signed releases directly to **GitHub Releases** on tags matching `v*` or manual `workflow_dispatch`. It fails fast on missing signing secrets, runs unit tests, builds `assembleRelease` (plus `bundleRelease` when `include_aab: true`), and attaches `wod-gen-<tag>.apk`, R8 `mapping-<tag>.txt`, and optional `wod-gen-<tag>.aab`.

- **Tag pushes (`v*`)**: must match `versionName` in [app/build.gradle.kts](app/build.gradle.kts) (or `v<versionName>-*` for prereleases) and always publish live (`draft: false`).
- **Manual dispatch**: `bump` defaults to `patch` (auto-bumps `versionName` on `main`, commits + tags `vX.Y.Z` after tests/build pass, publishes live with `draft: false`). Choose `minor`/`major` for larger bumps, `rc` for a `v<versionName>-rc.<run>` prerelease without committing, or pass `tag_name` to override (prerelease when tag contains `-`).

Required environment variables / GitHub Secrets for signed releases:

- `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`
- `BUILD_NUMBER` (optional locally; sets `versionCode = 7000 + BUILD_NUMBER`; CI passes `github.run_number`)

## Documentation

| File | Purpose |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | Layer map, generation/scoring engine, scaling, timer lifecycle, storage/backup schemas, extension recipes |
| [GLOSSARY.md](GLOSSARY.md) | Canonical domain vocabulary |
| [AGENTS.md](AGENTS.md) | Concise architecture invariants and verify commands for AI agents |
