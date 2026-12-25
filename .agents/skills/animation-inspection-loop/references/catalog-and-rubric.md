# Animation Catalog Map, Rubric & Wave Queue

## 14 Family Packs (113 Specs)

All animation pack files live under `app/src/main/java/com/wodgen/ultimate/engine/animation/`:

| Pack Key | File | Count | Status |
|---|---|---:|---|
| `lunge_box` | `LungeBoxSquatAnimations.kt` | 10 | Completed (`99.6/100`; minor `cluster` `0.091` lowering INFO optional) |
| `cardio_plyo` | `CardioPlyoAnimations.kt` | 2 | Completed (`100.0/100`; 2/2 clean) |
| `core_floor` | `CoreFloorAnimations.kt` | 3 | Completed (`100.0/100`; 3/3 clean) |
| `push_inverted` | `PushInvertedAnimations.kt` | 9 | Completed (`100.0/100`; 9/9 clean) |
| `plank_iso` | `PlankIsometricAnimations.kt` | 11 | Completed (`99.6/100`; 10/11 clean, 0 WARN; `plank_reach` `0.039m` INFO) |
| `locomotion` | `LocomotionJumpAnimations.kt` | 16 | Remaining — Wave 1 (`94.3/100`) |
| `olympic` | `OlympicHingeAnimations.kt` | 12 | Remaining — Wave 2 (`93.7/100`) |
| `dynamic_core` | `DynamicCoreAnimations.kt` | 12 | Remaining — Wave 2 (`98.8/100`) |
| `gymnastics_skills` | `GymnasticsSkillsAnimations.kt` | 5 | Remaining — Wave 2 (`98.4/100`) |
| `hinge_row` | `HingeRowAnimations.kt` | 10 | Remaining — Wave 3 (`97.0/100`) |
| `machine_cardio` | `MachineCardioAnimations.kt` | 4 | Remaining — Wave 3 (`99.0/100`) |
| `squat` | `SquatAnimations.kt` | 7 | Remaining — Wave 3 (`100.0/100`; visual/cue sweep) |
| `pull_gymnastics` | `PullGymnasticsAnimations.kt` | 6 | Remaining — Wave 3 (`100.0/100`; visual/cue sweep) |
| `press_push` | `PressPushAnimations.kt` | 6 | Remaining — Wave 3 (`100.0/100`; visual/cue sweep) |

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

## Recommended Remaining Wave Queue (9 Packs, 78 Specs)

Completed so far: `lunge_box` (10), `cardio_plyo` (2), `core_floor` (3), `push_inverted` (9), `plank_iso` (11) = **5 packs / 35 specs**.
Run `captures/anim-inspect/report.md` before each wave to confirm exact live scores.

### Wave 1 — `locomotion` (16 specs)
- `jumping_jack`: loop-seam velocity kink (`0.122m/step @ t=0.00`), hand jerk (`0.118`).
- `broad_jump`, `burpee_broad_jump`, `lateral_hop`, `pogo_jump`, `inchworm`, `run`, `shuttle_run`: airborne `FEET_FLAT` contact tags + takeoff/landing jerk (`0.111–0.154`).
- Visually audit `du`, `su`, `jumprope_crossover`, `high_knees`, `butt_kicks`, `stair_climb`, `bear_crawl`, `mtn_climber`.

### Wave 2 — `olympic`, `dynamic_core`, `gymnastics_skills` (29 specs)
- `clean_bb`, `pwr_clean`, `snatch_bb`, `pwr_snatch`: remove `BAR_ON_FLOOR` from pull-off keyframe; smooth `snatch_bb` (`0.143`), `snatch_db` (`0.148`), `db_clean` (`0.094`), `db_snatch_hang` (`0.099`) elbow jerk.
- `devil_press`: airborne `FEET_FLAT` (48 frames) + `r_elbow` jerk (`0.167 @ t=0.53`).
- `tgu`: clear `HANDS_PINNED` on standing/overhead keyframes (65 frames).
- `l_sit` (`30%` height): tighten `viewport` height fill; visually check `glute_bridge` & `back_extension` framing as well.
- `ghd_situp`: smooth `r_hand` jerk (`0.159 @ t=0.26`).
- `ab_rollout`: verify whether `FormGuide.PLANK_ALIGNMENT` cutting across bent knees should switch to `FormGuide.NONE`.
- `renegade`: minor `l_hand_pin` INFO (`0.031m @ t=0.53`), visually verify row trajectory & dumbbell clearance.
- Visually audit remaining specs (`sl_deadlift`, `single_leg_glute_bridge`, `leg_raise`, `reverse_crunch`, `tuck_crunch`, `russian_twist`, `windshield_wiper`, `dragon_flag`, `side_bend_db`, `medball_slam`, `farmers_walk`, `bmu`, `rmu`, `rope_climb`).

### Wave 3 — `hinge_row`, `machine_cardio`, `squat`, `pull_gymnastics`, `press_push` (33 specs)
- `sdlhp_kb`: fix elbow IK singularity spike (`0.276m/step² @ t=0.30`).
- `dl_bb` & `pendlay_row`: remove `BAR_ON_FLOOR` from pull-off keyframe.
- `ski`: smooth `r_elbow` jerk (`0.156 @ t=0.10`).
- Optional 1-line tweak on `cluster` (`LungeBoxSquatAnimations.kt`) lowering `r_elbow` jerk from `0.091` below `0.090`.
- Full 3-angle visual sweep of `squat` (7), `pull_gymnastics` (6), `press_push` (6), `hinge_row` (10), `machine_cardio` (4) for visual/cue polish beyond math scores.
