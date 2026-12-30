"""
Batch-render studio-lit 224x224 px static WebP thumbnails for WOD Gen scrolling lists.

Renders every exercise in `manifest.json` at its `teachingFrameT` and `defaultYawDeg`
with ALL clip props attached (animated `Prop_*` bindings + static bench/box/wall/rigs),
a subtle dark matte studio shadow-receiving ground disc matching `#090B0E`, neutral
body-matched slate on mannequin `Mat_Accent` and satin gunmetal on prop `Mat_Accent`,
and tight teaching-frame bounding-box auto-framing (honoring active-region crop/zoom
for standing upper/lower-body isolations).

Usage:
  blender -b --python-exit-code 1 --python tools/blender/render_thumbnails.py -- [--ids arnold_press tgu snatch_bb]
"""

import argparse
import json
import math
import os
import sys

import bpy  # type: ignore
import bmesh  # type: ignore
from mathutils import Quaternion, Vector  # type: ignore

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

UPPER_BODY_CROP_IDS = gltf_lib.UPPER_BODY_CROP_IDS
LOWER_BODY_CROP_MAX_Y = gltf_lib.LOWER_BODY_CROP_MAX_Y

CAM_FOV_DEG = 34.0
TAN_HALF_FOV = math.tan(math.radians(CAM_FOV_DEG * 0.5))


def parse_args() -> argparse.Namespace:
    argv = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else []
    parser = argparse.ArgumentParser(description="Batch-render 224x224 WebP thumbnails from glTF packs.")
    parser.add_argument("--ids", nargs="*", default=None, help="Optional subset of exercise IDs to render")
    parser.add_argument("--size", type=int, default=224, help="Square pixel resolution (default 224)")
    parser.add_argument("--samples", type=int, default=24, help="Cycles CPU sample count (default 24)")
    parser.add_argument(
        "--repo-root",
        default=os.path.abspath(os.path.join(SCRIPT_DIR, "..", "..")),
    )
    return parser.parse_args(argv)


def configure_render(size: int, samples: int) -> None:
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = samples
    scene.cycles.use_denoising = False
    scene.cycles.max_bounces = 2
    scene.cycles.diffuse_bounces = 1
    scene.cycles.glossy_bounces = 1
    scene.cycles.transmission_bounces = 0
    scene.cycles.transparent_max_bounces = 0
    scene.render.resolution_x = size
    scene.render.resolution_y = size
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "WEBP"
    scene.render.image_settings.quality = 84

    world = bpy.data.worlds.new("ThumbWorld")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg:
        # Matches WodColors.Canvas (#090B0E) in linear RGB
        bg.inputs[0].default_value = (0.0038, 0.0046, 0.0068, 1.0)
        bg.inputs[1].default_value = 0.85


def add_matte_shadow_disc() -> None:
    """Adds a subtle dark matte studio shadow-receiving disc at floor y=0 (Blender z=0)."""
    bm = bmesh.new()
    segs = 40
    r = 1.45
    center = bm.verts.new((0.0, 0.0, 0.0))
    ring = [
        bm.verts.new((r * math.cos(2.0 * math.pi * i / segs), r * math.sin(2.0 * math.pi * i / segs), 0.0))
        for i in range(segs)
    ]
    for i in range(segs):
        bm.faces.new((center, ring[i], ring[(i + 1) % segs]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    for f in bm.faces:
        if f.normal.z < 0:
            f.normal_flip()
    me = bpy.data.meshes.new("ThumbShadowDiscMesh")
    bm.to_mesh(me)
    bm.free()

    mat = bpy.data.materials.new("Mat_ThumbShadowFloor")
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = (0.0022, 0.0028, 0.0042, 1.0)
    bsdf.inputs["Metallic"].default_value = 0.0
    bsdf.inputs["Roughness"].default_value = 0.96
    me.materials.append(mat)

    obj = bpy.data.objects.new("ThumbShadowDisc", me)
    bpy.context.collection.objects.link(obj)


def apply_neutral_accent_materials(objs, is_prop: bool) -> None:
    """
    Replaces `Mat_Accent` with neutral studio finishes matching runtime Filament shading:
    - Mannequin: identical neutral slate & roughness (0.62) as `Mat_Body` so former trim disappears.
    - Props: neutral satin gunmetal-steel (roughness 0.44) with zero neon tinting.
    """
    rgba = (0.32, 0.37, 0.45, 1.0) if is_prop else (0.62, 0.67, 0.75, 1.0)
    roughness = 0.44 if is_prop else 0.62
    seen = set()
    for obj in objs:
        if obj.type != "MESH" or not getattr(obj, "data", None):
            continue
        for mat in obj.data.materials:
            if mat is None or mat in seen or not mat.use_nodes:
                continue
            if mat.name == "Mat_Accent" or mat.name.startswith("Mat_Accent."):
                seen.add(mat)
                bsdf = next((n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED"), None)
                if bsdf:
                    bsdf.inputs["Base Color"].default_value = rgba
                    bsdf.inputs["Metallic"].default_value = 0.0
                    bsdf.inputs["Roughness"].default_value = roughness


def compute_teaching_pose_bounds(ex_id: str, subject_objs):
    """
    Computes world-space bounding box of the deformed mannequin + held props at the current frame
    in glTF Y-up coordinates: (bx, by, bz)_blender -> (bx, bz, -by)_gltf.
    """
    depsgraph = bpy.context.evaluated_depsgraph_get()
    crop_min_y = UPPER_BODY_CROP_IDS.get(ex_id)
    crop_max_y = LOWER_BODY_CROP_MAX_Y.get(ex_id)

    min_x = min_y = min_z = 1e9
    max_x = max_y = max_z = -1e9
    found = False

    for obj in subject_objs:
        if obj.type != "MESH":
            continue
        eval_obj = obj.evaluated_get(depsgraph)
        me = eval_obj.to_mesh()
        if me is None:
            continue
        mat_w = eval_obj.matrix_world
        for v in me.vertices:
            bw = mat_w @ v.co
            gx, gy, gz = bw.x, bw.z, -bw.y
            if crop_min_y is not None and gy < crop_min_y:
                continue
            if crop_max_y is not None and gy > crop_max_y:
                continue
            min_x = min(min_x, gx)
            max_x = max(max_x, gx)
            min_y = min(min_y, gy)
            max_y = max(max_y, gy)
            min_z = min(min_z, gz)
            max_z = max(max_z, gz)
            found = True
        eval_obj.to_mesh_clear()

    if not found:
        return None
    if crop_min_y is not None:
        min_y = max(min_y, crop_min_y)
    if crop_max_y is not None:
        max_y = min(max_y, crop_max_y)
    return (min_x, max_x, min_y, max_y, min_z, max_z)


def position_camera_framed(cam_obj, bounds, fallback_target, fallback_dist: float, yaw_deg: float, pitch_deg: float = 10.0) -> None:
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)

    if bounds is not None:
        min_x, max_x, min_y, max_y, min_z, max_z = bounds
        tx = 0.5 * (min_x + max_x)
        ty = 0.5 * (min_y + max_y)
        tz = 0.5 * (min_z + max_z)

        # Project 8 AABB corners onto camera right/up/depth axes for tight square 1:1 framing!
        cam_fwd = Vector((math.cos(yaw) * math.cos(pitch), -math.sin(pitch), -math.sin(yaw) * math.cos(pitch))).normalized()
        world_up = Vector((0.0, 1.0, 0.0))
        cam_right = cam_fwd.cross(world_up).normalized()
        cam_up = cam_right.cross(cam_fwd).normalized()

        max_u = 0.15
        max_v = 0.15
        max_d = 0.0
        for cx in (min_x, max_x):
            for cy in (min_y, max_y):
                for cz in (min_z, max_z):
                    rel = Vector((cx - tx, cy - ty, cz - tz))
                    max_u = max(max_u, abs(rel.dot(cam_right)))
                    max_v = max(max_v, abs(rel.dot(cam_up)))
                    max_d = max(max_d, abs(rel.dot(cam_fwd)))

        half_span = max(max_u, max_v)
        fill = 0.78  # Fill ~78% of 224x224 square cleanly with crisp studio breathing room
        dist = (half_span / (fill * TAN_HALF_FOV)) + max_d * 0.65
        dist = max(1.55, min(5.20, dist))
    else:
        tx, ty, tz = fallback_target["x"], fallback_target["y"], fallback_target["z"]
        dist = fallback_dist * 0.85

    gx = tx - math.cos(yaw) * math.cos(pitch) * dist
    gy = ty + math.sin(pitch) * dist
    gz = tz + math.sin(yaw) * math.cos(pitch) * dist
    cam_obj.location = (gx, -gz, gy)
    direction = Vector((tx, -tz, ty)) - cam_obj.location
    cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()


def main() -> None:
    args = parse_args()
    repo_root = os.path.abspath(args.repo_root)
    assets_root = os.path.join(repo_root, "app", "src", "main", "assets")
    manifest_path = os.path.join(assets_root, "animations", "manifest.json")
    thumbs_dir = os.path.join(assets_root, "animations", "thumbs")
    os.makedirs(thumbs_dir, exist_ok=True)

    with open(manifest_path, "r", encoding="utf-8") as f:
        manifest = json.load(f)

    clips = manifest.get("clips", {})
    target_ids = args.ids if args.ids else sorted(clips.keys())

    # Group by pack so each pack .glb is imported once
    by_pack = {}
    for ex_id in target_ids:
        entry = clips.get(ex_id)
        if not entry:
            continue
        by_pack.setdefault(entry["packAssetPath"], []).append(entry)

    rendered = 0
    for pack_rel, entries in sorted(by_pack.items()):
        pack_path = os.path.join(assets_root, pack_rel)
        if not os.path.exists(pack_path):
            print(f"[render_thumbnails] SKIP missing pack: {pack_path}")
            continue

        bpy.ops.wm.read_factory_settings(use_empty=True)
        configure_render(args.size, args.samples)
        add_matte_shadow_disc()
        bpy.ops.import_scene.gltf(filepath=pack_path)
        apply_neutral_accent_materials(bpy.data.objects, is_prop=False)

        # Soft 3-point studio box lighting (wide sun angles eliminate hard shadow-terminator speckles)
        for lname, energy, rot_deg, color, angle_deg in [
            ("KeyLight", 4.0, (50.0, 0.0, -45.0), (1.0, 0.99, 0.97), 18.0),
            ("FillLight", 1.7, (35.0, 0.0, 48.0), (0.82, 0.89, 1.0), 24.0),
            ("RimLight", 2.4, (66.0, 0.0, 152.0), (0.76, 0.86, 1.0), 16.0),
        ]:
            light_data = bpy.data.lights.new(lname, type="SUN")
            light_data.energy = energy
            light_data.color = color
            light_data.angle = math.radians(angle_deg)
            light_obj = bpy.data.objects.new(lname, light_data)
            bpy.context.collection.objects.link(light_obj)
            light_obj.rotation_euler = tuple(math.radians(a) for a in rot_deg)

        cam_data = bpy.data.cameras.new("ThumbCam")
        cam_data.lens_unit = "FOV"
        cam_data.angle = math.radians(CAM_FOV_DEG)
        cam_obj = bpy.data.objects.new("ThumbCam", cam_data)
        bpy.context.collection.objects.link(cam_obj)
        bpy.context.scene.camera = cam_obj

        armature = next((o for o in bpy.data.objects if o.type == "ARMATURE"), None)
        mannequin_mesh = bpy.data.objects.get("MannequinMesh")
        shadow_disc = bpy.data.objects.get("ThumbShadowDisc")

        # Collect NLA tracks for RigRoot AND every Prop_* empty so props animate accurately!
        obj_nla = {}
        for o in bpy.data.objects:
            if o.animation_data and o.animation_data.nla_tracks:
                track_map = {}
                for track in list(o.animation_data.nla_tracks):
                    if track.strips and track.strips[0].action:
                        track_map[track.name] = track.strips[0].action
                    o.animation_data.nla_tracks.remove(track)
                obj_nla[o.name] = track_map
                o.animation_data.action = None

        for entry in entries:
            ex_id = entry["exerciseId"]
            clip_name = entry["clipName"]

            # Bind armature + prop NLA actions for this clip
            arm_action = None
            for o in bpy.data.objects:
                if o.name in obj_nla:
                    act = obj_nla[o.name].get(clip_name)
                    o.animation_data_create()
                    o.animation_data.action = act
                    if o == armature:
                        arm_action = act

            # Reset Prop_* empties without actions to origin
            for o in bpy.data.objects:
                if o.name.startswith("Prop_") and (not o.animation_data or not o.animation_data.action):
                    o.location = (0.0, 0.0, 0.0)
                    o.rotation_mode = "QUATERNION"
                    o.rotation_quaternion = (1.0, 0.0, 0.0, 0.0)

            # Import clip props (excluding giant raw studio_floor.glb; matte shadow disc handles grounding)
            temp_prop_objs = []
            held_prop_meshes = []
            for pb in entry.get("props", []):
                rel_p = pb["assetPath"]
                if rel_p.endswith("studio_floor.glb"):
                    continue
                full_p = os.path.join(assets_root, rel_p)
                if not os.path.exists(full_p):
                    continue
                before = set(bpy.data.objects)
                bpy.ops.import_scene.gltf(filepath=full_p)
                added = [o for o in bpy.data.objects if o not in before]
                temp_prop_objs.extend(added)
                roots = [o for o in added if o.parent is None]
                an = pb.get("attachNode")
                if an and an in bpy.data.objects:
                    parent_obj = bpy.data.objects[an]
                    for r in roots:
                        r.parent = parent_obj
                        r.matrix_parent_inverse.identity()
                    held_prop_meshes.extend(o for o in added if o.type == "MESH")
                else:
                    # Static prop (bench, plyo_box, pullup_bar, dip_bars, wall)
                    pos = pb.get("staticPosition") or {"x": 0.0, "y": 0.0, "z": 0.0}
                    scl = pb.get("staticScale") or {"x": 1.0, "y": 1.0, "z": 1.0}
                    rot = pb.get("staticRotationDeg") or {"x": 0.0, "y": 0.0, "z": 0.0}
                    for r in roots:
                        r.location = (float(pos["x"]), -float(pos["z"]), float(pos["y"]))
                        r.scale = (float(scl["x"]), float(scl["z"]), float(scl["y"]))
                        if any(abs(float(rot[k])) > 1e-4 for k in ("x", "y", "z")):
                            r.rotation_mode = "QUATERNION"
                            r.rotation_quaternion = Quaternion(
                                gltf_lib.gltf_euler_deg_to_blender_wxyz(
                                    float(rot["x"]), float(rot["y"]), float(rot["z"])
                                )
                            )
            apply_neutral_accent_materials(temp_prop_objs, is_prop=True)

            if arm_action:
                f0, f1 = arm_action.frame_range
                frame = f0 + (f1 - f0) * float(entry.get("teachingFrameT", 0.5))
                bpy.context.scene.frame_set(int(round(frame)))
            if shadow_disc is not None:
                shadow_disc.hide_render = ex_id in UPPER_BODY_CROP_IDS
            bpy.context.view_layer.update()

            # Auto-frame tightly around mannequin + held props (so tall walls/rigs never push subject tiny!)
            subject_objs = [o for o in ([mannequin_mesh] + held_prop_meshes) if o is not None]
            bounds = compute_teaching_pose_bounds(ex_id, subject_objs)
            position_camera_framed(
                cam_obj,
                bounds,
                entry.get("target", {"x": 0.0, "y": 0.9, "z": 0.0}),
                float(entry.get("cameraDist", 3.6)),
                float(entry.get("defaultYawDeg", 28.0)),
            )

            out_path = os.path.join(thumbs_dir, f"{ex_id}.webp")
            bpy.context.scene.render.filepath = out_path
            bpy.ops.render.render(write_still=True)
            rendered += 1

            # Clean up clip-specific prop objects before next exercise
            for o in temp_prop_objs:
                if o.name in bpy.data.objects:
                    bpy.data.objects.remove(o, do_unlink=True)

    print(f"[render_thumbnails] Rendered {rendered} thumbnails ({args.size}x{args.size} WebP, {args.samples} spp) into {thumbs_dir}")


if __name__ == "__main__":
    main()
