"""
Batch-render high-DPI (224x224 px) static WebP thumbnails for WOD Gen scrolling lists.
Renders every exercise in `manifest.json` at its `teachingFrameT` and `defaultYawDeg`
onto `#090B0E` into `app/src/main/assets/animations/thumbs/<exerciseId>.webp`.

Usage:
  blender -b --python tools/blender/render_thumbnails.py -- [--ids air_squat kb_swing]
"""

import argparse
import json
import math
import os
import sys

import bpy  # type: ignore
from mathutils import Vector  # type: ignore


def parse_args() -> argparse.Namespace:
    argv = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else []
    parser = argparse.ArgumentParser(description="Batch-render 224x224 WebP thumbnails from glTF packs.")
    parser.add_argument("--ids", nargs="*", default=None, help="Optional subset of exercise IDs to render")
    parser.add_argument("--size", type=int, default=224, help="Square pixel resolution (default 224)")
    parser.add_argument(
        "--repo-root",
        default=os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..")),
    )
    return parser.parse_args(argv)


def configure_render(size: int) -> None:
    scene = bpy.context.scene
    # Use CYCLES CPU so headless LXC/CI environments render with zero OpenGL/display context.
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 12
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
    scene.render.image_settings.quality = 82

    world = bpy.data.worlds.new("ThumbWorld")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg:
        bg.inputs[0].default_value = (0.004, 0.005, 0.007, 1.0)
        bg.inputs[1].default_value = 0.85


def tint_accent_material() -> None:
    """Tints Mat_Accent to WOD Gen Volt (#D2FF3A in linear RGB) for consistent thumbnail branding."""
    mat = bpy.data.materials.get("Mat_Accent")
    if not mat or not mat.use_nodes:
        return
    bsdf = next((n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED"), None)
    if bsdf:
        bsdf.inputs["Base Color"].default_value = (0.644, 1.0, 0.042, 1.0)


def position_camera(cam_obj, target, dist: float, yaw_deg: float, pitch_deg: float = 10.0) -> None:
    tx, ty, tz = target["x"], target["y"], target["z"]
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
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
    for pack_rel, entries in by_pack.items():
        pack_path = os.path.join(assets_root, pack_rel)
        if not os.path.exists(pack_path):
            print(f"[render_thumbnails] SKIP missing pack: {pack_path}")
            continue

        bpy.ops.wm.read_factory_settings(use_empty=True)
        configure_render(args.size)
        bpy.ops.import_scene.gltf(filepath=pack_path)
        tint_accent_material()

        # 3-point studio lighting (key from front-right camera side + soft fill + rim)
        for lname, energy, rot_deg, color in [
            ("KeyLight", 4.5, (52.0, 0.0, -48.0), (1.0, 0.99, 0.98)),
            ("FillLight", 2.2, (35.0, 0.0, 45.0), (0.82, 0.89, 1.0)),
            ("RimLight", 2.0, (68.0, 0.0, 155.0), (0.76, 0.86, 1.0)),
        ]:
            light_data = bpy.data.lights.new(lname, type="SUN")
            light_data.energy = energy
            light_data.color = color
            light_obj = bpy.data.objects.new(lname, light_data)
            bpy.context.collection.objects.link(light_obj)
            light_obj.rotation_euler = tuple(math.radians(a) for a in rot_deg)

        cam_data = bpy.data.cameras.new("ThumbCam")
        cam_data.lens_unit = "FOV"
        cam_data.angle = math.radians(34.0)
        cam_obj = bpy.data.objects.new("ThumbCam", cam_data)
        bpy.context.collection.objects.link(cam_obj)
        bpy.context.scene.camera = cam_obj

        armature = next((o for o in bpy.data.objects if o.type == "ARMATURE"), None)
        actions_by_name = {}
        if armature and armature.animation_data:
            for track in list(armature.animation_data.nla_tracks):
                for strip in track.strips:
                    if strip.action:
                        actions_by_name[track.name] = strip.action
                        actions_by_name[strip.name] = strip.action
                armature.animation_data.nla_tracks.remove(track)
        for act in bpy.data.actions:
            actions_by_name[act.name] = act

        for entry in entries:
            ex_id = entry["exerciseId"]
            clip_name = entry["clipName"]
            action = actions_by_name.get(clip_name) or next(
                (a for k, a in actions_by_name.items() if k == clip_name or k.startswith(clip_name + ".")),
                None,
            )
            if armature and action:
                armature.animation_data_create()
                armature.animation_data.action = action
                f0, f1 = action.frame_range
                frame = f0 + (f1 - f0) * float(entry.get("teachingFrameT", 0.5))
                bpy.context.scene.frame_set(int(round(frame)))
                bpy.context.view_layer.update()
            position_camera(
                cam_obj,
                entry.get("target", {"x": 0.0, "y": 0.9, "z": 0.0}),
                float(entry.get("cameraDist", 4.0)) * 0.78,
                float(entry.get("defaultYawDeg", 26.0)),
            )
            out_path = os.path.join(thumbs_dir, f"{ex_id}.webp")
            bpy.context.scene.render.filepath = out_path
            bpy.ops.render.render(write_still=True)
            rendered += 1

    print(f"[render_thumbnails] Rendered {rendered} thumbnails ({args.size}x{args.size} WebP) into {thumbs_dir}")


if __name__ == "__main__":
    main()
