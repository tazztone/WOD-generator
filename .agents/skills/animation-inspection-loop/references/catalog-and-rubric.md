# Animation Catalog Map, Rubric & Wave Queue

## 14 Family Packs (113 Specs)

All animation pack files live under `app/src/main/java/com/wodgen/ultimate/engine/animation/`:

| Pack Key | File | Count | Status |
|---|---|---:|---|
| `lunge_box` | `LungeBoxSquatAnimations.kt` | 10 | Completed (`100.0/100`; 10/10 clean) |
| `cardio_plyo` | `CardioPlyoAnimations.kt` | 2 | Completed (`100.0/100`; 2/2 clean) |
| `core_floor` | `CoreFloorAnimations.kt` | 3 | Completed (`100.0/100`; 3/3 clean) |
| `push_inverted` | `PushInvertedAnimations.kt` | 9 | Completed (`100.0/100`; 9/9 clean) |
| `plank_iso` | `PlankIsometricAnimations.kt` | 11 | Completed (`99.6/100`; 10/11 clean, 0 WARN; `plank_reach` `0.039m` INFO from returning-hand pin-latch) |
| `locomotion` | `LocomotionJumpAnimations.kt` | 16 | Completed (`100.0/100`; 16/16 clean) |
| `olympic` | `OlympicHingeAnimations.kt` | 12 | Completed (`100.0/100`; 12/12 clean) |
| `dynamic_core` | `DynamicCoreAnimations.kt` | 12 | Completed (`100.0/100`; 12/12 clean) |
| `gymnastics_skills` | `GymnasticsSkillsAnimations.kt` | 5 | Completed (`100.0/100`; 5/5 clean) |
| `hinge_row` | `HingeRowAnimations.kt` | 10 | Completed (`100.0/100`; 10/10 clean) |
| `machine_cardio` | `MachineCardioAnimations.kt` | 4 | Completed (`100.0/100`; 4/4 clean) |
| `squat` | `SquatAnimations.kt` | 7 | Completed (`100.0/100`; 7/7 clean) |
| `pull_gymnastics` | `PullGymnasticsAnimations.kt` | 6 | Completed (`100.0/100`; 6/6 clean) |
| `press_push` | `PressPushAnimations.kt` | 6 | Completed (`100.0/100`; 6/6 clean) |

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

## Catalog Completion Status (14/14 Packs, 113/113 Specs Complete)

All **14 family packs (113/113 specs)** have been visually audited across Side (`0°`), 3/4, and Front (`86°`), polished, and verified against graduated CI quality gates:
- **Catalog average**: `100.0 / 100` (`112/113` zero-finding clean, `0 WARN`, `0 CRITICAL`, `0 hard audit failures`; sole remaining `INFO` is `plank_reach` `0.039m` descending-hand latch).
- **Maintenance workflow**: When adding a new exercise or editing any `*Animations.kt` or shared renderer file, run `./gradlew testDebugUnitTest` (enforcing the graduated CI gates) and `./scripts/inspect-animations.sh --ids <edited_ids> --report --sheets --mp4` to visually verify all 3 angles before committing.
