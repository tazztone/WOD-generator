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

## 3. Eliminating Acceleration Jerk Spikes (`> 0.09–0.16 m/step²`)

Two primary causes:
1. **`HOLD -> BALLISTIC` cliff**: `SegmentEasing.BALLISTIC` starts with very high
   initial slope right after zero velocity (`HOLD`), producing a single-frame
   acceleration spike at the keyframe boundary (seen on `cluster`, `wall_ball`,
   `jumping_jack`, `burpee`, `bbjo`).
   - **Fix**: Replace `BALLISTIC` with `EASE_IN_OUT` or `EASE_OUT` (or insert a
     short ramp keyframe), and for loop-seam velocity kinks (`jumping_jack`
     `EASE_IN -> BALLISTIC` across `t = 0.00`), ensure both sides of `t = 0.00`
     decelerate/accelerate smoothly with a brief landing absorption window.
2. **Near-straight-arm 2-bone IK singularity**: When `dist(shoulder, handTarget)`
   approaches `upperArm + forearm` (`~0.58m`), tiny hand-target changes snap the
   elbow laterally (`sdlhp_kb` `0.276m/step²`, `devil_press`, `snatch_*`).
   - **Fix**: Keep hand targets `>= 3–5cm` inside max arm reach during fast
     transitions, or add an intermediate keyframe with consistent `armBendDir`.

## 4. `bodyRollDeg = -90°` (Side Plank / Copenhagen Plank)

In `StageCamera3D.kt` (`MutablePose3D.liftFrom`), `bodyRollDeg` rotates `(Y, Z)`
around the world X axis centered on `hipCenter.y`:
- With `bodyRollDeg = -90f`, local `+Z` rotates into world `+Y` (skyward), and
  local `-Z` rotates into world `-Y` (downward toward floor).
- **Pitfall**: Setting 2D `shoulderAngle = -8°` puts the hand `0.58m` ahead of
  the shoulder along `+X` (past the top of the head!), and then adding
  `nearHandZOffset` / `farHandZOffset` stretches the arms diagonally past the head.
- **Fix**: Keep the 2D arm positions near `shoulder.x` (e.g., via hand targets
  or vertical 2D angles whose rotated `Y`/`Z` places the supporting arm straight
  underneath the shoulder at floor `y ≈ 0.04m` and the top arm cleanly upward or
  resting on the top hip). Use `--debug-hud` to inspect exact world coordinates.

## 5. Viewport Framing (`heightFillRatio < 0.34`)

Floor and low-profile exercises (`back_extension`, `glute_bridge`, `flutter_kick`,
`superman`, `l_sit`) often look small because `viewport.maxY` is much taller than
the athlete's peak Y.
- Tighten `viewport = WorldRect(minX, minY, maxX, maxY)` so `maxY` leaves
  `~0.25–0.35m` headroom above the highest joint/prop, targeting `45–60%` height
  fill while keeping `minEdgeMarginRatio >= 0.02` (checked automatically by
  `allSpecsFitViewportIncludingEquipmentExtents`).

## 6. Surface-Aware Contact Dots & Form Guides (`StageSceneRenderer3D.kt`)

Already implemented in Phase 1:
- `isFootPointOnSurface(pt, prop)` & `isHandOnSupportSurface(hand, prop)` prevent
  floating volt dots on airborne feet/hands and lifted rear heels.
- `Contact.BAR_ON_FLOOR` is height-gated to `barbellCenter.y <= plateRadius + 0.08f`.
- `FormGuide.BAR_PATH_LINE` anchors over the barbell/chest on benched barbells
  and respects `viewport.maxY` on bent-over rows.
- `FormGuide.PLANK_ALIGNMENT` fades out automatically at Front (`86°`) yaw.
