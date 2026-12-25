# Animation Catalog Map, Rubric & Wave Queue

## 14 Family Packs (113 Specs)

All animation pack files live under `app/src/main/java/com/wodgen/ultimate/engine/animation/`:

| Pack Key | File | Count | Status |
|---|---|---:|---|
| `lunge_box` | `LungeBoxSquatAnimations.kt` | 10 | Polished in pilot (`99.6/100`; minor `cluster` `0.091` lowering INFO optional) |
| `cardio_plyo` | `CardioPlyoAnimations.kt` | 2 | Wave 1 |
| `locomotion` | `LocomotionJumpAnimations.kt` | 16 | Wave 1 |
| `push_inverted` | `PushInvertedAnimations.kt` | 9 | Wave 2 |
| `plank_iso` | `PlankIsometricAnimations.kt` | 11 | Wave 2 |
| `core_floor` | `CoreFloorAnimations.kt` | 3 | Wave 2 |
| `olympic` | `OlympicHingeAnimations.kt` | 12 | Wave 3 |
| `dynamic_core` | `DynamicCoreAnimations.kt` | 12 | Wave 3 |
| `gymnastics_skills` | `GymnasticsSkillsAnimations.kt` | 5 | Wave 3 |
| `hinge_row` | `HingeRowAnimations.kt` | 10 | Wave 4 |
| `machine_cardio` | `MachineCardioAnimations.kt` | 4 | Wave 4 |
| `squat` | `SquatAnimations.kt` | 7 | Wave 4 |
| `pull_gymnastics` | `PullGymnasticsAnimations.kt` | 6 | Wave 4 |
| `press_push` | `PressPushAnimations.kt` | 6 | Wave 4 |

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

## Recommended Remaining Wave Queue

Run `captures/anim-inspect/report.md` before each wave to confirm exact live scores.

### Wave 1 — `cardio_plyo`, `locomotion` (18 specs)
- `jumping_jack`: loop-seam velocity kink (`0.122m/step @ t=0.00`), hand jerk (`0.118`).
- `tuck_jump`: airborne `FEET_FLAT` + `foot_pin` drift (`0.644m`).
- `box_jump`, `broad_jump`, `burpee_broad_jump`, `lateral_hop`, `pogo_jump`, `inchworm`, `run`, `shuttle_run`: airborne `FEET_FLAT` contact tags + takeoff jerk (`0.109–0.154`).
- Visually audit `du`, `su`, `jumprope_crossover`, `high_knees`, `butt_kicks`, `stair_climb`, `bear_crawl`, `mtn_climber`.

### Wave 2 — `push_inverted`, `plank_iso`, `core_floor` (23 specs)
- `side_plank` & `copenhagen_plank`: fix 3D arm orientation under `bodyRollDeg = -90°` (arms currently project forward past head instead of stacking vertically under/above shoulder) + `side_plank` floating foot height (`min foot y = 0.31m`).
- `wall_walk`: `r_toe` penetrates `Wall` by `0.021m @ t=0.82`.
- `situp`: `HANDS_PINNED` active during `0.14 -> 0.28` curl-up swing (`13 frames`) + `r_hand` jerk (`0.113`).
- `burpee` & `bbjo`: airborne `FEET_FLAT` tags + `0.156–0.157` jerk.
- `flutter_kick` (`29%`) & `superman` (`33%`): tighten `viewport` height fill.
- `plank_reach`, `plank_shoulder_tap`, `plank`: inspect supporting-hand stability vs lifting-hand trajectory (`r_hand_pin` drift).
- Visually audit `bench_press`, `push_jerk_bb`, `hspu`, `hswalk`, `ring_dip`, `dip_bar`, `hollow_rock`, `dead_bug`, `bird_dog`, `bicycle_crunch`, `weighted_situp`, `v_up`.

### Wave 3 — `olympic`, `dynamic_core`, `gymnastics_skills` (29 specs)
- `clean_bb`, `pwr_clean`, `snatch_bb`, `pwr_snatch`: remove `BAR_ON_FLOOR` from pull-off keyframe; smooth `snatch_bb` (`0.143`) & `snatch_db` (`0.148`) elbow jerk.
- `devil_press`: airborne `FEET_FLAT` (48 frames) + `r_elbow` jerk (`0.167 @ t=0.53`).
- `tgu`: clear `HANDS_PINNED` on standing/overhead keyframes (65 frames).
- `glute_bridge` (`28%`), `back_extension` (`27%`), `l_sit` (`31%`): tighten `viewport` height fill.
- `ghd_situp`: smooth `r_hand` jerk (`0.159 @ t=0.26`).
- `ab_rollout`: verify whether `FormGuide.PLANK_ALIGNMENT` cutting across bent knees should switch to `FormGuide.NONE`.
- `renegade`: inspect supporting-hand stability (`r_hand_pin` `0.178m`).
- Visually audit remaining specs (`db_clean`, `db_snatch_hang`, `sl_deadlift`, `single_leg_glute_bridge`, `leg_raise`, `reverse_crunch`, `tuck_crunch`, `russian_twist`, `windshield_wiper`, `dragon_flag`, `side_bend_db`, `medball_slam`, `farmers_walk`, `bmu`, `rmu`, `rope_climb`).

### Wave 4 — `hinge_row`, `machine_cardio`, `squat`, `pull_gymnastics`, `press_push` (33 specs)
- `sdlhp_kb`: fix elbow IK singularity spike (`0.276m/step² @ t=0.30`).
- `dl_bb` & `pendlay_row`: remove `BAR_ON_FLOOR` from pull-off keyframe.
- `ski`: smooth `r_elbow` jerk (`0.157 @ t=0.10`).
- Optional 1-line tweak on `cluster` (`LungeBoxSquatAnimations.kt`) lowering `r_elbow` jerk from `0.091` below `0.090`.
- Full 3-angle visual sweep of `squat` (7), `pull_gymnastics` (6), `press_push` (6), `hinge_row` (10), `machine_cardio` (4) for visual/cue polish beyond math scores.
