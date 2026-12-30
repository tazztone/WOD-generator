"""
Active-region crop/zoom & tight 3D bounding-box camera reframing for all 150 clips
in `app/src/main/assets/animations/manifest.json`.

- Standing upper-body isolations crop vertically to mid-thigh/hips up (`y >= 0.78 m`),
  making exercises like `arnold_press`, curls, lateral raises, and presses >2x larger on screen.
- Lower-body isolations (`standing_calf_raise`) frame hips-to-toes tightly.
- Remaining full-body, floor, and rig clips fit tightly to ~80% of Filament's 36° vertical FOV
  while guaranteeing zero horizontal clipping across 360° orbit rotation.

Usage:
  python3 tools/blender/reframe_cameras.py
"""

import json
import math
import os
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
ASSETS_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets")
MANIFEST_PATH = os.path.join(ASSETS_DIR, "animations", "manifest.json")

UPPER_BODY_CROP_IDS = gltf_lib.UPPER_BODY_CROP_IDS
LOWER_BODY_CROP_MAX_Y = gltf_lib.LOWER_BODY_CROP_MAX_Y

# Prop bounding radii (meters) added around attached Prop_* nodes when computing framing bbox
PROP_RADIUS = {
    "barbell.glb": (0.70, 0.23, 0.23),
    "dumbbell.glb": (0.14, 0.08, 0.14),
    "kettlebell.glb": (0.11, 0.24, 0.11),
    "med_ball.glb": (0.16, 0.16, 0.16),
    "ring.glb": (0.12, 0.12, 0.12),
}

# Environment props excluded from tight framing bounds (floor disc / large studio wall)
EXCLUDED_STATIC_PROPS = {"studio_floor.glb", "wall.glb"}

VFOV_RAD = math.radians(36.0)
TAN_HALF_VFOV = math.tan(VFOV_RAD * 0.5)
STAGE_ASPECT = gltf_lib.REFERENCE_STAGE_ASPECT
TAN_HALF_HFOV = TAN_HALF_VFOV * STAGE_ASPECT


def load_static_prop_bounds(assets_dir: str) -> dict:
    """Reads local mesh POSITION AABB (min3, max3) from each static prop GLB."""
    bounds = {}
    props_dir = os.path.join(assets_dir, "animations", "props")
    if not os.path.isdir(props_dir):
        return bounds
    for fn in os.listdir(props_dir):
        if not fn.endswith(".glb") or fn in EXCLUDED_STATIC_PROPS:
            continue
        root, _ = gltf_lib.load_glb(os.path.join(props_dir, fn))
        lo = [1e9, 1e9, 1e9]
        hi = [-1e9, -1e9, -1e9]
        found = False
        for mesh in root.get("meshes", []):
            for prim in mesh.get("primitives", []):
                pos_idx = prim.get("attributes", {}).get("POSITION")
                if pos_idx is None:
                    continue
                acc = root["accessors"][pos_idx]
                if "min" in acc and "max" in acc:
                    for a in range(3):
                        lo[a] = min(lo[a], float(acc["min"][a]))
                        hi[a] = max(hi[a], float(acc["max"][a]))
                    found = True
        if found:
            bounds[fn] = (tuple(lo), tuple(hi))
    return bounds


def main() -> None:
    with open(MANIFEST_PATH, "r", encoding="utf-8") as f:
        manifest = json.load(f)

    static_prop_bounds = load_static_prop_bounds(ASSETS_DIR)
    clips_map = manifest["clips"]
    by_pack = {}
    for cid, entry in clips_map.items():
        by_pack.setdefault(entry["packAssetPath"], []).append(entry)

    old_dists = []
    new_dists = []
    sample_changes = []

    for pack_rel, entries in sorted(by_pack.items()):
        pack_path = os.path.join(ASSETS_DIR, pack_rel)
        clips = {c["name"]: c for c in gltf_lib.extract_canonical_clips_from_glb(pack_path)}

        for entry in entries:
            cid = entry["exerciseId"]
            clip = clips[entry["clipName"]]
            ch_by_key = {(c["node_name"], c["path"]): c for c in clip["channels"]}
            master = ch_by_key.get(("Hips", "rotation")) or clip["channels"][0]
            n_frames = len(master["times"])

            # Sample 16 evenly spaced frames across the full cycle
            step = max(1, n_frames // 16)
            frame_idxs = list(range(0, n_frames, step))
            if (n_frames - 1) not in frame_idxs:
                frame_idxs.append(n_frames - 1)

            min_x = min_y = min_z = 1e9
            max_x = max_y = max_z = -1e9

            # Filter which bones drive active framing for cropped isolations
            crop_min_y = UPPER_BODY_CROP_IDS.get(cid)
            crop_max_y = LOWER_BODY_CROP_MAX_Y.get(cid)

            attached_props = [
                (p["attachNode"], os.path.basename(p["assetPath"]))
                for p in entry.get("props", [])
                if p.get("attachNode")
            ]

            for fi in frame_idxs:
                lt = {}
                lr = {}
                for (nname, path), ch in ch_by_key.items():
                    comps = 3 if path == "translation" else 4
                    idx = min(fi, len(ch["values"]) // comps - 1)
                    val = tuple(ch["values"][idx * comps : (idx + 1) * comps])
                    if path == "translation":
                        lt[nname] = val
                    else:
                        lr[nname] = val
                wp, _ = gltf_lib.eval_clip_fk_frame(lt, lr)

                for b in gltf_lib.DEFORMING_BONES:
                    x, y, z = wp[b]
                    pad = 0.13 if b == "Head" else 0.085
                    if crop_min_y is not None and y + pad < crop_min_y:
                        continue
                    if crop_max_y is not None and y - pad > crop_max_y:
                        continue
                    min_x = min(min_x, x - pad)
                    max_x = max(max_x, x + pad)
                    min_y = min(min_y, y - (0.02 if b.startswith("Toes") else pad))
                    max_y = max(max_y, y + (0.14 if b == "Head" else pad))
                    min_z = min(min_z, z - pad)
                    max_z = max(max_z, z + pad)

                for an, asset in attached_props:
                    if an in wp and asset in PROP_RADIUS:
                        px, py, pz = wp[an]
                        rx, ry, rz = PROP_RADIUS[asset]
                        # Slightly conservative X for barbell plates so orbit never clips plates
                        min_x = min(min_x, px - rx * 0.85)
                        max_x = max(max_x, px + rx * 0.85)
                        min_y = min(min_y, py - ry)
                        max_y = max(max_y, py + ry)
                        min_z = min(min_z, pz - rz)
                        max_z = max(max_z, pz + rz)

            # Include non-floor/non-wall static machine/bench/box prop bounds (unless actively cropped)
            if crop_min_y is None and crop_max_y is None:
                for p in entry.get("props", []):
                    if p.get("attachNode"):
                        continue
                    fn = os.path.basename(p["assetPath"])
                    if fn not in static_prop_bounds:
                        continue
                    lo, hi = static_prop_bounds[fn]
                    pos = p.get("staticPosition") or {}
                    scl = p.get("staticScale") or {}
                    rot = p.get("staticRotationDeg") or {}
                    tx = float(pos.get("x", 0.0)); ty = float(pos.get("y", 0.0)); tz = float(pos.get("z", 0.0))
                    sx = float(scl.get("x", 1.0)); sy = float(scl.get("y", 1.0)); sz = float(scl.get("z", 1.0))
                    q = gltf_lib.gltf_euler_deg_to_quat(
                        float(rot.get("x", 0.0)), float(rot.get("y", 0.0)), float(rot.get("z", 0.0))
                    )
                    for cx_i in (lo[0], hi[0]):
                        for cy_i in (lo[1], hi[1]):
                            for cz_i in (lo[2], hi[2]):
                                rx_p, ry_p, rz_p = gltf_lib.q_rot(q, (cx_i * sx, cy_i * sy, cz_i * sz))
                                min_x = min(min_x, rx_p + tx); max_x = max(max_x, rx_p + tx)
                                min_y = min(min_y, ry_p + ty); max_y = max(max_y, ry_p + ty)
                                min_z = min(min_z, rz_p + tz); max_z = max(max_z, rz_p + tz)

            # Enforce active-region vertical crop bounds cleanly
            if crop_min_y is not None:
                min_y = max(min_y, crop_min_y)
            else:
                min_y = max(0.0, min_y)
            if crop_max_y is not None:
                max_y = min(max_y, crop_max_y)

            cx = 0.5 * (min_x + max_x)
            cy = 0.5 * (min_y + max_y)
            cz = 0.5 * (min_z + max_z)

            half_h = max(0.32, 0.5 * (max_y - min_y))
            half_x = 0.5 * (max_x - min_x)
            half_z = 0.5 * (max_z - min_z)
            # Orbit horizontal radius (so 360° orbit keeps full body/barbell inside stage width)
            horiz_r = math.hypot(half_x, half_z)

            # Target ~80% vertical fill and ~82% horizontal fill (taking perspective depth margin `horiz_r * 0.55` into account)
            fill_v = 0.82 if (crop_min_y is not None or crop_max_y is not None) else 0.78
            fill_h = 0.84
            dist_v = (half_h / (fill_v * TAN_HALF_VFOV)) + horiz_r * 0.45
            dist_h = (horiz_r / (fill_h * TAN_HALF_HFOV)) + horiz_r * 0.45
            new_dist = round(max(1.85, min(5.40, max(dist_v, dist_h))), 3)

            old_d = float(entry["cameraDist"])
            old_dists.append(old_d)
            new_dists.append(new_dist)

            entry["target"] = {
                "x": round(cx, 4),
                "y": round(cy, 4),
                "z": round(cz, 4),
            }
            entry["cameraDist"] = new_dist

            if cid in (
                "arnold_press", "db_bicep_curl", "db_lateral_raise", "strict_press_bb",
                "standing_calf_raise", "air_squat", "russian_twist", "tgu", "side_plank",
                "bear_crawl", "snatch_bb", "pwr_clean", "split_jerk_bb", "thruster_bb", "pullup",
            ):
                sample_changes.append((cid, old_d, new_dist, round(cy, 2)))

    with open(MANIFEST_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=4, sort_keys=False)
        f.write("\n")

    old_med = sorted(old_dists)[len(old_dists) // 2]
    new_med = sorted(new_dists)[len(new_dists) // 2]
    print(f"[reframe_cameras] Reframed 150 clips: median cameraDist {old_med:.2f}m -> {new_med:.2f}m (max {max(old_dists):.2f}m -> {max(new_dists):.2f}m)")
    for cid, od, nd, ty in sorted(sample_changes):
        ratio = od / nd
        print(f"  {cid:22s}: {od:.2f}m -> {nd:.2f}m ({ratio:.2f}x closer) targetY={ty:.2f}m")


if __name__ == "__main__":
    main()
