# WOD Gen

Native Android (Kotlin + Jetpack Compose) rewrite of WOD Gen Ultimate — an offline functional fitness workout generator, precision interval timer, 1RM calculator, Olympic barbell plate loader, and athlete logbook.

## Features

- **Workout Builder**: Configure duration (5–120 min), movement count (2–12), level (`Rx`, `Scaled`, `Beginner`), format (`Random`, `AMRAP`, `RFT`, `EMOM`, `Chipper`, `Tabata`, `Ladder`, `Death By`), focus (`Balanced`, `Cardio`, `Strength`, `Gymnastics`, `Core`), Partner Edition, dynamic warmup protocol, smart Part A strength pairing, injury filters (Shoulders, Knees, Back), and 8 equipment toggles with live eligible movement count.
- **Workout Preview**: Displays Part A Strength, Part B Conditioning, optional Buy-In, and targeted Warmup protocol. Supports movement swapping (matching pattern & equipment), saving/renaming blueprints (up to 50), double-tap reroll, and native Android sharing.
- **Active Interval Timer**: Full-screen radial Canvas stopwatch with ambient phase lighting (Get Ready amber, Work volt, Rest blue), screen wake lock, epoch-diff background catch-up with checkpoint restore, round stepper, synthesized AudioTrack transition tones, TextToSpeech coaching cues, haptic feedback, Pause/Resume/Finish controls, and post-workout PR/score/notes logging.
- **Athlete Logbook**: KPI strip (Sessions, Minutes, PRs, Day Streak), History search/template/PR filters, entry editing/deletion, Saved blueprint management, and Android Storage Access Framework (SAF) JSON backup export/restore plus CSV history export.
- **1RM Lab**: Epley 1RM estimation, kg/lbs conversion, interactive percentage grid (50%–100%), Olympic barbell plate loader (20 kg / 45 lb standard bars, per-side breakdown), and persistent Lift PR Log.
- **Preferences & Localization**: Complete translations for English (`en`), Deutsch (`de`), Español (`es`), Français (`fr`), and Português (`pt`), kg/lbs unit selection, and configurable Audio Coach toggles and volume.

## Tech Stack

- Kotlin + Jetpack Compose + Material 3
- Bundled local fonts: Barlow Condensed, Plus Jakarta Sans, JetBrains Mono
- `kotlinx.serialization` JSON persistence (`SharedPreferences` + SAF export/import)
- Synthesized `AudioTrack` tones + Android `TextToSpeech` + `Vibrator` haptics
- Offline bundled `exercises.json` and `injuries.json` assets

## Build

```bash
./gradlew assembleDebug
```
