#!/usr/bin/env bash
# Headless Blender round-trip validator for WOD Gen glTF 2.0 animations.
# Imports a .glb into Blender, re-exports it, and verifies:
#   1. Identical 21 deforming bone names in skin.joints
#   2. Identical Inverse Bind Matrices (elementwise diff <= 1e-4)
#   3. Intact <exerciseId> animation clip name
#   4. metallicFactor == 0.0 on all mannequin materials
#
# Usage:
#   ./tools/blender/validate_roundtrip.sh art/animations/squat/air_squat.glb

set -euo pipefail

if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <path-to-clip.glb>" >&2
  exit 1
fi

INPUT_GLB="$(realpath "$1")"
if [[ ! -f "$INPUT_GLB" ]]; then
  echo "Error: file not found: $INPUT_GLB" >&2
  exit 1
fi

if ! command -v blender >/dev/null 2>&1; then
  echo "Error: 'blender' CLI not found in PATH. Run on ubuntu-5900x or install Blender 4.x." >&2
  exit 2
fi

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
ROUNDTRIP_GLB="$TMP_DIR/roundtrip.glb"

blender -b --python-expr "
import bpy
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=r'$INPUT_GLB')
bpy.ops.export_scene.gltf(
    filepath=r'$ROUNDTRIP_GLB',
    export_format='GLB',
    export_animations=True,
    export_def_bones=True,
    export_rest_position_armature=True,
)
" >/dev/null

python3 - "$INPUT_GLB" "$ROUNDTRIP_GLB" <<'PY'
import json
import struct
import sys


def load_glb(path):
    with open(path, "rb") as f:
        data = f.read()
    magic, version, length = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67 and version == 2, f"Bad GLB header in {path}"
    json_len, json_type = struct.unpack_from("<II", data, 12)
    assert json_type == 0x4E4F534A
    root = json.loads(data[20 : 20 + json_len].decode("utf-8").rstrip(" \x00"))
    bin_off = 20 + json_len
    bin_len, bin_type = struct.unpack_from("<II", data, bin_off)
    assert bin_type == 0x004E4942
    bin_chunk = data[bin_off + 8 : bin_off + 8 + bin_len]
    return root, bin_chunk


def read_ibms(root, bin_chunk):
    skin = root["skins"][0]
    acc = root["accessors"][skin["inverseBindMatrices"]]
    bv = root["bufferViews"][acc["bufferView"]]
    off = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    count = acc["count"] * 16
    return struct.unpack_from(f"<{count}f", bin_chunk, off)


orig_root, orig_bin = load_glb(sys.argv[1])
rt_root, rt_bin = load_glb(sys.argv[2])

orig_joints = [orig_root["nodes"][i]["name"] for i in orig_root["skins"][0]["joints"]]
rt_joints = [rt_root["nodes"][i]["name"] for i in rt_root["skins"][0]["joints"]]
assert set(orig_joints) == set(rt_joints), f"Joint mismatch: {orig_joints} vs {rt_joints}"
assert len(rt_joints) == 21, f"Expected 21 deforming bones, got {len(rt_joints)}"

orig_anims = [a["name"] for a in orig_root.get("animations", [])]
rt_anims = [a["name"] for a in rt_root.get("animations", [])]
assert set(orig_anims).issubset(set(rt_anims)), f"Lost animation names: {orig_anims} vs {rt_anims}"

for mat in rt_root.get("materials", []):
    m = mat.get("pbrMetallicRoughness", {}).get("metallicFactor", 0.0)
    assert abs(m) <= 1e-5, f"Non-zero metallicFactor ({m}) on {mat.get('name')}"

# Compare IBMs by joint name
orig_ibms = read_ibms(orig_root, orig_bin)
rt_ibms = read_ibms(rt_root, rt_bin)
orig_map = {name: orig_ibms[i * 16 : (i + 1) * 16] for i, name in enumerate(orig_joints)}
rt_map = {name: rt_ibms[i * 16 : (i + 1) * 16] for i, name in enumerate(rt_joints)}
max_diff = max(
    abs(a - b)
    for name in orig_joints
    for a, b in zip(orig_map[name], rt_map[name])
)
assert max_diff <= 1e-4, f"IBM drift {max_diff:.6f} exceeds 1e-4"
print(f"PASS: Round-trip clean (21 bones, clips={rt_anims}, max IBM diff={max_diff:.6f})")
PY
