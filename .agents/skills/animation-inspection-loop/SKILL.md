---
name: animation-inspection-loop
description: >-
  Run the offline 1:1 visual inspection, biomechanical triage, and iterative
  improvement loop for the 150 pure-Kotlin 3D exercise animations in WOD-generator.
  Use when auditing, debugging, or polishing exercise animations, form guides,
  props, contact dots, framing, or animation quality tests across the 15 family packs.
---

# 3D Animation Inspection & Improvement Loop

Use this skill to systematically inspect, fix, and verify the 150 pure-Kotlin 3D
exercise animations in `app/src/main/java/com/wodgen/ultimate/engine/animation/`
without needing an emulator or committed binary media.

## Non-Negotiable Invariants

1. **Pure-Kotlin engine**: Every file under
   `app/src/main/java/com/wodgen/ultimate/engine/` must contain zero `android.*`
   or `androidx.*` imports (enforced by
   `engineAnimationPackageContainsZeroAndroidOrComposeImports`).
2. **Never commit `captures/`**: All generated PNGs, MP4s, and triage reports
   live under gitignored `captures/anim-inspect/`. Always check `git status -s`
   before committing.
3. **Hard audit gate**: `./gradlew testDebugUnitTest` must pass with **0 hard
   audit failures** (`AnimationAudit`) and **0 primitive overflows** across all
   150 specs.
4. **Fix at the highest-leverage layer first**: If multiple exercises share a
   visual quirk (form guide, contact dot, prop geometry, camera framing), fix it
   once in `StageSceneRenderer3D.kt`, `StagePropsRenderer3D.kt`,
   `StageCamera3D.kt`, or `KinematicsEvaluator.kt` before editing individual specs.

## Standard Pack-by-Pack Loop

Work **one pack at a time** (or a wave of 2–3 related packs, ~10–30 specs).

### Step 1 — Triage & Select Pack
Run the full catalog triage report and pack overviews if `captures/anim-inspect/report.md` is stale:
```bash
./scripts/inspect-animations.sh --all --report --overview
```
Read `captures/anim-inspect/report.md` and pick the highest-priority remaining
pack. See [references/catalog-and-rubric.md](./references/catalog-and-rubric.md)
for the complete 14-pack map and wave queue.

### Step 2 — Snapshot Baseline Before Editing
Always snapshot the pack's contact sheets **before** editing code so `--diff`
produces stacked BEFORE/AFTER sheets:
```bash
./scripts/inspect-animations.sh --pack <pack_key> --sheets --snapshot
```
> Notes:
> - **Fresh git worktrees**: `local.properties` is gitignored, so direct
>   `./gradlew` runs in a fresh worktree fail with `SDK location not found`
>   unless `ANDROID_HOME=/home/tazztone/Android/Sdk` is exported (or
>   `local.properties` is copied/created with `sdk.dir=/home/tazztone/Android/Sdk`).
>   `./scripts/inspect-animations.sh` auto-exports `ANDROID_HOME=/home/tazztone/Android/Sdk`
>   when `local.properties` and `ANDROID_HOME`/`ANDROID_SDK_ROOT` are unset.
> - **Sandbox**: On machines where `~/.gradle` is outside the sandbox, run Gradle /
>   `./scripts/inspect-animations.sh` with sandbox bypass if it fails with
>   `Read-only file system` on `.gradle/*.lck`.

### Step 3 — Visually Inspect Every Contact Sheet
Read `captures/anim-inspect/sheets/<pack_key>/<exercise_id>.png` in parallel
batches of 5 (`MediaResolution: medium`). **Do not rely on `report.md` scores
alone** — specs scoring `100/100` can still have visual, silhouette, prop, or
cue-alignment flaws (e.g., misplaced form guides or stiff poses).

Critique each sheet against the 5-point rubric in
[references/catalog-and-rubric.md](./references/catalog-and-rubric.md):
1. **Biomechanics** (anatomical bends, spine neutrality, prop clearance, balance)
2. **Cue Alignment** (each phase matches its printed coaching cue from `exercise_guide_en.json`)
3. **Silhouette** (readable across Side `0°`, 3/4, and Front `86°`)
4. **Motion Path & Guides** (accurate driver arc, form guide placement, surface-accurate contact dots)
5. **Polish** (viewport fill `~42–70%`, representative `teachingFrameT`, seamless loop)

### Step 4 — Apply Fixes
Consult [references/kinematics-and-fix-patterns.md](./references/kinematics-and-fix-patterns.md)
for exact coordinate conventions, contact-segment semantics, `FREE_ROOT_HIP` knee
angles, `bodyRollDeg`, and jerk-smoothing recipes.

Edit the shared renderer/evaluator first if systemic; otherwise edit the pack's
`*Animations.kt` file.

### Step 5 — Verify Tests, Diffs, and MP4 Motion Feel
Run unit tests, debug APK build, before/after diffs, and synced 3-angle MP4s for
any dynamic/timing-sensitive edited specs:
```bash
./gradlew testDebugUnitTest assembleDebug
./scripts/inspect-animations.sh --pack <pack_key> --report --sheets --diff --mp4
```
> Notes on `inspect-animations.sh` flags:
> - The script passes task-level `--rerun` to `:app:testDebugUnitTest` (skipping
>   redundant full recompiles), and combining modes (`--report --sheets --diff --mp4`)
>   in a single invocation avoids extra test passes.
> - `--ids` overrides `--pack` (`elif` precedence), so they cannot be combined
>   in one call. Use `--pack <pack_key> --report --sheets --diff` for a full
>   pack, and a separate `--ids <edited_dynamic_ids> --mp4` only when you want
>   MP4 clips for a subset of IDs.
Then visually verify:
- Every modified spec's `captures/anim-inspect/diffs/<id>_diff.png` (`MediaResolution: medium`)
- Generated `captures/anim-inspect/clips/<id>.mp4` (`ContentLayers: ["frames"]`, `FPS: 2`, `MediaResolution: low`; use `FPS: 6–8` for fast cycles `< 1200ms` like `bike`) to confirm smooth `1x` motion, clean rebounds, and seamless loop closure.
- Re-run `--all --report --overview` after a wave to confirm pack average and catalog score improvement, and check `captures/anim-inspect/packs/<pack_key>_overview.png`.

### Step 6 — Commit Per Pack / Wave
Verify `git status -s` shows only intended Kotlin/test edits (zero `captures/` files)
and commit with conventional format:
```bash
git add <edited_files>
git commit -m "feat(animation): polish <pack_key> pack (<summary>)"
```

## Final Phase — Graduated CI Gates (Active)

Deterministic quality invariants from `AnimationQualityScorer` are enforced as
hard JUnit assertions in
`app/src/test/java/com/wodgen/ultimate/engine/animation/ExerciseAnimationTest.kt`
(`animationQualityScorerEvaluatesAllSpecsAcrossAllFifteenPacks`):
- Zero hard audit findings (`hardFindingCount == 0`, including 3D `PlyoBox` clearance)
- All-joint 3D loop closure `< 0.03m` (`maxLoopJointGapMeters < 0.03f`)
- Loop-seam velocity continuity `< 0.09m/step` (`loopVelocitySeamMeters < 0.09f`)
- Zero limb bend-sign inversions (`bendFlipCount == 0`)
- Zero `Wall` / `Bench` prop penetrations (`maxPropWallBenchPenMeters <= 0.02f`)
- Zero airborne contact-tag frames (`airborneContactFrames == 0`)
- Stationary foot-contact drift check across `FEET_PINNED_FK`, `SEATED_HIP_ANCHOR`, and continuous-foot `FREE_ROOT_HIP` specs
- Anatomical ROM & 3D bone integrity: knee hyperextension `<= 8°` / flexion `<= 158°`, elbow flexion `<= 158°` / 3D reverse bend `<= 14°`, ankle `[8°, 145°]`, hip hyperextension `<= 48°`, 3D shoulder ROM, and 3D bone stretch `<= 16%`
- Auto-fitted viewports via `StageCamera3D.autoFitViewport()` in `ExerciseAnimationCatalog`
- Zero `WARN` / `CRITICAL` quality findings across all 150 specs

Optionally run `./scripts/adb-reinstall.sh` on a connected Android device to
spot-check real Compose playback on the most heavily edited animations.

## CLI Quick Reference (`./scripts/inspect-animations.sh`)

- Selection: `--all` | `--pack <csv>` | `--ids <csv>` (`--ids` overrides `--pack`)
- Modes (combine in one call to avoid extra `--rerun-tasks` passes): `--report`, `--overview`, `--sheets`, `--snapshot`, `--diff`, `--mp4`
- Options: `--fps <n>` (default `24`), `--debug-hud` (overlays hip/knee/head Y coords), `--out-dir <path>`
