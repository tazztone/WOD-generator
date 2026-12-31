# WOD Gen Ultimate

Offline functional fitness & strength workout generator, custom workout builder, offline workout critique coach, interval & strength session timer, 3D exercise guide, 1RM calculator, barbell plate loader, and athlete logbook.

## Workout Structure

**WOD**:
A generated functional fitness workout tailored to available equipment, **Difficulty Scale**, focus, duration, and **Injury Filters**.
_Avoid_: Session plan, routine

**Strength Mode**:
A structured resistance-training mode built around **Split Programs**, target sets/rep ranges, rest timers, optional muscle emphasis, and optional accessory supersets.
_Avoid_: Gym mode, lifting tab

**Split Program**:
A multi-day strength training schedule (`Full Body`, `Upper/Lower`, `Push/Pull/Legs`, `Bro Split`) whose individual days can be generated sequentially with automatic next-day suggestions.
_Avoid_: Workout plan, schedule preset

**Custom Draft**:
An athlete-authored WOD or Strength workout assembled via the Custom Builder or imported via the text paste parser, persisted locally per mode until cleared or saved as a **Workout Blueprint**.
_Avoid_: Manual routine, scratch workout

**Workout Blueprint**:
A **WOD** or Strength workout saved by the athlete for later preview, in-place editing, critique, renaming, or execution (up to 50 stored).
_Avoid_: Saved workout, template file

**Part A (Strength)**:
An optional heavy compound lift paired to complement **Part B (Conditioning)** before the main workout begins.
_Avoid_: Warmup lift, pre-WOD

**Part B (Conditioning)**:
The primary generated metabolic conditioning block formatted as one of the **Workout Formats**.
_Avoid_: Metcon block, main set

**Buy-In**:
An optional single exercise performed once at the start of continuous-clock **Part B (Conditioning)** formats (`AMRAP`, `RFT`, `Chipper`, `Ladder`), chosen to oppose the workout's primary focus and capped to fit the time budget.
_Avoid_: Opener, primer

**Warmup Protocol**:
A targeted pre-workout sequence matched to the **Movement Patterns** present in **Part B (Conditioning)**.
_Avoid_: Mobility block

**Partner Edition**:
A team mode that doubles numeric rep targets on continuous-clock formats (leaving interval windows, distances, and time labels realistic) so two athletes split the work.
_Avoid_: Team mode, doubles

## Programming & Constraints

**Movement Pattern**:
One of six biomechanical categories (`Squat`, `Hinge`, `Push`, `Pull`, `Core`, `Cardio`) used to balance selection, match swaps, and drive **Warmup Protocol** and **Part A (Strength)** pairing.
_Avoid_: Muscle group, body part

**Gym Profile**:
A named equipment preset (built-in or athlete-saved, up to 20 custom profiles) that switches the active equipment toggles in one tap across Config and **Workout Critique**.
_Avoid_: Gear preset, equipment template

**Injury Filter**:
An athlete-selected joint or body-area exclusion (`Shoulders`, `Knees`, `Back`) that removes movements tagged with aggravating mechanics.
_Avoid_: Safety toggle, restriction

**Clash Tag**:
A fatigue-overlap tag (`shoulders`, `legs`, `grip`, `core`, `overhead`) prevented from repeating on consecutive exercises in a **WOD**.
_Avoid_: Fatigue group, conflict label

**Skill Substitution**:
Automatic equipment-aware replacement of a high-skill movement with an accessible progression for **Scaled** or **Beginner** workouts before scoring or rep scaling.
_Avoid_: Regression, downgrade

**Workout Critique**:
An offline 0–100 diagnostic audit of any generated, custom, or logged workout covering time-cap pacing, movement balance, fatigue clashes, equipment/injury safety, and **Weekly Load**, paired with one-tap auto-fixes.
_Avoid_: AI review, workout rating

**Weekly Load**:
A rolling 7-day summary of logged training sessions, days trained, push/pull balance, per-pattern volume, and consecutive-day fatigue hotspots.
_Avoid_: Weekly stats, fatigue score

## Workout Formats

**AMRAP**:
As Many Rounds As Possible within a fixed time cap. Work is variable; time is fixed.

**RFT**:
Rounds For Time. Number of rounds (`2–8`) is computed from the selected movements' estimated round time against the time cap; athlete races the clock.

**EMOM**:
Every Minute on the Minute. A new minute-long work interval begins every 60 seconds (work capped to ≤40s per minute), with rounds equal to the duration in minutes.

**Chipper**:
A single high-rep sequential round scaled to fit the time cap where all reps of each movement are completed before advancing.

**Tabata**:
High-intensity interval training alternating 20 seconds of all-out max reps and 10 seconds of rest. Duration sets total intervals (8 rounds at the 4-minute minimum; 2 rounds per minute up to the 20-minute cap).

**Ladder**:
A format whose rep target follows an ascending, descending, or pyramid scheme shared across countable movements and fitted to the time cap, difficulty, and movement count.

**Death By**:
A minute-interval format for 1 scalable movement starting at 1 rep in minute 1 and adding 1 rep every minute until time expires (capped at 15 minutes solo, 20 minutes in **Partner Edition**) or the athlete cannot finish within the minute.

## Difficulty Scale

**Rx**:
Prescribed standard difficulty using 100% volume, no **Skill Substitutions**, and a cap of 2 very-high-intensity movements per WOD.

**Scaled**:
Intermediate difficulty reducing numeric reps to 80%, applying **Skill Substitutions**, and excluding very-high-intensity movements.

**Beginner**:
Entry difficulty reducing numeric reps to 60% (with capped jump-rope counts), applying **Skill Substitutions**, and excluding very-high-intensity or unsubstitutable high-skill movements.

## Timer & Tracking

**Timer Phase**:
The active state of an interval clock: `pre` (10-second countdown), `work`, `rest` (**Tabata** only), or `finished`.

**Checkpoint**:
A persisted snapshot of an in-progress **WOD** timer or **Strength Mode** session enabling exact elapsed-time catch-up after backgrounding or app restart.
_Avoid_: Autosave, timer cache

**1RM**:
Estimated one-repetition maximum weight for a lift, calculated via the Epley formula and used to derive 50%–100% training percentages.

**Lift PR**:
A recorded personal-best lift entry storing weight, reps, unit (`kg`/`lbs`), estimated **1RM**, and date.

**Plate Loader**:
A per-side Olympic barbell loading breakdown against a standard 20 kg or 45 lb bar, reporting loaded total and any unfillable remainder.

**Logbook**:
The local record of completed **WOD** and **Strength Mode** results, personal records, KPI totals, **Weekly Load** telemetry, and saved **Workout Blueprints**.
_Avoid_: Journal, feed
