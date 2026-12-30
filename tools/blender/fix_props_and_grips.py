"""
Phase 1 studio prop & systemic grip-orientation fixer for WOD Gen.

1. Repairs flipped triangle normals on `kettlebell.glb` and `med_ball.glb`.
2. Upgrades `dumbbell.glb` with chamfered hex heads, brushed steel handle, and
   neutral satin gunmetal `Mat_Accent` collar rings (all metallicFactor = 0.0).
3. Lifts dark prop albedos (`barbell`, `dumbbell`, `kettlebell`, `med_ball`, `bench`,
   `plyo_box`, `wall`, `pullup_bar`, `dip_bars`) to readable satin gunmetal/slate so
   they separate cleanly from `#090B0E`.
4. Refines `studio_floor.glb` to a sleek 1.45m dark matte studio mat.
5. Fixes the systemic A-pose forearm-axis grip rotation bug across all 32 dumbbell
   and 7 kettlebell clips in `art/animations/<pack>/<id>.glb`.

Usage:
  blender -b --python tools/blender/fix_props_and_grips.py
"""

import json
import math
import os
import sys

import bpy  # type: ignore
import bmesh  # type: ignore
from mathutils import Matrix, Vector  # type: ignore

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
PROPS_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "animations", "props")
MANIFEST_PATH = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "animations", "manifest.json")

# Readable dark-studio PBR palettes (strictly metallicFactor = 0.0)
PROP_MATERIAL_OVERRIDES = {
    "Mat_Rubber": ([0.16, 0.20, 0.26, 1.0], 0.48),
    "Mat_BumperPlate": ([0.15, 0.19, 0.25, 1.0], 0.50),
    "Mat_Kettlebell": ([0.16, 0.20, 0.26, 1.0], 0.46),
    "Mat_MedBall": ([0.17, 0.21, 0.28, 1.0], 0.58),
    "Mat_PropBody": ([0.15, 0.19, 0.25, 1.0], 0.62),
    "Mat_Handle": ([0.58, 0.65, 0.74, 1.0], 0.36),
    "Mat_BarShaft": ([0.58, 0.65, 0.74, 1.0], 0.36),
    "Mat_Bar": ([0.58, 0.65, 0.74, 1.0], 0.36),
    "Mat_RigFrame": ([0.24, 0.30, 0.38, 1.0], 0.54),
    "Mat_Accent": ([0.32, 0.37, 0.45, 1.0], 0.44),
    "Mat_Floor": ([0.005, 0.006, 0.009, 1.0], 0.94),
}


def make_pbr_mat(name: str, rgba, roughness: float):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Metallic"].default_value = 0.0
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


def rebuild_dumbbell_glb() -> None:
    """Rebuilds dumbbell.glb with chamfered hex heads, steel handle, and Mat_Accent collars."""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bm = bmesh.new()

    def add_x_cyl(x0: float, x1: float, r0: float, r1: float, segs: int, mat_idx: int):
        length = x1 - x0
        cx = 0.5 * (x0 + x1)
        mat_xform = Matrix.Translation((cx, 0.0, 0.0)) @ Matrix.Rotation(math.pi * 0.5, 4, "Y")
        res = bmesh.ops.create_cone(
            bm,
            cap_ends=True,
            cap_tris=False,
            segments=segs,
            radius1=r0,
            radius2=r1,
            depth=length,
            matrix=mat_xform,
        )
        verts = set(res["verts"])
        for f in bm.faces:
            if all(v in verts for v in f.verts):
                f.material_index = mat_idx

    # 0: Mat_Handle (knurled bar along X [-0.062, +0.062])
    add_x_cyl(-0.062, 0.062, 0.017, 0.017, 12, 0)
    # 2: Mat_Accent (neutral satin gunmetal collar rings at +-0.062..0.071)
    add_x_cyl(-0.071, -0.062, 0.025, 0.025, 12, 2)
    add_x_cyl(0.062, 0.071, 0.025, 0.025, 12, 2)
    # 1: Mat_Rubber (chamfered hex heads on each side)
    for sign in (-1.0, 1.0):
        # Inner bevel
        a0, a1 = (0.071, 0.083) if sign > 0 else (-0.083, -0.071)
        r_in, r_out = (0.048, 0.066) if sign > 0 else (0.066, 0.048)
        add_x_cyl(a0, a1, r_in, r_out, 6, 1)
        # Main hex body
        b0, b1 = (0.083, 0.128) if sign > 0 else (-0.128, -0.083)
        add_x_cyl(b0, b1, 0.066, 0.066, 6, 1)
        # Outer bevel
        c0, c1 = (0.128, 0.140) if sign > 0 else (-0.140, -0.128)
        r_c0, r_c1 = (0.066, 0.048) if sign > 0 else (0.048, 0.066)
        add_x_cyl(c0, c1, r_c0, r_c1, 6, 1)

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    me = bpy.data.meshes.new("DumbbellMesh")
    bm.to_mesh(me)
    bm.free()

    for idx, mname in enumerate(["Mat_Handle", "Mat_Rubber", "Mat_Accent"]):
        rgba, rough = PROP_MATERIAL_OVERRIDES[mname]
        me.materials.append(make_pbr_mat(mname, rgba, rough))

    obj = bpy.data.objects.new("Dumbbell", me)
    bpy.context.collection.objects.link(obj)
    out_path = os.path.join(PROPS_DIR, "dumbbell.glb")
    bpy.ops.export_scene.gltf(filepath=out_path, export_format="GLB", export_apply=True)
    print(f"[fix_props] Rebuilt {out_path}")


def rebuild_studio_floor_glb() -> None:
    """Rebuilds studio_floor.glb as a sleek 1.45m dark matte studio mat (y = 0.0)."""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bm = bmesh.new()
    # Flat disc in Blender XY plane (maps to glTF XZ plane at y=0, normal +Y)
    segs = 36
    r = 1.45
    center = bm.verts.new((0.0, 0.0, 0.0))
    ring = [bm.verts.new((r * math.cos(2 * math.pi * i / segs), r * math.sin(2 * math.pi * i / segs), 0.0)) for i in range(segs)]
    for i in range(segs):
        bm.faces.new((center, ring[i], ring[(i + 1) % segs]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    for f in bm.faces:
        if f.normal.z < 0:
            f.normal_flip()

    me = bpy.data.meshes.new("StudioFloorMesh")
    bm.to_mesh(me)
    bm.free()
    rgba, rough = PROP_MATERIAL_OVERRIDES["Mat_Floor"]
    me.materials.append(make_pbr_mat("Mat_Floor", rgba, rough))

    obj = bpy.data.objects.new("StudioFloor", me)
    bpy.context.collection.objects.link(obj)
    out_path = os.path.join(PROPS_DIR, "studio_floor.glb")
    bpy.ops.export_scene.gltf(filepath=out_path, export_format="GLB", export_apply=True)
    print(f"[fix_props] Rebuilt {out_path}")


def upgrade_other_props() -> None:
    """Fixes winding on kettlebell/med_ball and lifts dark albedos on all shared props."""
    for fn in sorted(os.listdir(PROPS_DIR)):
        if not fn.endswith(".glb") or fn in ("dumbbell.glb", "studio_floor.glb"):
            continue
        path = os.path.join(PROPS_DIR, fn)
        if fn in ("kettlebell.glb", "med_ball.glb"):
            # Recalculate consistent outward face normals via Blender BMesh
            bpy.ops.wm.read_factory_settings(use_empty=True)
            bpy.ops.import_scene.gltf(filepath=path)
            for obj in bpy.data.objects:
                if obj.type == "MESH":
                    bm = bmesh.new()
                    bm.from_mesh(obj.data)
                    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
                    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
                    bm.to_mesh(obj.data)
                    bm.free()
                    obj.data.update()
            for mat in bpy.data.materials:
                if mat.name in PROP_MATERIAL_OVERRIDES and mat.use_nodes:
                    rgba, rough = PROP_MATERIAL_OVERRIDES[mat.name]
                    bsdf = next((n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED"), None)
                    if bsdf:
                        bsdf.inputs["Base Color"].default_value = rgba
                        bsdf.inputs["Metallic"].default_value = 0.0
                        bsdf.inputs["Roughness"].default_value = rough
            bpy.ops.export_scene.gltf(filepath=path, export_format="GLB", export_apply=True)
            print(f"[fix_props] Fixed winding + materials on {fn}")
        else:
            # Clean JSON material update (preserves exact geometry)
            root, bin_data = gltf_lib.load_glb(path)
            changed = False
            for mat in root.get("materials", []):
                mname = mat.get("name")
                if mname in PROP_MATERIAL_OVERRIDES:
                    rgba, rough = PROP_MATERIAL_OVERRIDES[mname]
                    pbr = mat.setdefault("pbrMetallicRoughness", {})
                    pbr["baseColorFactor"] = rgba
                    pbr["roughnessFactor"] = rough
                    pbr["metallicFactor"] = 0.0
                    changed = True
            if changed:
                gltf_lib.save_glb(path, root, bin_data)
                print(f"[fix_props] Updated materials on {fn}")


# ---------------- Systemic Dumbbell & Kettlebell Grip-Axis Fix ----------------

# Grip classification for all 32 dumbbell exercises:
#   "horiz"    : shaft horizontal across palm (+-X in chest frame: presses, curls, rows, hinges, TGU, snatches)
#   "neutral"  : shaft sagittal forward/back (+-Z in chest frame: hammer curl, lateral raise, carries, lunges, DB cleans/thrusters)
#   "plank_db" : high plank holding dumbbells on floor (shaft along body/chest_Y so hex heads rest flat on floor!)
#   "vertical" : two-hand overhead/goblet diamond grip (shaft along +-Y vertical)
DB_GRIP_MODES = {
    "arnold_press": "horiz",
    "db_bicep_curl": "horiz",
    "db_bench_press": "horiz",
    "incline_db_press": "horiz",
    "db_floor_press": "horiz",
    "db_row": "horiz",
    "db_dl": "horiz",
    "db_rdl": "horiz",
    "db_sumo_squat": "horiz",
    "db_rear_delt_fly": "horiz",
    "db_hip_thrust": "horiz",
    "snatch_db": "horiz",
    "db_snatch_hang": "horiz",
    "devil_press": "horiz",
    "tgu": "horiz",
    "db_hammer_curl": "neutral",
    "db_lateral_raise": "neutral",
    "farmers_walk": "neutral",
    "lunge_weighted": "neutral",
    "side_bend_db": "neutral",
    "db_clean": "neutral",
    "fs_db": "neutral",
    "push_press_db": "neutral",
    "db_thruster": "neutral",
    "oh_lunge_db": "neutral",
    "curtsy_lunge": "neutral",
    "bulgarian_split_squat": "neutral",
    "b_stance_rdl": "neutral",
    "sl_deadlift": "neutral",
    "renegade": "plank_db",
    "db_tricep_ext": "vertical",
    "goblet": "vertical",
}

KB_GRIP_MODES = {
    "kb_swing": "swing",
    "kb_sumo_deadlift": "hang",
    "sdlhp_kb": "hang",
    "kb_goblet": "goblet",
    "kb_row": "hang",
    "kb_clean": "rack",
    "kb_press": "rack",
}


def compute_db_quat(grip_mode: str, forearm_vec, chest_rot, is_left: bool):
    """
    Computes an anatomically perpendicular dumbbell world rotation quaternion [x,y,z,w]
    where dumbbell local +X is the handle shaft.
    """
    f_dir = gltf_lib.v_norm(forearm_vec, (0.0, -1.0, 0.0))
    cx = gltf_lib.q_rot(chest_rot, (1.0, 0.0, 0.0))
    cy = gltf_lib.q_rot(chest_rot, (0.0, 1.0, 0.0))
    cz = gltf_lib.q_rot(chest_rot, (0.0, 0.0, 1.0))

    if grip_mode == "vertical":
        # Shaft aligned vertically along torso/world up
        bx = gltf_lib.v_norm((0.0, 1.0, 0.0))
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, (1.0, 0.0, 0.0)))
        by = gltf_lib.v_norm(gltf_lib.v_cross(bz, bx))
        return gltf_lib.q_from_basis(bx, by, bz)

    if grip_mode == "plank_db":
        # Hex heads parallel to floor along body axis (world +Z)
        pref = (0.0, 0.0, 1.0)
    elif grip_mode == "horiz":
        pref = cx
    else:  # neutral / hammer
        pref = cz

    # Project preferred shaft direction onto plane perpendicular to forearm
    proj = gltf_lib.v_sub(pref, gltf_lib.v_scale(f_dir, gltf_lib.v_dot(pref, f_dir)))
    if gltf_lib.v_len(proj) < 0.20:
        fallback = cy if grip_mode != "horiz" else cz
        proj = gltf_lib.v_sub(fallback, gltf_lib.v_scale(f_dir, gltf_lib.v_dot(fallback, f_dir)))
    bx = gltf_lib.v_norm(proj, (1.0, 0.0, 0.0))
    # Keep shaft consistent left/right orientation
    by = f_dir
    bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, by))
    by = gltf_lib.v_norm(gltf_lib.v_cross(bz, bx))
    return gltf_lib.q_from_basis(bx, by, bz)


def compute_kb_quat(kb_mode: str, forearm_vec, chest_rot):
    """
    kettlebell.glb: handle at origin along local +X, bell hangs at local -Y (y in [-0.26, 0.02]).
    """
    f_dir = gltf_lib.v_norm(forearm_vec, (0.0, -1.0, 0.0))
    cx = gltf_lib.q_rot(chest_rot, (1.0, 0.0, 0.0))
    cz = gltf_lib.q_rot(chest_rot, (0.0, 0.0, 1.0))

    if kb_mode == "swing":
        # Centrifugal line-of-action: handle points back toward elbow (-f_dir = +Y_kb), bell extends out along +f_dir (-Y_kb)
        by = gltf_lib.v_scale(f_dir, -1.0)
        bx = gltf_lib.v_norm(gltf_lib.v_sub(cx, gltf_lib.v_scale(by, gltf_lib.v_dot(cx, by))), (1.0, 0.0, 0.0))
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, by))
        bx = gltf_lib.v_norm(gltf_lib.v_cross(by, bz))
        return gltf_lib.q_from_basis(bx, by, bz)
    elif kb_mode == "rack":
        # Bell rests against outer forearm: +Y_kb points up along forearm (+f_dir) so bell (-Y_kb) rests down toward elbow!
        by = f_dir
        pref = cx
        bx = gltf_lib.v_norm(gltf_lib.v_sub(pref, gltf_lib.v_scale(by, gltf_lib.v_dot(pref, by))), (1.0, 0.0, 0.0))
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, by))
        bx = gltf_lib.v_norm(gltf_lib.v_cross(by, bz))
        return gltf_lib.q_from_basis(bx, by, bz)
    elif kb_mode == "goblet":
        # Held upright in front of chest (handle up, bell down)
        by = (0.0, 1.0, 0.0)
        bx = gltf_lib.v_norm((cx[0], 0.0, cx[2]), (1.0, 0.0, 0.0))
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, by))
        return gltf_lib.q_from_basis(bx, by, bz)
    else:  # hang (sumo DL, SDLHP, KB row) -> bell hangs vertically down (-Y_world)
        by = (0.0, 1.0, 0.0)
        pref = cz if kb_mode == "hang_neutral" else cx
        bx = gltf_lib.v_norm((pref[0], 0.0, pref[2]), (1.0, 0.0, 0.0))
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, by))
        return gltf_lib.q_from_basis(bx, by, bz)


def fix_all_clip_grips() -> None:
    with open(MANIFEST_PATH, "r", encoding="utf-8") as f:
        manifest = json.load(f)["clips"]

    mannequin_path = os.path.join(REPO_ROOT, "art", "rig", "mannequin.glb")
    fixed_count = 0

    for cid, entry in sorted(manifest.items()):
        is_db = cid in DB_GRIP_MODES
        is_kb = cid in KB_GRIP_MODES
        if not (is_db or is_kb):
            continue

        pack_key = os.path.splitext(os.path.basename(entry["packAssetPath"]))[0]
        clip_glb = os.path.join(REPO_ROOT, "art", "animations", pack_key, f"{cid}.glb")
        if not os.path.exists(clip_glb):
            continue

        clips = gltf_lib.extract_canonical_clips_from_glb(clip_glb)
        if not clips:
            continue
        clip = clips[0]
        ch_by_key = {(c["node_name"], c["path"]): c for c in clip["channels"]}

        # Determine master timeline from Hips rotation (or first available channel)
        master_ch = ch_by_key.get(("Hips", "rotation")) or clip["channels"][0]
        times = master_ch["times"]
        n_frames = len(times)

        def sample_val(node_name: str, path: str, fi: int):
            ch = ch_by_key.get((node_name, path))
            if not ch:
                return None
            comps = 3 if path == "translation" else 4
            n = len(ch["values"]) // comps
            idx = min(fi, n - 1)
            return tuple(ch["values"][idx * comps : (idx + 1) * comps])

        # Determine which prop nodes to update for this clip
        prop_bindings = [p for p in entry.get("props", []) if p.get("attachNode")]
        updated_nodes = []

        for pb in prop_bindings:
            an = pb["attachNode"]
            asset = os.path.basename(pb["assetPath"])
            if asset not in ("dumbbell.glb", "kettlebell.glb"):
                continue

            new_quats = []
            new_trans = []
            has_existing_trans = (an, "translation") in ch_by_key

            for fi in range(n_frames):
                lt = {}
                lr = {}
                for b in gltf_lib.DEFORMING_BONES:
                    t_v = sample_val(b, "translation", fi)
                    if t_v is not None:
                        lt[b] = t_v
                    r_v = sample_val(b, "rotation", fi)
                    if r_v is not None:
                        lr[b] = r_v
                wp, wr = gltf_lib.eval_clip_fk_frame(lt, lr)

                if an == "Prop_Hand_R":
                    fvec = gltf_lib.v_sub(wp["Hand_R"], wp["LowerArm_R"])
                    pos = wp["Hand_R"]
                    is_left = False
                elif an == "Prop_Hand_L":
                    fvec = gltf_lib.v_sub(wp["Hand_L"], wp["LowerArm_L"])
                    pos = wp["Hand_L"]
                    is_left = True
                else:  # Prop_Free (centered between both hands)
                    fvec_r = gltf_lib.v_sub(wp["Hand_R"], wp["LowerArm_R"])
                    fvec_l = gltf_lib.v_sub(wp["Hand_L"], wp["LowerArm_L"])
                    fvec = gltf_lib.v_scale(gltf_lib.v_add(fvec_r, fvec_l), 0.5)
                    pos = gltf_lib.v_scale(gltf_lib.v_add(wp["Hand_R"], wp["Hand_L"]), 0.5)
                    is_left = False

                chest_rot = wr["Chest"]
                if asset == "dumbbell.glb":
                    q = compute_db_quat(DB_GRIP_MODES[cid], fvec, chest_rot, is_left)
                else:
                    q = compute_kb_quat(KB_GRIP_MODES[cid], fvec, chest_rot)
                new_quats.append(q)
                if not has_existing_trans:
                    new_trans.append(pos)

            # Guarantee exact loop closure on rotation
            if len(new_quats) >= 2:
                new_quats[-1] = new_quats[0]
            new_quats = gltf_lib.ensure_hemisphere(new_quats)
            flat_q = [c for q in new_quats for c in q]

            if (an, "rotation") in ch_by_key:
                ch_by_key[(an, "rotation")]["times"] = list(times)
                ch_by_key[(an, "rotation")]["values"] = flat_q
            else:
                ch_new = {
                    "node_name": an,
                    "path": "rotation",
                    "times": list(times),
                    "values": flat_q,
                    "interpolation": "LINEAR",
                }
                clip["channels"].append(ch_new)
                ch_by_key[(an, "rotation")] = ch_new

            if not has_existing_trans and new_trans:
                new_trans[-1] = new_trans[0]
                ch_t = {
                    "node_name": an,
                    "path": "translation",
                    "times": list(times),
                    "values": [c for p in new_trans for c in p],
                    "interpolation": "LINEAR",
                }
                clip["channels"].append(ch_t)
                ch_by_key[(an, "translation")] = ch_t

            updated_nodes.append(an)

        if updated_nodes:
            gltf_lib.build_canonical_pack_glb(
                mannequin_glb_path=mannequin_path,
                clips=[clip],
                out_glb_path=clip_glb,
                verify_loop_tol=0.005,
            )
            fixed_count += 1

    print(f"[fix_grips] Updated grip rotations on {fixed_count} dumbbell/kettlebell art clips.")


def main() -> None:
    rebuild_dumbbell_glb()
    rebuild_studio_floor_glb()
    upgrade_other_props()
    fix_all_clip_grips()


if __name__ == "__main__":
    main()
