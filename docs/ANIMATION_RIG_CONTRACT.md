# Canonical glTF 2.0 Animation Rig Contract

**Rig Version:** `1`  
**Manifest Schema Version:** `1`  
**Single Source of Truth for:** Kotlin bootstrap exporter (`app/src/test/.../gltf/`), Android Filament runtime (`app/src/main/.../ui/animation3d/`), and Blender authoring/packing scripts (`tools/blender/`).  
**Kotlin Constants:** [`GltfAnimationManifest.kt`](../app/src/main/java/com/wodgen/ultimate/engine/animation/gltf/GltfAnimationManifest.kt) (`CanonicalRigNames`).

---

## 1. Coordinate System & Units

All glTF 2.0 assets (`.glb`), Blender exports, and Filament runtime transforms use **glTF 2.0 native right-handed coordinates**:

| Axis | Meaning |
| --- | --- |
| `+Y` | Up (gravity is `-Y`; studio floor plane is `y = 0.0`) |
| `+Z` | Forward (athlete faces `+Z` in canonical rest pose) |
| `+X` | Athlete's Left (`-X` is Athlete's Right; right-hand rule `+X × +Y = +Z`) |

- **Linear units:** meters (`1.0` unit = `1.0 m`).
- **Rotations in glTF:** unit quaternions `[x, y, z, w]`.
- **Rotations in `manifest.json`:** degrees where suffixed `Deg`.

### One-Time Legacy Coordinate Conversion

The legacy sagittal kinematics engine (`AnimationModels.kt` / `MutablePose3D`) uses right-handed `+X` forward, `+Y` up, `+Z` athlete's right.  
Conversion happens **once** inside `BootstrapGltfExporter` (`-90°` rotation about `+Y`, determinant `+1`):

```text
x_gltf = -z_legacy
y_gltf =  y_legacy
z_gltf =  x_legacy
```

Inverse mapping (used by `GltfAssetIntegrityTest` FK parity verification against `MutablePose3D`):

```text
x_legacy =  z_gltf
y_legacy =  y_gltf
z_legacy = -x_gltf
```

Runtime Filament code and Blender scenes operate strictly in native glTF space and never apply this conversion.

---

## 2. Canonical 21-Bone Deforming Humanoid Rig

The skinned mannequin (`art/rig/mannequin.glb`) uses **exactly 21 deforming humanoid bones** in a VRM/Mixamo-compatible hierarchy under `RigRoot`.

### Rest Pose (Canonical A-Pose)

- Athlete stands upright facing `+Z`, feet parallel at `x = ±0.105 m` (`LateralProfile.hipHalfWidth`), toes resting on `y = 0.000 m`.
- Arms abducted down **`35°` below horizontal** (`cos 35° = 0.819152`, `sin 35° = 0.573576`) in the `XY` plane, palms facing inward (`-X` for left palm, `+X` for right palm).
- Every deforming bone has **identity local rotation** `q = [0, 0, 0, 1]` and **unit scale** `[1, 1, 1]` in rest pose.
- Bone lengths match `Skeleton` defaults (`thigh = 0.44`, `shin = 0.43`, `ankleHeight = 0.08`, `toeForward = 0.17`, `lowerSpine = 0.25`, `upperSpine = 0.27`, `neck = 0.10`, `headOffset = 0.11`, `upperArm = 0.30`, `forearm = 0.28`, `hipHalfWidth = 0.105`, `shoulderHalfWidth = 0.185`).
- Inverse Bind Matrices (IBMs) are frozen in `art/rig/mannequin.glb` and must remain identical (`<= 1e-4` elementwise) across Blender round-trips.

### Hierarchy & Exact A-Pose Rest-Pose Offsets (meters)

| # | Bone Name | Parent | Local Offset `[dx, dy, dz]` | World Rest `[x, y, z]` | `Skeleton` Derivation |
| --- | --- | --- | --- | --- | --- |
| 1 | `Hips` | `RigRoot` | `[0.000000, 0.950000, 0.000000]` | `[0.000000, 0.950000, 0.000000]` | `ankleHeight + shin + thigh` (`0.08 + 0.43 + 0.44`) |
| 2 | `Spine` | `Hips` | `[0.000000, 0.250000, 0.000000]` | `[0.000000, 1.200000, 0.000000]` | `lowerSpine = 0.25` |
| 3 | `Chest` | `Spine` | `[0.000000, 0.270000, 0.000000]` | `[0.000000, 1.470000, 0.000000]` | `upperSpine = 0.27` |
| 4 | `Neck` | `Chest` | `[0.000000, 0.100000, 0.000000]` | `[0.000000, 1.570000, 0.000000]` | `neck = 0.10` |
| 5 | `Head` | `Neck` | `[0.000000, 0.110000, 0.000000]` | `[0.000000, 1.680000, 0.000000]` | `headOffset = 0.11` (crown at `1.785` with `headRadius = 0.105`) |
| 6 | `UpperLeg_L` | `Hips` | `[+0.105000, 0.000000, 0.000000]` | `[+0.105000, 0.950000, 0.000000]` | `+hipHalfWidth` |
| 7 | `LowerLeg_L` | `UpperLeg_L` | `[0.000000, -0.440000, 0.000000]` | `[+0.105000, 0.510000, 0.000000]` | `-thigh` |
| 8 | `Foot_L` | `LowerLeg_L` | `[0.000000, -0.430000, 0.000000]` | `[+0.105000, 0.080000, 0.000000]` | `-shin` |
| 9 | `Toes_L` | `Foot_L` | `[0.000000, -0.080000, +0.170000]` | `[+0.105000, 0.000000, +0.170000]` | `-ankleHeight`, `+toeForward` |
| 10 | `UpperLeg_R` | `Hips` | `[-0.105000, 0.000000, 0.000000]` | `[-0.105000, 0.950000, 0.000000]` | `-hipHalfWidth` |
| 11 | `LowerLeg_R` | `UpperLeg_R` | `[0.000000, -0.440000, 0.000000]` | `[-0.105000, 0.510000, 0.000000]` | `-thigh` |
| 12 | `Foot_R` | `LowerLeg_R` | `[0.000000, -0.430000, 0.000000]` | `[-0.105000, 0.080000, 0.000000]` | `-shin` |
| 13 | `Toes_R` | `Foot_R` | `[0.000000, -0.080000, +0.170000]` | `[-0.105000, 0.000000, +0.170000]` | `-ankleHeight`, `+toeForward` |
| 14 | `Shoulder_L` | `Chest` | `[+0.055000, 0.000000, 0.000000]` | `[+0.055000, 1.470000, 0.000000]` | Clavicle medial root |
| 15 | `UpperArm_L` | `Shoulder_L` | `[+0.130000, 0.000000, 0.000000]` | `[+0.185000, 1.470000, 0.000000]` | `0.055 + 0.130 = +shoulderHalfWidth` (`0.185`) |
| 16 | `LowerArm_L` | `UpperArm_L` | `[+0.245746, -0.172073, 0.000000]` | `[+0.430746, 1.297927, 0.000000]` | `upperArm (0.30) @ -35°` |
| 17 | `Hand_L` | `LowerArm_L` | `[+0.229363, -0.160601, 0.000000]` | `[+0.660108, 1.137326, 0.000000]` | `forearm (0.28) @ -35°` |
| 18 | `Shoulder_R` | `Chest` | `[-0.055000, 0.000000, 0.000000]` | `[-0.055000, 1.470000, 0.000000]` | Clavicle medial root |
| 19 | `UpperArm_R` | `Shoulder_R` | `[-0.130000, 0.000000, 0.000000]` | `[-0.185000, 1.470000, 0.000000]` | `-(0.055 + 0.130) = -shoulderHalfWidth` (`-0.185`) |
| 20 | `LowerArm_R` | `UpperArm_R` | `[-0.245746, -0.172073, 0.000000]` | `[-0.430746, 1.297927, 0.000000]` | `upperArm (0.30) @ -35°` |
| 21 | `Hand_R` | `LowerArm_R` | `[-0.229363, -0.160601, 0.000000]` | `[-0.660108, 1.137326, 0.000000]` | `forearm (0.28) @ -35°` |

---

## 3. Prop Attachment Nodes (6 Non-Deforming Nodes)

Six empty transform nodes are direct children of `RigRoot` (siblings of `Hips`). They are **strictly excluded** from `skin.joints` and carry zero vertex weights:

| Node Name | Intended Attachment |
| --- | --- |
| `Prop_Barbell` | Barbell shaft center (shaft aligned along `±X`) |
| `Prop_Hand_R` | Right-hand implement (single-arm or dual DB/KB) |
| `Prop_Hand_L` | Left-hand implement (dual DB/KB) |
| `Prop_Free` | Centered two-hand or free-flight implement (med ball, goblet/swing KB, jump rope) |
| `Prop_Ring_R` | Right gymnastic ring grip/center |
| `Prop_Ring_L` | Left gymnastic ring grip/center |

At runtime, Filament loads shared prop `.glb` assets from `app/src/main/assets/animations/props/` and parents their root entities to the corresponding `Prop_*` node via `TransformManager.setParent(propRoot, propAnchorEntity)`. Static environment props (bench, plyo box, wall, pull-up bar, dip bars, abmat, climbing rope, cardio machines, `studio_floor.glb`) use `attachNode = null` with explicit world transforms in `manifest.json`.

---

## 4. Animation Channel & Playback Contract

1. **Translation channels:** Permitted **ONLY** on `Hips` and the 6 `Prop_*` nodes. Distal deforming bones (`Spine`, `Chest`, `Neck`, `Head`, legs, arms) must **never** carry `translation` tracks (prevents bone stretch and cuts clip payload ~45%).
2. **Rotation channels:** Unit quaternions `[x, y, z, w]` on deforming bones and animated `Prop_*` nodes.
3. **Scale channels:** Forbidden on deforming bones (must remain `[1, 1, 1]`).
4. **Hemisphere continuity:** Consecutive quaternion keyframes must satisfy `dot(q_prev, q_curr) >= 0` to prevent 360° slerp pops.
5. **Interpolation:** `LINEAR` (slerp for rotations in glTF 2.0).
6. **Loop closure:** World joint positions at `t = 0` and `t = durationSec` must match within `<= 5 mm` (`0.005 m`).
7. **Clip lookup by name:** Every glTF `animation.name` equals `<exerciseId>` (e.g. `air_squat`, `kb_swing`, `tgu`). Runtime resolves clips strictly via `Animator.getAnimationName(i) == clipName` — **never** by integer index.
8. **Clean clip switching:** Before applying a different clip on a shared pack `FilamentAsset`, runtime resets all 21 bone and 6 prop node local transforms to bind/rest pose so un-keyed channels never leak across clips.

---

## 5. Material & Shading Contract

The mannequin mesh uses **17 named PBR materials** (3 base materials + 14 anatomical muscle-zone heatmap materials):

| Material Name | Role | `metallicFactor` | Target `roughnessFactor` | Base Color |
| --- | --- | --- | --- | --- |
| `Mat_Body` | Non-muscle neutral body shell (head, neck, hands, feet, front shins) | `0.0` | `0.62` | Neutral studio slate `[0.62, 0.67, 0.75]` |
| `Mat_Joint` | Articulated joint accents (knees, elbows, ankles, wrists, shoulders, brow visor) | `0.0` | `0.52` | Darker contrast tone `[0.12, 0.16, 0.22]` |
| `Mat_Accent` | Legacy trim slot (belt/collar/cuffs on mannequin; collars/hubs on equipment props) | `0.0` | `0.62` (mannequin) / `0.44` (props) | Neutral body-matched slate `[0.62, 0.67, 0.75]` on mannequin (dimmed `[0.38, 0.42, 0.50]` when heatmap ON); neutral satin gunmetal `[0.32, 0.37, 0.45]` on props |
| `Mat_Muscle_<key>` (×14) | Sculpted muscle-zone primitives (`chest`, `shoulders`, `rear_delts`, `traps`, `upper_back`, `lats`, `biceps`, `triceps`, `forearms`, `core`, `glutes`, `quads`, `hamstrings`, `calves`) | `0.0` | `0.62` | Default `[0.62, 0.67, 0.75]`, `emissiveFactor = [0, 0, 0]`; tinted at runtime for muscle heatmap |

- **`metallicFactor = 0.0` invariant:** Keep all mannequin and prop PBR materials non-metallic so diffuse/roughness shading stays consistent across studio IBL and directional key/fill/rim lights.
- **Seamless boundary vertices:** Smooth normals and skin weights are computed across the unified mannequin mesh *before* partitioning into the 17 primitives, ensuring untargeted zones and `Mat_Accent` shade seamlessly into `Mat_Body` with zero visible facet seams. Every pack must preserve all 17 distinct material indices across its mesh primitives (never deduplicate by material factors).
- **Zero competing neon accents on the 3D subject:** Runtime does **not** tint `Mat_Accent` with mode accent colors (Volt/Strength). Mannequin `Mat_Accent` tracks `Mat_Body` albedo and `roughnessFactor = 0.62` (zero emissive) so collar, belt, and wrist-cuff bands disappear seamlessly, while equipment prop `Mat_Accent` is locked to neutral satin gunmetal (`[0.32, 0.37, 0.45]`, roughness `0.44`). Active primary (crimson) and secondary (gold) muscle heatmaps are the sole vivid chromatic signals on the 3D athlete.
- **sRGB → linear conversion (`MuscleHeatmapPalette.srgbToLinear`):** Convert sRGB swatch channels `c ∈ [0, 1]` before passing linear RGB factors to Filament PBR uniforms:

```text
linear(c) = c / 12.92                        if c <= 0.04045
          = ((c + 0.055) / 1.055) ^ 2.4      otherwise
```

---

## 6. Blender Timeline Markers & Source-of-Truth Provenance

### Timeline Markers

Blender authoring scenes encode phase timing and teaching-frame metadata directly on the action/scene timeline so `tools/blender/pack_gltf_assets.py` exports them into `manifest.json`:

- `PHASE:<PhaseKey>:cue=<idx>` — starts a phase window at the marker's normalized time `t = frame / totalFrames`. `<PhaseKey>` must match `com.wodgen.ultimate.engine.animation.PhaseKey` (e.g. `PHASE:BOTTOM:cue=1`). Omit `:cue=<idx>` or use `:cue=none` when no cue is highlighted.
- `TEACHING_FRAME` — marks the canonical thumbnail / teaching pose frame (`teachingFrameT = frame / totalFrames`).

### Provenance & Ownership Rules

Every clip entry in `app/src/main/assets/animations/manifest.json` declares `provenance`:

| Provenance | Source of Truth | Exporter Behavior |
| --- | --- | --- |
| `BOOTSTRAP` | Legacy Kotlin `ExerciseAnimationSpec` | `BootstrapGltfExporter` may regenerate `art/animations/<pack>/<id>.glb` and packed runtime output. |
| `AUTHORED` | Blender source `art/animations/<pack>/<id>.blend` / `.glb` | `BootstrapGltfExporter` **refuses to overwrite** (hard error/skip unless explicit `--force-overwrite-authored`). |

### Storage Split

- `art/` (`art/rig/mannequin.glb`, `art/props/*.glb`, `art/animations/<pack>/<id>.blend|.glb`) is tracked via **Git LFS** (CI keeps `lfs: false`).
- `app/src/main/assets/animations/` (deduplicated runtime packs, shared props, `manifest.json`) is committed in **standard git** so Android builds remain self-contained without Blender.
