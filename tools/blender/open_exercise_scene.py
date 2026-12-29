"""
Open an exercise glTF clip in Blender with canonical studio lighting,
floor reference, and Side (0 deg) / 3/4 (32 deg) / Front (86 deg) cameras.

Usage:
  blender --python tools/blender/open_exercise_scene.py -- art/animations/squat/air_squat.glb
"""

import math
import os
import sys

import bpy  # type: ignore


def parse_target_path() -> str:
    if "--" not in sys.argv:
        raise SystemExit("Pass a .glb path after `--`, e.g. art/animations/squat/air_squat.glb")
    args = sys.argv[sys.argv.index("--") + 1 :]
    if not args:
        raise SystemExit("Missing .glb path after `--`")
    path = os.path.abspath(args[0])
    if not os.path.exists(path):
        raise SystemExit(f"File not found: {path}")
    return path


def setup_studio_cameras(target=(0.0, 0.90, 0.0), dist=4.0, pitch_deg=10.0) -> None:
    presets = [
        ("Cam_Side_0", 0.0),
        ("Cam_3Q_32", 32.0),
        ("Cam_Front_86", 86.0),
    ]
    pitch = math.radians(pitch_deg)
    tx, ty, tz = target
    for name, yaw_deg in presets:
        yaw = math.radians(yaw_deg)
        # Matches FilamentStageHost orbit convention in glTF +Z forward / +Y up
        # Blender world is Z-up (+Y back, +X right), glTF importer rotates +90 deg X.
        # Compute position in glTF Y-up then map (x, y, z)_gltf -> (x, -z, y)_blender.
        gx = tx - math.cos(yaw) * math.cos(pitch) * dist
        gy = ty + math.sin(pitch) * dist
        gz = tz + math.sin(yaw) * math.cos(pitch) * dist
        bx, by, bz = gx, -gz, gy

        cam_data = bpy.data.cameras.new(name)
        cam_data.lens_unit = "FOV"
        cam_data.angle = math.radians(36.0)
        cam_obj = bpy.data.objects.new(name, cam_data)
        bpy.context.collection.objects.link(cam_obj)
        cam_obj.location = (bx, by, bz)

        # Aim camera at target in Blender Z-up space
        from mathutils import Vector  # type: ignore

        direction = Vector((tx, -tz, ty)) - cam_obj.location
        cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
        if name == "Cam_3Q_32":
            bpy.context.scene.camera = cam_obj


def main() -> None:
    glb_path = parse_target_path()
    bpy.ops.wm.read_factory_settings(use_empty=True)

    # Dark studio background matching WodColors.Canvas (#090B0E)
    world = bpy.data.worlds.new("WodStudioWorld")
    bpy.context.scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg:
        bg.inputs[0].default_value = (0.004, 0.005, 0.007, 1.0)
        bg.inputs[1].default_value = 0.6

    bpy.ops.import_scene.gltf(filepath=glb_path)

    # Show bone axes & in-front X-ray on armature for ergonomic posing
    for obj in bpy.data.objects:
        if obj.type == "ARMATURE":
            obj.show_in_front = True
            obj.data.display_type = "OCTAHEDRAL"
            obj.data.show_names = True

    setup_studio_cameras()
    print(f"[open_exercise_scene] Loaded {glb_path} with Side/3Q/Front cameras.")


if __name__ == "__main__":
    main()
