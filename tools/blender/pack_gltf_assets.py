"""
Headless Blender packer for WOD Gen glTF 2.0 animations.
Merges edited `.blend`/`.glb` clips in `art/animations/<pack>/` onto the canonical
`art/rig/mannequin.glb` armature, parses `PHASE:` / `TEACHING_FRAME` timeline markers,
marks edited clips `provenance = "AUTHORED"` in `manifest.json`, and writes the
deduplicated runtime pack `app/src/main/assets/animations/packs/<pack>.glb`.

Usage:
  blender -b --python tools/blender/pack_gltf_assets.py -- --pack squat --mark-authored air_squat
"""

import argparse
import json
import os
import re
import sys

import bpy  # type: ignore

MARKER_PHASE_RE = re.compile(r"^PHASE:([A-Z0-9_]+)(?::cue=(\d+|none))?$")


def parse_args() -> argparse.Namespace:
    argv = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else []
    parser = argparse.ArgumentParser(description="Pack Blender-authored glTF animations for WOD Gen.")
    parser.add_argument("--pack", required=True, help="Family pack key (e.g. squat, dynamic_core)")
    parser.add_argument(
        "--mark-authored",
        nargs="*",
        default=[],
        help="Exercise IDs edited in Blender to mark provenance=AUTHORED",
    )
    parser.add_argument(
        "--repo-root",
        default=os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..")),
        help="Repository root directory",
    )
    return parser.parse_args(argv)


def extract_timeline_markers(scene, start_frame: int, end_frame: int):
    """Extracts PHASE:<Key>:cue=<idx> and TEACHING_FRAME markers from Blender timeline."""
    span = max(1, end_frame - start_frame)
    raw_phases = []
    teaching_t = None

    for m in sorted(scene.timeline_markers, key=lambda x: x.frame):
        t = max(0.0, min(1.0, (m.frame - start_frame) / float(span)))
        if m.name == "TEACHING_FRAME":
            teaching_t = t
            continue
        match = MARKER_PHASE_RE.match(m.name.strip())
        if match:
            phase_key = match.group(1)
            cue_raw = match.group(2)
            cue_idx = None if (cue_raw is None or cue_raw == "none") else int(cue_raw)
            raw_phases.append((t, phase_key, cue_idx))

    if not raw_phases:
        return None, teaching_t

    windows = []
    for i, (start_t, phase_key, cue_idx) in enumerate(raw_phases):
        end_t = raw_phases[i + 1][0] if i + 1 < len(raw_phases) else 1.0
        inspect_t = round((start_t + end_t) * 0.5, 4)
        windows.append(
            {
                "startT": round(start_t, 4),
                "endT": round(end_t, 4),
                "phaseKey": phase_key,
                "inspectT": inspect_t,
                "cueIndex": cue_idx,
            }
        )
    return windows, teaching_t


def main() -> None:
    args = parse_args()
    repo_root = os.path.abspath(args.repo_root)
    mannequin_path = os.path.join(repo_root, "art", "rig", "mannequin.glb")
    pack_art_dir = os.path.join(repo_root, "art", "animations", args.pack)
    pack_out_path = os.path.join(
        repo_root, "app", "src", "main", "assets", "animations", "packs", f"{args.pack}.glb"
    )
    manifest_path = os.path.join(repo_root, "app", "src", "main", "assets", "animations", "manifest.json")

    if not os.path.exists(mannequin_path):
        raise SystemExit(f"Missing canonical mannequin: {mannequin_path}")
    if not os.path.isdir(pack_art_dir):
        raise SystemExit(f"Missing art pack directory: {pack_art_dir}")

    with open(manifest_path, "r", encoding="utf-8") as f:
        manifest = json.load(f)

    # Start from the immutable canonical mannequin armature + mesh
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=mannequin_path)
    base_armature = next((o for o in bpy.data.objects if o.type == "ARMATURE"), None)
    if base_armature is None:
        raise SystemExit("Canonical mannequin.glb has no ARMATURE object")

    clip_files = sorted(
        fn for fn in os.listdir(pack_art_dir) if fn.endswith(".glb") or fn.endswith(".blend")
    )
    authored_set = set(args.mark_authored)
    collected_actions = []

    for fn in clip_files:
        ex_id = os.path.splitext(fn)[0]
        full_path = os.path.join(pack_art_dir, fn)
        before_actions = set(bpy.data.actions)

        if fn.endswith(".glb"):
            bpy.ops.import_scene.gltf(filepath=full_path)
        else:
            with bpy.data.libraries.load(full_path, link=False) as (data_from, data_to):
                data_to.actions = [a for a in data_from.actions if a == ex_id] or list(data_from.actions[:1])

        new_actions = [a for a in bpy.data.actions if a not in before_actions]
        if not new_actions:
            print(f"[pack_gltf_assets] WARN: No action found in {fn}")
            continue

        action = new_actions[0]
        action.name = ex_id
        action.use_fake_user = True
        collected_actions.append(action)

        # Clean up temporary imported duplicate meshes/armatures from .glb clips
        for obj in list(bpy.data.objects):
            if obj != base_armature and obj.parent != base_armature and obj.name not in ("RigRoot", "MannequinMesh"):
                bpy.data.objects.remove(obj, do_unlink=True)

        # Update manifest provenance & timeline markers if marked authored
        if ex_id in manifest.get("clips", {}):
            entry = manifest["clips"][ex_id]
            entry["packAssetPath"] = f"animations/packs/{args.pack}.glb"
            entry["clipName"] = ex_id
            if ex_id in authored_set:
                entry["provenance"] = "AUTHORED"
                fr_start = int(action.frame_range[0])
                fr_end = int(action.frame_range[1])
                fps = bpy.context.scene.render.fps or 30
                entry["durationSec"] = round(max(0.5, (fr_end - fr_start) / float(fps)), 4)
                windows, teaching_t = extract_timeline_markers(bpy.context.scene, fr_start, fr_end)
                if windows:
                    entry["phases"] = windows
                if teaching_t is not None:
                    entry["teachingFrameT"] = round(teaching_t, 4)

    # Push every action to an NLA track on the canonical armature so glTF exporter packs all clips cleanly
    base_armature.animation_data_create()
    for action in collected_actions:
        track = base_armature.animation_data.nla_tracks.new()
        track.name = action.name
        track.strips.new(action.name, int(action.frame_range[0]), action)

    os.makedirs(os.path.dirname(pack_out_path), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=pack_out_path,
        export_format="GLB",
        export_animations=True,
        export_animation_mode="NLA_TRACKS",
        export_def_bones=True,
        export_rest_position_armature=True,
        export_bake_animation=True,
        export_optimize_animation_size=True,
    )

    with open(manifest_path, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=4, sort_keys=False)
        f.write("\n")

    print(
        f"[pack_gltf_assets] Packed {len(collected_actions)} clips into {pack_out_path} "
        f"(authored updated: {sorted(authored_set)})"
    )


if __name__ == "__main__":
    main()
