# Blender Authoring & Packing Pipeline (`tools/blender/`)

Workflow for upgrading the mannequin mesh, polishing/retargeting exercises in Blender, and packing runtime `.glb` assets for Filament. See [`docs/ANIMATION_RIG_CONTRACT.md`](../../docs/ANIMATION_RIG_CONTRACT.md) for the canonical 21-bone `+Z`-forward A-pose spec.

## Prerequisites (Run on `ubuntu-5900x`)

- Blender 4.x (`blender` in `PATH`)
- `git-lfs` (`art/**/*.blend` and `art/**/*.glb` are tracked via Git LFS; runtime `app/src/main/assets/animations/` stays in standard git)

## 1. Open an Exercise for Polishing

```bash
blender --python tools/blender/open_exercise_scene.py -- art/animations/dynamic_core/tgu.glb
```

Sets up the dark studio background (`#090B0E`), bone names/axes, and `Side (0°)` / `3/4 (32°)` / `Front (86°)` cameras.

### Authoring Rules
- Keep all **21 deforming bone names** and **6 `Prop_*` node names** unchanged (`CanonicalRigNames`).
- Keep `metallicFactor = 0.0` on `Mat_Body`, `Mat_Joint`, and `Mat_Accent`.
- Use `Child Of` or `Copy Transforms` constraints for hand-held props; `pack_gltf_assets.py` bakes them on export.
- Mark phase transitions and teaching frame with Blender timeline markers:
  - `PHASE:<PhaseKey>:cue=<idx>` (e.g. `PHASE:BOTTOM:cue=1`, `PHASE:LOCKOUT:cue=2`)
  - `TEACHING_FRAME`

## 2. Pack Back Into Android Runtime Assets

```bash
blender -b --python tools/blender/pack_gltf_assets.py -- --pack dynamic_core --mark-authored tgu russian_twist
```

This merges edited clips onto the canonical `art/rig/mannequin.glb` armature, updates `manifest.json` (`provenance = "AUTHORED"` so the Kotlin bootstrap exporter refuses to overwrite them), and writes `app/src/main/assets/animations/packs/<pack>.glb`.

## 3. Validate Round-Trip & Run JVM Integrity Gate

```bash
./tools/blender/validate_roundtrip.sh art/animations/dynamic_core/tgu.glb
./gradlew :app:testDebugUnitTest --tests "com.wodgen.ultimate.engine.animation.gltf.GltfAssetIntegrityTest"
```

## 4. Batch-Render `224×224` WebP Thumbnails (Phase 5)

```bash
blender -b --python tools/blender/render_thumbnails.py
```

Outputs `app/src/main/assets/animations/thumbs/<exerciseId>.webp`.

## High-Priority Blender Polish Queue

Moves previously constrained by 2.5D sagittal projection (highest visual payoff first):
1. `russian_twist` (rotational torso twist + cross-body sweep)
2. `tgu` (multi-plane supine -> post -> half-kneel -> stand)
3. `side_plank`, `copenhagen_plank`, `windshield_wiper` (full 3D body roll / frontal leg sweep)
4. `bear_crawl`, `inchworm`, `renegade` (quadruped locomotion & alternating limbs)
5. `snatch_bb`, `pwr_clean`, `split_jerk_bb`, `thruster_bb` (dynamic Olympic lifts)
