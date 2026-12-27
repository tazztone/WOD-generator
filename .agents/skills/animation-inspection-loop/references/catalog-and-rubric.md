# Animation Catalog Map, Rubric & Wave Queue

## 15 Family Packs (150 Specs)

All animation pack files live under `app/src/main/java/com/wodgen/ultimate/engine/animation/`:

| Pack Key | File | Count | Status |
|---|---|---:|---|
| `lunge_box` | `LungeBoxSquatAnimations.kt` | 11 | Completed (`100.0/100`; 11/11 clean) |
| `cardio_plyo` | `CardioPlyoAnimations.kt` | 3 | Completed (`100.0/100`; 3/3 clean) |
| `core_floor` | `CoreFloorAnimations.kt` | 3 | Completed (`100.0/100`; 3/3 clean) |
| `push_inverted` | `PushInvertedAnimations.kt` | 12 | Completed (`100.0/100`; 12/12 clean) |
| `plank_iso` | `PlankIsometricAnimations.kt` | 11 | Completed (`100.0/100`; 11/11 clean) |
| `locomotion` | `LocomotionJumpAnimations.kt` | 16 | Completed (`100.0/100`; 16/16 clean) |
| `olympic` | `OlympicHingeAnimations.kt` | 15 | Completed (`100.0/100`; 15/15 clean) |
| `dynamic_core` | `DynamicCoreAnimations.kt` | 12 | Completed (`100.0/100`; 12/12 clean) |
| `gymnastics_skills` | `GymnasticsSkillsAnimations.kt` | 5 | Completed (`100.0/100`; 5/5 clean) |
| `hinge_row` | `HingeRowAnimations.kt` | 13 | Completed (`100.0/100`; 13/13 clean) |
| `machine_cardio` | `MachineCardioAnimations.kt` | 5 | Completed (`100.0/100`; 5/5 clean) |
| `squat` | `SquatAnimations.kt` | 8 | Completed (`100.0/100`; 8/8 clean) |
| `pull_gymnastics` | `PullGymnasticsAnimations.kt` | 6 | Completed (`100.0/100`; 6/6 clean) |
| `press_push` | `PressPushAnimations.kt` | 8 | Completed (`100.0/100`; 8/8 clean) |
| `strength_gym` | `StrengthGymAnimations.kt` | 22 | Completed (`100.0/100`; 22/22 clean) |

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

## Catalog Completion Status (15/15 Packs, 150/150 Specs Complete)

All **15 family packs (150/150 specs)** have been visually audited across Side (`0°`), 3/4, and Front (`86°`), polished, auto-fitted via `StageCamera3D.autoFitViewport()`, and verified against graduated CI quality gates:
- **Catalog average**: `100.0 / 100` (`150/150` zero-finding clean, `0 INFO`, `0 WARN`, `0 CRITICAL`, `0 hard audit failures`).
- **Maintenance workflow**: When adding a new exercise or editing any `*Animations.kt` or shared renderer file, run `./gradlew testDebugUnitTest` (enforcing the graduated CI gates) and `./scripts/inspect-animations.sh --ids <edited_ids> --report --sheets --mp4` to visually verify all 3 angles before committing.
