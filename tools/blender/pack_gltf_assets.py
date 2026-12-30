"""
Headless glTF 2.0 animation packer for WOD Gen.
Merges `.glb` and `.blend` clips in `art/animations/<pack>/` onto the canonical
`art/rig/mannequin.glb` rig & mesh, canonicalizes node/skin/channel layout to match
`docs/ANIMATION_RIG_CONTRACT.md` & `GltfAssetIntegrityTest`, preserves all `Prop_*`
animation channels, parses `PHASE:` / `TEACHING_FRAME` markers (or glTF `extras`),
updates `manifest.json` (`provenance = "AUTHORED"`), and writes deduplicated runtime
packs into `app/src/main/assets/animations/packs/<pack>.glb`.

Usage:
  blender -b --python tools/blender/pack_gltf_assets.py -- --pack dynamic_core --mark-authored russian_twist tgu
  blender -b --python tools/blender/pack_gltf_assets.py -- --pack all
  python3 tools/blender/pack_gltf_assets.py --pack all   # pure-Python fast path when all clips are .glb
"""

import argparse
import json
import os
import re
import sys
import tempfile

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

MARKER_PHASE_RE = re.compile(r"^PHASE:([A-Z0-9_]+)(?::cue=(\d+|none))?$")


def parse_args() -> argparse.Namespace:
    argv = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else sys.argv[1:]
    parser = argparse.ArgumentParser(description="Pack glTF animations for WOD Gen.")
    parser.add_argument(
        "--pack",
        required=True,
        help="Family pack key (e.g. squat, dynamic_core) or 'all' to repack all 15 packs",
    )
    parser.add_argument(
        "--mark-authored",
        nargs="*",
        default=[],
        help="Exercise IDs edited in Blender to mark provenance=AUTHORED",
    )
    parser.add_argument(
        "--repo-root",
        default=os.path.abspath(os.path.join(SCRIPT_DIR, "..", "..")),
        help="Repository root directory",
    )
    return parser.parse_args(argv)


def extract_timeline_markers(scene, start_frame: int, end_frame: int):
    """Extracts PHASE:<Key>:cue=<idx> and TEACHING_FRAME markers from a Blender scene."""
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
        windows.append({
            "startT": round(start_t, 4),
            "endT": round(end_t, 4),
            "phaseKey": phase_key,
            "inspectT": inspect_t,
            "cueIndex": cue_idx,
        })
    return windows, teaching_t


def export_blend_clip(blend_path: str, ex_id: str, tmp_dir: str):
    """Opens a `.blend` clip in Blender, extracts markers, and exports a temporary `.glb`."""
    try:
        import bpy  # type: ignore
    except ImportError as exc:
        raise SystemExit(f"Cannot pack .blend clip '{blend_path}' outside Blender: {exc}")

    bpy.ops.wm.open_mainfile(filepath=blend_path)
    scene = bpy.context.scene
    fr_start = int(scene.frame_start)
    fr_end = int(scene.frame_end)
    fps = float(scene.render.fps or 30)
    windows, teaching_t = extract_timeline_markers(scene, fr_start, fr_end)

    tmp_glb = os.path.join(tmp_dir, f"{ex_id}.glb")
    bpy.ops.export_scene.gltf(
        filepath=tmp_glb,
        export_format="GLB",
        export_animations=True,
        export_animation_mode="SCENE",
        export_def_bones=True,
        export_rest_position_armature=True,
        export_bake_animation=True,
        export_optimize_animation_size=True,
    )
    clips = gltf_lib.extract_canonical_clips_from_glb(tmp_glb)
    if not clips:
        return None, None
    clip = clips[0]
    clip["name"] = ex_id
    meta = {
        "durationSec": round(max(0.5, (fr_end - fr_start) / fps), 4),
        "phases": windows,
        "teachingFrameT": round(teaching_t, 4) if teaching_t is not None else None,
    }
    return clip, meta


def load_clip_from_file(full_path: str, ex_id: str, tmp_dir: str):
    if full_path.endswith(".blend"):
        return export_blend_clip(full_path, ex_id, tmp_dir)

    clips = gltf_lib.extract_canonical_clips_from_glb(full_path)
    if not clips:
        return None, None
    # Prefer clip matching ex_id, else first animation
    clip = next((c for c in clips if c["name"] == ex_id), clips[0])
    clip["name"] = ex_id

    # Compute duration from channel timestamps
    max_t = 0.0
    for ch in clip["channels"]:
        if ch["times"]:
            max_t = max(max_t, ch["times"][-1])

    extras = clip.get("extras") or {}
    meta = {
        "durationSec": round(max(0.5, max_t), 4) if max_t > 0 else None,
        "phases": extras.get("phases"),
        "teachingFrameT": extras.get("teachingFrameT"),
        "defaultYawDeg": extras.get("defaultYawDeg"),
        "formGuide": extras.get("formGuide"),
        "motionPathTarget": extras.get("motionPathTarget"),
    }
    # Keep runtime GLB clean without authoring-only extras
    clip["extras"] = {}
    return clip, meta


def pack_single(repo_root: str, pack_key: str, manifest: dict, authored_set: set) -> None:
    mannequin_path = os.path.join(repo_root, "art", "rig", "mannequin.glb")
    pack_art_dir = os.path.join(repo_root, "art", "animations", pack_key)
    pack_out_path = os.path.join(
        repo_root, "app", "src", "main", "assets", "animations", "packs", f"{pack_key}.glb"
    )

    if not os.path.exists(mannequin_path):
        raise SystemExit(f"Missing canonical mannequin: {mannequin_path}")
    if not os.path.isdir(pack_art_dir):
        raise SystemExit(f"Missing art pack directory: {pack_art_dir}")

    # Preload existing pack clips as fallback when art/animations/<pack>/*.glb is a Git LFS pointer
    existing_pack_clips = {}
    if os.path.exists(pack_out_path):
        with open(pack_out_path, "rb") as f:
            if f.read(4) == b"glTF":
                for c in gltf_lib.extract_canonical_clips_from_glb(pack_out_path):
                    existing_pack_clips[c["name"]] = c

    # Prefer `.blend` over `.glb` only if both exist for an exercise marked authored; otherwise `.glb`
    by_id = {}
    for fn in sorted(os.listdir(pack_art_dir)):
        if not (fn.endswith(".glb") or fn.endswith(".blend")):
            continue
        ex_id = os.path.splitext(fn)[0]
        full = os.path.join(pack_art_dir, fn)
        if ex_id not in by_id or (fn.endswith(".blend") and ex_id in authored_set):
            by_id[ex_id] = full
    for ex_id in existing_pack_clips:
        if ex_id not in by_id:
            by_id[ex_id] = None

    collected_clips = []
    updated_authored = []

    with tempfile.TemporaryDirectory() as tmp_dir:
        for ex_id in sorted(by_id.keys()):
            src_path = by_id[ex_id]
            use_fallback = src_path is None
            if src_path and src_path.endswith(".glb"):
                with open(src_path, "rb") as f:
                    if f.read(4) != b"glTF":
                        use_fallback = True
            if use_fallback:
                clip = existing_pack_clips.get(ex_id)
                meta = None
            else:
                clip, meta = load_clip_from_file(src_path, ex_id, tmp_dir)
            if clip is None:
                print(f"[pack_gltf_assets] WARN: No animation found in {src_path}")
                continue
            collected_clips.append(clip)

            if ex_id in manifest.get("clips", {}):
                entry = manifest["clips"][ex_id]
                entry["packAssetPath"] = f"animations/packs/{pack_key}.glb"
                entry["clipName"] = ex_id
                if ex_id in authored_set:
                    entry["provenance"] = "AUTHORED"
                    updated_authored.append(ex_id)
                    if meta:
                        if meta.get("durationSec"):
                            entry["durationSec"] = round(float(meta["durationSec"]), 4)
                        if meta.get("phases"):
                            entry["phases"] = meta["phases"]
                        if meta.get("teachingFrameT") is not None:
                            entry["teachingFrameT"] = round(float(meta["teachingFrameT"]), 4)
                        if meta.get("defaultYawDeg") is not None:
                            entry["defaultYawDeg"] = round(float(meta["defaultYawDeg"]), 2)
                        if meta.get("formGuide"):
                            entry["formGuide"] = meta["formGuide"]
                        if meta.get("motionPathTarget"):
                            entry["motionPathTarget"] = meta["motionPathTarget"]

    os.makedirs(os.path.dirname(pack_out_path), exist_ok=True)
    stats = gltf_lib.build_canonical_pack_glb(
        mannequin_glb_path=mannequin_path,
        clips=collected_clips,
        out_glb_path=pack_out_path,
        verify_loop_tol=0.005,
    )
    size_kb = os.path.getsize(pack_out_path) / 1024.0
    print(
        f"[pack_gltf_assets] {pack_key:18s}: {stats['clips']:2d} clips, {size_kb:6.1f} KB, "
        f"maxLoopGap={stats['max_loop_gap_mm']:.2f}mm, ibmDiff={stats['max_ibm_diff']:.6f}"
        + (f", authored={updated_authored}" if updated_authored else "")
    )


def main() -> None:
    args = parse_args()
    repo_root = os.path.abspath(args.repo_root)
    manifest_path = os.path.join(repo_root, "app", "src", "main", "assets", "animations", "manifest.json")
    art_root = os.path.join(repo_root, "art", "animations")

    with open(manifest_path, "r", encoding="utf-8") as f:
        manifest = json.load(f)

    if args.pack == "all":
        pack_keys = sorted(d for d in os.listdir(art_root) if os.path.isdir(os.path.join(art_root, d)))
    else:
        pack_keys = [p.strip() for p in args.pack.split(",") if p.strip()]

    authored_set = set(args.mark_authored)
    for pk in pack_keys:
        pack_single(repo_root, pk, manifest, authored_set)

    with open(manifest_path, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=4, sort_keys=False)
        f.write("\n")


if __name__ == "__main__":
    main()
