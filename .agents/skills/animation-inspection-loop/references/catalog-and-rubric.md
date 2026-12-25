# Animation Catalog Map, Rubric & Wave Queue

## 14 Family Packs (113 Specs)

All animation pack files live under `app/src/main/java/com/wodgen/ultimate/engine/animation/`:

| Pack Key | File | Count | Status |
|---|---|---:|---|
| `lunge_box` | `LungeBoxSquatAnimations.kt` | 10 | Completed (`99.2/100`; `cluster` `0.091` jerk + `0.029m` `ik_reach_clamp` INFO) |
| `cardio_plyo` | `CardioPlyoAnimations.kt` | 2 | Completed (`100.0/100`; 2/2 clean) |
| `core_floor` | `CoreFloorAnimations.kt` | 3 | Completed (`100.0/100`; 3/3 clean) |
| `push_inverted` | `PushInvertedAnimations.kt` | 9 | Completed (`100.0/100`; 9/9 clean) |
| `plank_iso` | `PlankIsometricAnimations.kt` | 11 | Completed (`99.6/100`; 10/11 clean, 0 WARN; `plank_reach` `0.039m` INFO) |
| `locomotion` | `LocomotionJumpAnimations.kt` | 16 | Completed (`100.0/100`; 16/16 clean) |
| `olympic` | `OlympicHingeAnimations.kt` | 12 | Completed (`98.5/100`; new `ik_reach_clamp`: `sl_deadlift` `0.081m` WARN, `clean_bb`/`pwr_clean` `0.029m` INFO) |
| `dynamic_core` | `DynamicCoreAnimations.kt` | 12 | Completed (`99.7/100`; new `ik_reach_clamp`: `medball_slam` `0.024m` INFO) |
| `gymnastics_skills` | `GymnasticsSkillsAnimations.kt` | 5 | Remaining — Batch 3 (`98.4/100`) |
| `hinge_row` | `HingeRowAnimations.kt` | 10 | Remaining — Batch 3 (`97.0/100`) |
| `machine_cardio` | `MachineCardioAnimations.kt` | 4 | Remaining — Batch 3 (`95.5/100`) |
| `squat` | `SquatAnimations.kt` | 7 | Remaining — Batch 3 (`100.0/100`; visual/cue sweep) |
| `pull_gymnastics` | `PullGymnasticsAnimations.kt` | 6 | Remaining — Batch 3 (`100.0/100`; visual/cue sweep) |
| `press_push` | `PressPushAnimations.kt` | 6 | Remaining — Batch 3 (`100.0/100`; visual/cue sweep) |

Shared core files:
- `StageSceneRenderer3D.kt` — shared Compose + JVM 3D renderer (contacts, form guides, limbs, torso, head)
- `StagePropsRenderer3D.kt` — all 14 prop renderers
- `StageCamera3D.kt` — `MutablePose3D.liftFrom`, `torsoTwistDeg`, `bodyRollDeg`, 3D projection
- `KinematicsEvaluator.kt` — anchor modes, 2-bone IK, easing, motion path sampling
- `AnimationQualityReport.kt` — non-blocking `AnimationQualityScorer`
- `AnimationAudit.kt` — hard CI collision/floor/continuity audit
- `app/src/main/assets/exercise_guide_en.json` — source of the 3 coaching cues printed on every sheet

---

## 5-Point Visual Critique Rubric

Evaluate every contact sheet (`sheets/<pack>/<id>.png`) across all 3 rows (`Side 0°`, `3/4`, `Front 86°`) and all 6 phase columns:

1. **Biomechanics**
   - Knees and elbows bend anatomically (zero flamingo/ostrich hyperextension inversions).
   - Spine remains neutral on hinges/squats/planks (avoid sharp lumbar/neck kinks).
   - Limbs clear `PlyoBox`, `Wall`, `Bench`, `Barbell`, and `MachineRig` without clipping.
   - Weight stays plausibly balanced over the base of support.
2. **Cue Alignment**
   - Each column's pose visibly demonstrates the printed `C1`/`C2`/`C3` coaching cue underneath it.
   - Example: if C1 says "Press back flat against the wall", the torso must actually touch the wall.
3. **Silhouette (3 Angles)**
   - Readable in Side (`0°`), 3/4 (default yaw), and Front (`86°`).
   - Props (`Dumbbell`, `Kettlebell`, `Barbell`, `MedBall`, `JumpRope`, `Rings`) attach naturally without tangling or disappearing into the torso.
4. **Motion Path, Guides & Contacts**
   - Driver dot & dotted arc accurately trace the primary joint/barbell.
   - `FormGuide` (`SQUAT_DEPTH_LINE`, `PLANK_ALIGNMENT`, `BAR_PATH_LINE`, `CHIN_OVER_BAR`) reinforces form without floating off-target or cluttering Front view.
   - Contact tags (`FEET_FLAT`, `HEELS_PINNED`, `TOES_PINNED`, `HANDS_PINNED`, `BAR_ON_FLOOR`) are only active while actually touching the surface.
5. **Polish & Framing**
   - Athlete fills roughly `42–70%` of viewport height (`heightFillRatio`) without crowding edges (`minEdgeMarginRatio >= 0.02`).
   - `teachingFrameT` (used on pack overviews & paused thumbnails) shows the exercise's iconic signature pose, not a generic upright stand.
   - Loop seam (`t = 0.999 -> 0.000`) has zero visible pop or velocity reversal.

---

## Recommended Remaining Wave Queue (6 Packs, 38 Specs)

Completed so far: `lunge_box` (10), `cardio_plyo` (2), `core_floor` (3), `push_inverted` (9), `plank_iso` (11), `locomotion` (16), `olympic` (12), `dynamic_core` (12) = **8 packs / 75 specs**.
Run `captures/anim-inspect/report.md` before Batch 3 to confirm exact live scores (including `ik_reach_clamp`).

### Final Batch 3 — `hinge_row`, `gymnastics_skills`, `machine_cardio`, `squat`, `pull_gymnastics`, `press_push` (38 specs)
- `hinge_row` (10): `sdlhp_kb` elbow IK singularity spike (`0.276m/step² @ t=0.30`); `dl_bb` & `pendlay_row` `BAR_ON_FLOOR` active on pull-off keyframe; full 3-angle visual audit of all 10 specs.
- `gymnastics_skills` (5): `l_sit` (`30%` height) framing; `renegade` minor `l_hand_pin` INFO (`0.031m @ t=0.53`); visually audit `bmu`, `rmu`, `rope_climb`.
- `machine_cardio` (4): `row` `r_hand` `ik_reach_clamp` (`0.050m @ t=0.28` WARN), `sled_drag` `ik_reach_clamp` (`0.044m @ t=0.00` INFO), `ski` `r_elbow` jerk (`0.156 @ t=0.10` INFO); visually audit `bike` too.
- `squat` (7), `pull_gymnastics` (6), `press_push` (6): full 3-angle visual/cue sweep beyond math scores (and optional 1-line tweak on `cluster` in `LungeBoxSquatAnimations.kt` lowering `0.091` jerk below `0.090`).
