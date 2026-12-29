# Blender Authoring & Packing Pipeline (`tools/blender/`)

Workflow for upgrading the sculpted mannequin mesh, fixing prop materials/grips, authoring complex 3D moves, reframing cameras, packing runtime `.glb` assets for Google Filament, and batch-baking WebP thumbnails. See [`docs/ANIMATION_RIG_CONTRACT.md`](../../docs/ANIMATION_RIG_CONTRACT.md) for the canonical 21-bone `+Z`-forward A-pose spec.

## Prerequisites

- Blender 4.x (`blender` in `PATH`) and Python 3
- `git-lfs` (`art/**/*.blend` and `art/**/*.glb` are tracked via Git LFS; runtime `app/src/main/assets/animations/` stays in standard git)

## Scripts Overview

| Script | Responsibility |
| --- | --- |
| `gltf_lib.py` | Shared glTF 2.0 binary reader/writer, canonical 21-bone + 6-prop-node contract, FK evaluator, and deterministic GLB canonicalizer (`RigRoot` at `nodes[0]`, frozen IBMs, stripped distal `translation`/`scale`, hemisphere-continuous quaternions). |
| `build_mannequin.py` | Reproducibly sculpts and smooth-skins `art/rig/mannequin.glb` (~2,896 tris, 0 degenerate faces, 0 opposing normals, integrated brow visor, trapezius/clavicle shrug skinning, 17 `metallicFactor = 0.0` PBR materials: 3 base + 14 anatomical `Mat_Muscle_*` heatmap zones). |
| `fix_props_and_grips.py` | Repairs prop triangle winding (`kettlebell.glb`, `med_ball.glb`), upgrades satin gunmetal prop materials + `Mat_Accent` dumbbell collars + sleek `1.45 m` `studio_floor.glb`, and fixes systemic perpendicular palm grip axes across all dumbbell/kettlebell clips. |
| `build_machine_props.py` | Builds 5 studio-grade 3D machine prop `.glb` assets (`assault_bike.glb`, `rower.glb`, `skierg.glb`, `sled.glb`, `ghd.glb`) for all 6 machine moves and clears misleading `PLANK_ALIGNMENT` guides on quadruped/bent-knee moves. |
| `author_complex_moves.py` | Parametric 3D analytical 2-bone IK + singularity-free bend-plane + forearm pronation/supination solver authoring true multi-plane moves (`arnold_press`, `bb_shrug`, `russian_twist`, `tgu`, `side_plank`, `bear_crawl`, `box_step_over`, `box_jump_over`, and the 9 barbell Olympic lifts) into `art/animations/<pack>/<id>.glb`. |
| `pack_gltf_assets.py` | Merges `.glb`/`.blend` clips onto `art/rig/mannequin.glb`, preserves both `RigRoot` and all `Prop_*` NLA tracks, updates `manifest.json` (`provenance = "AUTHORED"`), and writes canonical runtime packs (`--pack <key>` or `--pack all`). |
| `reframe_cameras.py` | Computes tight 3D cycle bounding-box framing across all 150 clips in `manifest.json`, with active-region crop/zoom (mid-thigh/hips up) for standing upper-body isolations. |
| `render_thumbnails.py` | Headless Cycles CPU (`24 spp`) batch renderer baking all 150 `224×224` WebP thumbnails with attached props, matte studio shadow disc, Volt accent tinting, and tight teaching-frame auto-framing. |
| `open_exercise_scene.py` | Opens a `.glb` clip interactively in Blender with studio lighting and Side (`0°`) / 3/4 (`32°`) / Front (`86°`) cameras. |
| `validate_roundtrip.sh` | Verifies Blender import/re-export preserves all 21 deforming bones, frozen IBMs (`<= 1e-4`), clip names, and `metallicFactor == 0.0`. |

## Common Commands

### 1. Rebuild Mannequin & Repack All 15 Packs
```bash
python3 tools/blender/build_mannequin.py
python3 tools/blender/pack_gltf_assets.py --pack all
```

### 2. Author & Pack Complex Moves (`--mark-authored`)
```bash
python3 tools/blender/author_complex_moves.py --group all
python3 tools/blender/pack_gltf_assets.py --pack strength_gym --mark-authored arnold_press bb_shrug
python3 tools/blender/pack_gltf_assets.py --pack dynamic_core --mark-authored russian_twist tgu
python3 tools/blender/pack_gltf_assets.py --pack plank_iso --mark-authored side_plank
python3 tools/blender/pack_gltf_assets.py --pack locomotion --mark-authored bear_crawl
python3 tools/blender/pack_gltf_assets.py --pack olympic --mark-authored snatch_bb pwr_snatch hang_pwr_snatch clean_bb pwr_clean hang_pwr_clean
python3 tools/blender/pack_gltf_assets.py --pack push_inverted --mark-authored split_jerk_bb push_jerk_bb
python3 tools/blender/pack_gltf_assets.py --pack press_push --mark-authored thruster_bb
```

### 3. Reframe Cameras & Re-Bake All 150 WebP Thumbnails
```bash
python3 tools/blender/reframe_cameras.py
blender -b --python-exit-code 1 --python tools/blender/render_thumbnails.py
```

### 4. Validate Round-Trip & Run JVM Integrity Gate
```bash
./tools/blender/validate_roundtrip.sh art/rig/mannequin.glb
./gradlew :app:testDebugUnitTest --tests "com.wodgen.ultimate.engine.animation.gltf.GltfAssetIntegrityTest"
```
