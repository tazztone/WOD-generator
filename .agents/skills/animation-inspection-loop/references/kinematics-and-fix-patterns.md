# Kinematics Conventions & Proven Fix Patterns

Reference for editing `*Animations.kt` and shared `engine/animation/` files cleanly on the first attempt.

## 1. Contact-Tag Segment Semantics (Most Common Bug!)

In `KinematicsEvaluator.evaluateInto(...)`, `pose.activeContacts` comes from the
**starting keyframe** `a` of the active interval `[a.t, b.t)`.

- **Bug pattern**: Putting `Contact.BAR_ON_FLOOR`, `Contact.HANDS_PINNED`, or
  `Contact.FEET_FLAT` on the **launch/pull-off keyframe** leaves that contact
  active across the entire upward movement `[launch.t, next.t)`!
- **Fix pattern**: Keep the contact tag on the **hold** keyframe (`0.00 -> 0.10`
  `HOLD`), and remove it on the **transition** keyframe (`0.10 -> 0.26`):
  ```kotlin
  Keyframe(0.00f, floorSetup, SegmentEasing.HOLD, setOf(Contact.FEET_FLAT, Contact.BAR_ON_FLOOR)),
  Keyframe(0.10f, floorSetup, SegmentEasing.EASE_IN_OUT, setOf(Contact.FEET_FLAT)), // bar leaves floor here!
  ```
- Same rule applies to jump takeoffs (`emptySet()` on takeoff keyframe) and
  `situp` (`curlContacts` on `t = 0.14f`, leaving `HANDS_PINNED` only on `[0.00, 0.14)`
  and `[0.88, 1.00)` supine holds).
- **Exact keyframe boundary behavior**: `KinematicsEvaluator.evaluateInto` scans
  `for (i in 0 until kfs.size - 1)` with `if (t >= kfs[i].t && t <= kfs[i + 1].t)`,
  so an exact boundary timestamp `t == kfs[i + 1].t` selects the **preceding**
  interval `i` (and its `kfs[i].contacts`!). If a `PhaseWindow.inspectT` or
  `teachingFrameT` lands exactly on a landing keyframe `t` (e.g., `bbjo` `LAND`
  at `0.68f`), shift the keyframe slightly earlier (e.g., `0.675f`) so the
  inspected frame reads the landed interval's contacts.

## 2. `FREE_ROOT_HIP` Leg Angles & Anatomical Knee-Bend Rule

In `AnchorMode.FREE_ROOT_HIP` (`KinematicsEvaluator.kt`), leg angles are **world
polar degrees** (`0° = +X forward`, `-90° = straight down`, `-180° = -X backward`):
- `knee = hip + thigh * (cos(thighRelAngle), sin(thighRelAngle))`
- `ankle = knee + shin * (cos(shinAngle), sin(shinAngle))`
- Default skeleton lengths: `thigh = 0.44f`, `shin = 0.43f`, `ankleHeight = 0.08f`.
- **Anatomical knee rule** (for an athlete facing `+X`): the knee flexes
  backward, meaning **`shinAngle <= thighRelAngle`** (e.g., `thigh = -66°`,
  `shin = -168°`). If `shinAngle > thighRelAngle` by `> 18°`, the knee bends
  **backwards like an ostrich** and trips `AnimationQualityScorer`'s `bendFlips` check!
- **Box clearance rule** (e.g., `box_step_over`): When stepping across a
  `PlyoBox(x0..x1, height = h)`, ensure intermediate keyframe sweeps keep
  `ankle.y > h + 0.03f` until `heel.x` is horizontally past `x1 + 0.06f` (or
  before `x0 - 0.06f`), otherwise `AnimationAudit` fails `[plyobox_*_heel]`.
- **Floor-reach check (`dist(shoulder, hand) <= 0.58m`)**: In hinged
  floor-hand poses (`squatHands`, `kickBack` on `burpee`/`bbjo`), verify
  `hypot(handTargetX - shoulderX, handTargetY - shoulderY) <= 0.58f`
  (`upperArm 0.30m + forearm 0.28m`, ideally `<= 0.54m`). If `anchorY` is too
  high or the torso too upright, 2-bone IK silently clamps the hand short of
  the floor, causing floating hands/feet and elbow snap jerk (flagged by
  `AnimationQualityScorer`'s `ik_reach_clamp` check).
- **Linear-knee-interpolation midpoint floor dip**: In `FREE_ROOT_HIP`,
  linearly interpolating between straight legs (`-90/-90`) and bent knees
  (`-26/-124`) alongside linear `anchorY` creates a `~0.07m` midpoint foot dip
  below the floor (`broad_jump`, `burpee_broad_jump`, `shuttle_run`,
  `devil_press`). Insert a midpoint keyframe with a slightly higher `anchorY`
  (e.g., `+0.06–0.08m`) to keep feet cleanly above `y = 0`.

## 3. Eliminating Acceleration Jerk Spikes (`> 0.09–0.16 m/step²`)

Three primary causes:
1. **Easing velocity discontinuities at keyframe boundaries**:
   - Note that in `KinematicsEvaluator.kt`, `SegmentEasing.BALLISTIC` is
     identical to `SegmentEasing.EASE_OUT` (`1f - (1f - u) * (1f - u)`), which
     starts with `2x` initial slope right after zero velocity (`HOLD`) — causing
     single-frame takeoff cliffs (`cluster`, `wall_ball`, `jumping_jack`,
     `burpee`, `bbjo`).
   - Similarly, `EASE_IN` (`u * u`) running straight into `HOLD` arrives at `2x`
     slope and stops dead, causing landing acceleration spikes (`burpee` `0.104`,
     `bbjo` `0.151`/`0.098`). Replace with `EASE_IN_OUT` on the descent.
   - `EASE_IN -> EASE_OUT` across a midpoint is only C1-continuous when **both**
     angle delta and segment duration are balanced across the midpoint (exact
     cause of `situp`'s `0.113` hand jerk).
   - For loop-seam velocity kinks (`jumping_jack` `EASE_IN -> BALLISTIC` across
     `t = 0.00`), ensure both sides of `t = 0.00` decelerate/accelerate smoothly
     with a brief landing absorption window.
2. **Near-straight-arm 2-bone IK singularity**: When `dist(shoulder, handTarget)`
   approaches `upperArm + forearm` (`~0.58m`), tiny hand-target changes snap the
   elbow laterally (`sdlhp_kb` `0.276m/step²`, `devil_press`, `snatch_*`).
   - **Fix**: Keep hand targets `>= 3–5cm` inside max arm reach during fast
     transitions, or add an intermediate keyframe with consistent `armBendDir`.
3. **Unreachable floor-hand targets**: See `FREE_ROOT_HIP` floor-reach check
   above (`<= 0.54–0.58m` from shoulder to hand).
4. **`lerpAngle` shortest-arc wraparound on overhead swings**: `KinematicsEvaluator`
   interpolates angles along the shortest signed delta (`[-180°, +180°]`). Jumping
   directly from `-160°` to `+8°` (e.g., `ghd_situp`) wraps `+168°` downward
   under the torso instead of overhead! Insert an intermediate overhead waypoint
   (e.g., `+70°`) so the swing passes cleanly through `+90°`.

## 4. 3D Lateral & Rolled Poses (`bodyRollDeg`, `lateralAbduction`)

- **`lateralAbduction` widens BOTH legs and arms**: In `StageCamera3D.kt`,
  `stanceZ = stanceHalfWidth + abd * 0.24f` and `gripZ = gripHalfWidth + abd * 0.30f`.
  For supine poses that need wide anchored arms with legs glued together (e.g.,
  `windshield_wiper`), keep `lateralAbduction = 0f` and set `gripHalfWidth`
  and `stanceHalfWidth` directly in `LateralProfile`.
- **`bodyRollDeg = -90°` (Side Plank / Copenhagen Plank)**:
  In `StageCamera3D.kt` (`MutablePose3D.liftFrom`), `bodyRollDeg` performs a rigid
3D roll (`rollAroundAxisXY`) around the spine's longitudinal X-Y axis
(`hipCenter -> shoulderCenter`) rather than strictly horizontal world X:
- Local transverse `+Z` rotates upward into the body's normal `n = (-uy, ux)`
  (skyward), and local 2D perpendicular `dn` rotates into `-worldZ` (so belly,
  head visor, and feet with `footAngle = lumbarAngle - 90°` face forward `+Z`
  toward the viewer).
- Because the roll follows the spine axis, setting a diagonal 2D line (e.g.,
  `lumbarAngle = 15.5f`, `thighRelAngle = shinAngle = -164.5f` on `side_plank`)
  keeps the rolled body straight in X-Y while grounding the bottom foot near
  `y = 0.02m`.
- When `abs(bodyRollDeg) > 45f` and `Contact.HANDS_PINNED` is active,
  `StageCamera3D.kt` automatically stacks the bottom supporting elbow directly
  beneath the bottom shoulder on the floor (`y >= 0.025m`) with the forearm
  resting flat forward along `+Z`, preserving exact `upperArm`/`forearm` lengths
  across Side `0°`, 3/4, and Front `86°` (keep `farHandZOffset = 0f` and bottom
  shoulder `y <= 0.325m` so the elbow stays planted).
- For `copenhagen_plank`, note that `AnimationAudit` checks `PlyoBox` clearance
  in 2D `poseBuf`, so keep `anchorY >= box.height + 0.14f` with horizontal legs.

## 5. Viewport Framing (`heightFillRatio < 0.34`)

Floor and low-profile exercises (`back_extension`, `glute_bridge`, `flutter_kick`,
`superman`, `l_sit`) often look small because `viewport.maxY` is much taller than
the athlete's peak Y.
- `AnimationQualityScorer` flags small framing only when **both**
  `heightFill < 0.34f` AND `widthFill < 0.58f`, so true 4:1 horizontal holds
  like forearm `plank` aren't falsely penalized.
- Tighten `viewport = WorldRect(minX, minY, maxX, maxY)` so `maxY` leaves
  `~0.25–0.35m` headroom above the highest joint/prop, targeting `45–60%` height
  fill while keeping `minEdgeMarginRatio >= 0.02`.
- Always check **both** framing unit tests in `ExerciseAnimationTest.kt`:
  - `allSpecsFitViewportIncludingEquipmentExtents`
  - `motionPathDataHasValidPointsPeakAndDirectionWithinViewport` (tightening
    `viewport.maxX` can clip `toe`/`hand` motion-path bounds before
    `minEdgeMarginRatio` triggers).

## 6. Surface-Aware Contact Dots & Form Guides (`StageSceneRenderer3D.kt`)

Already implemented in Phase 1:
- `isFootPointOnSurface(pt, prop)` & `isHandOnSupportSurface(hand, prop)` prevent
  floating volt dots on airborne feet/hands and lifted rear heels.
- `Contact.BAR_ON_FLOOR` is height-gated to `barbellCenter.y <= plateRadius + 0.08f`.
- `FormGuide.BAR_PATH_LINE` anchors over the barbell/chest on benched barbells
  and respects `viewport.maxY` on bent-over rows.
- `FormGuide.PLANK_ALIGNMENT` fades out automatically at Front (`86°`) yaw.

## 7. Tooling & Report Schema Notes

- `captures/anim-inspect/report.json` has a **top-level JSON array** of
  summaries (not `{ "exercises": [...] }`) with flat keys: `exerciseId`,
  `pack` (not `packName`), `score`, `maxAccelJerkM`, `loopGapM`,
  `loopVelSeamM`, `contactDriftM`, `bendFlips`, `airborneContactFrames`,
  `heightFill`, `minEdgeMargin`, and `findings`.
- In fresh git worktrees (which lack gitignored `local.properties`),
  `./scripts/inspect-animations.sh` auto-exports
  `ANDROID_HOME=/home/tazztone/Android/Sdk`, while standalone
  `./gradlew assembleDebug` / `./gradlew testDebugUnitTest` still needs
  `ANDROID_HOME=/home/tazztone/Android/Sdk` exported (or `local.properties`).
