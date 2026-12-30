"""
Builds 5 stylized studio-grade 3D machine prop `.glb` files for WOD Gen's 6 machine exercises
(`bike`, `row`, `ski`, `sled_push`, `sled_drag`, `ghd_situp`) and binds them cleanly in
`app/src/main/assets/animations/manifest.json`.

All props follow the Filament shading contract (`metallicFactor = 0.0`, satin gunmetal frame,
matte charcoal pads, neutral satin gunmetal-steel `Mat_Accent` hardware, 100% outward-oriented normals).

Usage:
  python3 tools/blender/build_machine_props.py
"""

import json
import math
import os
import shutil
import struct
import sys
from typing import Dict, List, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
ART_PROPS = os.path.join(REPO_ROOT, "art", "props")
APP_PROPS = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "animations", "props")
MANIFEST_PATH = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "animations", "manifest.json")

MAT_FRAME = 0   # Satin studio gunmetal
MAT_PAD = 1     # Matte dark charcoal cushions/grips/tires
MAT_ACCENT = 2  # Neutral satin gunmetal-steel hardware accents


class PropMeshBuilder:
    """Builds multi-material outward-normal static studio prop GLBs."""

    def __init__(self) -> None:
        self.verts: List[Tuple[float, float, float]] = []
        self.tris: List[Tuple[int, int, int, int]] = []  # (i0, i1, i2, mat)

    def _add_outward_tris(self, pts: List[Tuple[float, float, float]], local_tris: List[Tuple[int, int, int, int]]) -> None:
        base = len(self.verts)
        self.verts.extend(pts)
        cen = tuple(sum(p[a] for p in pts) / len(pts) for a in range(3))
        vol = 0.0
        for i0, i1, i2, _ in local_tris:
            a = gltf_lib.v_sub(pts[i0], cen)
            b = gltf_lib.v_sub(pts[i1], cen)
            c = gltf_lib.v_sub(pts[i2], cen)
            vol += gltf_lib.v_dot(a, gltf_lib.v_cross(b, c)) / 6.0
        flip = vol < 0.0
        for i0, i1, i2, m in local_tris:
            if flip:
                self.tris.append((base + i0, base + i2, base + i1, m))
            else:
                self.tris.append((base + i0, base + i1, base + i2, m))

    def add_box(
        self,
        center: Tuple[float, float, float],
        size: Tuple[float, float, float],
        mat: int = MAT_FRAME,
        rot_x_deg: float = 0.0,
    ) -> None:
        cx, cy, cz = center
        hx, hy, hz = size[0] * 0.5, size[1] * 0.5, size[2] * 0.5
        rx = math.radians(rot_x_deg)
        cr, sr = math.cos(rx), math.sin(rx)
        raw = [
            (-hx, -hy, -hz), (hx, -hy, -hz), (hx, hy, -hz), (-hx, hy, -hz),
            (-hx, -hy,  hz), (hx, -hy,  hz), (hx, hy,  hz), (-hx, hy,  hz),
        ]
        pts = []
        for x, y, z in raw:
            yr = y * cr - z * sr
            zr = y * sr + z * cr
            pts.append((cx + x, cy + yr, cz + zr))
        faces = [
            (0, 2, 1), (0, 3, 2), (4, 5, 6), (4, 6, 7),
            (0, 1, 5), (0, 5, 4), (2, 3, 7), (2, 7, 6),
            (0, 4, 7), (0, 7, 3), (1, 2, 6), (1, 6, 5),
        ]
        self._add_outward_tris(pts, [(a, b, c, mat) for a, b, c in faces])

    def add_tube(
        self,
        p0: Tuple[float, float, float],
        p1: Tuple[float, float, float],
        r0: float,
        r1: float = None,
        segs: int = 12,
        mat: int = MAT_FRAME,
    ) -> None:
        if r1 is None:
            r1 = r0
        axis = gltf_lib.v_sub(p1, p0)
        if gltf_lib.v_len(axis) < 1e-5:
            return
        u = gltf_lib.v_norm(axis)
        ref = (1.0, 0.0, 0.0) if abs(u[0]) < 0.85 else (0.0, 1.0, 0.0)
        v = gltf_lib.v_norm(gltf_lib.v_cross(u, ref))
        w = gltf_lib.v_norm(gltf_lib.v_cross(u, v))

        pts = []
        for k in range(segs):
            a = 2.0 * math.pi * k / segs
            ca, sa = math.cos(a), math.sin(a)
            pts.append(gltf_lib.v_add(p0, gltf_lib.v_add(gltf_lib.v_scale(v, r0 * ca), gltf_lib.v_scale(w, r0 * sa))))
        for k in range(segs):
            a = 2.0 * math.pi * k / segs
            ca, sa = math.cos(a), math.sin(a)
            pts.append(gltf_lib.v_add(p1, gltf_lib.v_add(gltf_lib.v_scale(v, r1 * ca), gltf_lib.v_scale(w, r1 * sa))))
        c0_i = len(pts); pts.append(p0)
        c1_i = len(pts); pts.append(p1)

        ltris = []
        for k in range(segs):
            kn = (k + 1) % segs
            ltris.append((k, kn, segs + kn, mat))
            ltris.append((k, segs + kn, segs + k, mat))
            ltris.append((c0_i, kn, k, mat))
            ltris.append((c1_i, segs + k, segs + kn, mat))
        self._add_outward_tris(pts, ltris)

    def add_wheel_x(
        self,
        center: Tuple[float, float, float],
        radius: float,
        width: float,
        segs: int = 24,
        mat: int = MAT_PAD,
    ) -> None:
        """Cylinder aligned along X axis (fan wheel / flywheel / bumper plate)."""
        cx, cy, cz = center
        hw = width * 0.5
        self.add_tube((cx - hw, cy, cz), (cx + hw, cy, cz), radius, radius, segs=segs, mat=mat)

    def export(self, name: str, filename: str) -> None:
        # Compute flat-shaded per-primitive vertex normals for crisp mechanical silhouettes
        bb = gltf_lib.BinBuilder()
        primitives = []
        for mat_idx in (MAT_FRAME, MAT_PAD, MAT_ACCENT):
            mtris = [(a, b, c) for a, b, c, m in self.tris if m == mat_idx]
            if not mtris:
                continue
            pos_out: List[float] = []
            nrm_out: List[float] = []
            idx_out: List[int] = []
            vi = 0
            for a, b, c in mtris:
                pa, pb, pc = self.verts[a], self.verts[b], self.verts[c]
                fn = gltf_lib.v_norm(gltf_lib.v_cross(gltf_lib.v_sub(pb, pa), gltf_lib.v_sub(pc, pa)), (0.0, 1.0, 0.0))
                for p in (pa, pb, pc):
                    pos_out.extend(p)
                    nrm_out.extend(fn)
                    idx_out.append(vi)
                    vi += 1
            pos_acc = bb.add_floats(pos_out, "VEC3", target=34962, include_minmax=True)
            nrm_acc = bb.add_floats(nrm_out, "VEC3", target=34962)
            idx_raw = struct.pack(f"<{len(idx_out)}H", *idx_out)
            idx_acc = bb.add_raw(idx_raw, len(idx_out), 5123, "SCALAR", target=34963)
            primitives.append({
                "attributes": {"POSITION": pos_acc, "NORMAL": nrm_acc},
                "indices": idx_acc,
                "material": mat_idx,
            })

        materials = [
            {
                "name": "Mat_PropFrame",
                "pbrMetallicRoughness": {
                    "baseColorFactor": [0.18, 0.21, 0.26, 1.0],
                    "metallicFactor": 0.0,
                    "roughnessFactor": 0.48,
                },
            },
            {
                "name": "Mat_PropPad",
                "pbrMetallicRoughness": {
                    "baseColorFactor": [0.08, 0.10, 0.13, 1.0],
                    "metallicFactor": 0.0,
                    "roughnessFactor": 0.72,
                },
            },
            {
                "name": "Mat_Accent",
                "pbrMetallicRoughness": {
                    "baseColorFactor": [0.32, 0.37, 0.45, 1.0],
                    "metallicFactor": 0.0,
                    "roughnessFactor": 0.44,
                },
            },
        ]
        root = {
            "asset": {"version": "2.0", "generator": "WODGen Machine Prop Builder"},
            "scene": 0,
            "scenes": [{"name": "Scene", "nodes": [0]}],
            "nodes": [{"name": name, "mesh": 0}],
            "meshes": [{"name": f"{name}Mesh", "primitives": primitives}],
            "materials": materials,
            "accessors": bb.accessors,
            "bufferViews": bb.buffer_views,
            "buffers": [{"byteLength": len(bb.buf)}],
        }
        os.makedirs(ART_PROPS, exist_ok=True)
        os.makedirs(APP_PROPS, exist_ok=True)
        art_out = os.path.join(ART_PROPS, filename)
        app_out = os.path.join(APP_PROPS, filename)
        gltf_lib.save_glb(art_out, root, bytes(bb.buf))
        shutil.copy2(art_out, app_out)
        print(f"[machine_props] {filename:20s} ({os.path.getsize(app_out)/1024:.1f} KB, tris={len(self.tris)})")


def build_assault_bike() -> None:
    """Assault/fan bike matching `bike` clip: Hips(0,0.92,-0.28), Hands(±0.24,1.29,0.20), Feet(±0.15,0.28..0.55,-0.32..-0.04)."""
    b = PropMeshBuilder()
    # Floor stabilizer feet + center spine rail
    b.add_box((0.0, 0.025, -0.46), (0.50, 0.05, 0.06), MAT_PAD)
    b.add_box((0.0, 0.025,  0.56), (0.52, 0.05, 0.06), MAT_PAD)
    b.add_box((0.0, 0.045,  0.05), (0.09, 0.06, 1.02), MAT_FRAME)
    # Main diamond frame (bottom bracket at y=0.41, z=-0.16; fan hub at y=0.56, z=+0.34)
    b.add_tube((0.0, 0.05, -0.34), (0.0, 0.84, -0.28), 0.032, 0.026, mat=MAT_FRAME)  # seat post
    b.add_tube((0.0, 0.41, -0.16), (0.0, 0.56,  0.34), 0.035, 0.035, mat=MAT_FRAME)  # down tube
    b.add_tube((0.0, 0.41, -0.16), (0.0, 0.05, -0.34), 0.030, 0.030, mat=MAT_FRAME)  # chainstay
    b.add_tube((0.0, 0.56,  0.34), (0.0, 0.05,  0.54), 0.028, 0.028, mat=MAT_FRAME)  # front fork
    # Contoured saddle right under Hips (y=0.92, z=-0.28)
    b.add_box((0.0, 0.86, -0.28), (0.20, 0.055, 0.25), MAT_PAD)
    # Bottom bracket + crank spindle + pedals
    b.add_wheel_x((0.0, 0.41, -0.16), 0.065, 0.14, segs=14, mat=MAT_FRAME)
    b.add_tube((-0.12, 0.41, -0.16), (-0.15, 0.28, -0.10), 0.015, 0.015, mat=MAT_FRAME)
    b.add_tube(( 0.12, 0.41, -0.16), ( 0.15, 0.52, -0.22), 0.015, 0.015, mat=MAT_FRAME)
    b.add_box((-0.15, 0.27, -0.10), (0.10, 0.025, 0.11), MAT_PAD)
    b.add_box(( 0.15, 0.51, -0.22), (0.10, 0.025, 0.11), MAT_PAD)
    # Iconic front fan wheel drum + Mode-Accent hub ring!
    b.add_wheel_x((0.0, 0.56, 0.34), 0.27, 0.13, segs=24, mat=MAT_PAD)
    b.add_wheel_x((0.0, 0.56, 0.34), 0.11, 0.15, segs=18, mat=MAT_ACCENT)
    # Console mast & monitor screen
    b.add_tube((0.0, 0.72, 0.34), (0.0, 1.18, 0.38), 0.024, 0.020, mat=MAT_FRAME)
    b.add_box((0.0, 1.22, 0.38), (0.18, 0.12, 0.035), MAT_PAD, rot_x_deg=-25.0)
    # Dual-action assault bike upright handlebars reaching athlete's hands (±0.24, 1.29, +0.20)
    for sign in (-1.0, 1.0):
        b.add_tube((0.12 * sign, 0.56, 0.34), (0.24 * sign, 0.56, 0.34), 0.018, 0.018, mat=MAT_FRAME)
        b.add_tube((0.24 * sign, 0.56, 0.34), (0.24 * sign, 1.28, 0.22), 0.018, 0.017, mat=MAT_FRAME)
        # Cross grip bar inside hand
        b.add_tube((0.19 * sign, 1.29, 0.20), (0.29 * sign, 1.29, 0.20), 0.021, 0.021, mat=MAT_PAD)
    b.export("AssaultBike", "assault_bike.glb")


def build_rower() -> None:
    """Concept2-style ergometer matching `row`: Hips y=0.36 z∈[-0.38,-0.02], Feet(±0.14,0.23,0.45)."""
    b = PropMeshBuilder()
    # Rear and front support legs
    b.add_box((0.0, 0.025, -0.62), (0.44, 0.05, 0.06), MAT_PAD)
    b.add_box((0.0, 0.025,  0.54), (0.48, 0.05, 0.06), MAT_PAD)
    b.add_tube((0.0, 0.04, -0.60), (0.0, 0.26, -0.56), 0.026, 0.026, mat=MAT_FRAME)
    b.add_tube((-0.18, 0.04, 0.54), (-0.06, 0.34, 0.56), 0.024, 0.024, mat=MAT_FRAME)
    b.add_tube(( 0.18, 0.04, 0.54), ( 0.06, 0.34, 0.56), 0.024, 0.024, mat=MAT_FRAME)
    # Central sleek monorail beam
    b.add_box((0.0, 0.25, -0.04), (0.08, 0.065, 1.18), MAT_FRAME)
    # Seat carriage under athlete's hips
    b.add_box((0.0, 0.31, -0.20), (0.26, 0.045, 0.24), MAT_PAD)
    # Angled dual foot stretchers at z=+0.46, y=0.22
    for sign in (-1.0, 1.0):
        b.add_box((0.14 * sign, 0.23, 0.48), (0.11, 0.24, 0.03), MAT_PAD, rot_x_deg=-32.0)
    # Front flywheel drum + Mode-Accent hub + PM5 monitor arm
    b.add_tube((0.0, 0.28, 0.50), (0.0, 0.46, 0.78), 0.032, 0.032, mat=MAT_FRAME)
    b.add_wheel_x((0.0, 0.46, 0.78), 0.22, 0.13, segs=24, mat=MAT_PAD)
    b.add_wheel_x((0.0, 0.46, 0.78), 0.09, 0.15, segs=18, mat=MAT_ACCENT)
    b.add_tube((0.0, 0.58, 0.72), (0.0, 0.86, 0.62), 0.018, 0.016, mat=MAT_FRAME)
    b.add_box((0.0, 0.90, 0.61), (0.16, 0.11, 0.03), MAT_PAD, rot_x_deg=-18.0)
    b.export("Rower", "rower.glb")


def build_skierg() -> None:
    """Concept2-style SkiErg matching `ski`: Feet at z≈-0.14, Hands y∈[0.87,1.91] z∈[0.03,0.24]."""
    b = PropMeshBuilder()
    # Anti-slip standing base deck
    b.add_box((0.0, 0.02, 0.08), (0.64, 0.04, 0.96), MAT_PAD)
    # Twin upright vertical tower rails at z=+0.48
    for sign in (-1.0, 1.0):
        b.add_tube((0.20 * sign, 0.04, 0.48), (0.18 * sign, 2.08, 0.46), 0.024, 0.022, mat=MAT_FRAME)
        # Curved top pulley arms overhanging toward athlete hands
        b.add_tube((0.18 * sign, 2.08, 0.46), (0.18 * sign, 2.04, 0.24), 0.022, 0.018, mat=MAT_FRAME)
    b.add_box((0.0, 2.06, 0.46), (0.42, 0.05, 0.06), MAT_FRAME)
    # Flywheel housing + Mode-Accent hub + mid-height monitor
    b.add_wheel_x((0.0, 0.48, 0.48), 0.21, 0.14, segs=24, mat=MAT_PAD)
    b.add_wheel_x((0.0, 0.48, 0.48), 0.09, 0.16, segs=18, mat=MAT_ACCENT)
    b.add_box((0.0, 1.30, 0.44), (0.18, 0.12, 0.035), MAT_PAD, rot_x_deg=-10.0)
    b.export("SkiErg", "skierg.glb")


def build_sled() -> None:
    """Prowler push/drag sled: poles at z=0.00 (x=±0.20, y=0..1.05), body extending +Z (0..0.78)."""
    b = PropMeshBuilder()
    # Twin steel ski runners flat on y=0.00
    for sign in (-1.0, 1.0):
        b.add_box((0.24 * sign, 0.02, 0.38), (0.08, 0.04, 0.88), MAT_FRAME)
        # Push poles directly at z=0.00 for hand alignment!
        b.add_tube((0.20 * sign, 0.04, 0.00), (0.20 * sign, 1.04, 0.00), 0.022, 0.022, mat=MAT_FRAME)
        b.add_tube((0.20 * sign, 0.72, 0.00), (0.20 * sign, 1.02, 0.00), 0.026, 0.026, mat=MAT_PAD)
    # Heavy flat cross deck + weight post + stacked bumper plates with Mode-Accent center
    b.add_box((0.0, 0.06, 0.38), (0.56, 0.045, 0.62), MAT_FRAME)
    b.add_tube((0.0, 0.08, 0.40), (0.0, 0.56, 0.40), 0.024, 0.024, mat=MAT_FRAME)
    # Horizontal bumper plates stacked on center post
    b.add_tube((0.0, 0.09, 0.40), (0.0, 0.21, 0.40), 0.22, 0.22, segs=22, mat=MAT_PAD)
    b.add_tube((0.0, 0.22, 0.40), (0.0, 0.25, 0.40), 0.14, 0.14, segs=18, mat=MAT_ACCENT)
    b.export("Sled", "sled.glb")


def build_ghd() -> None:
    """Glute-Ham Developer matching `ghd_situp`: Hips(0,0.94,-0.18), Feet(±0.14,0.61,0.61)."""
    b = PropMeshBuilder()
    # Heavy rectangular base frame on y=0.00
    b.add_box((0.0, 0.03, -0.32), (0.54, 0.06, 0.08), MAT_PAD)
    b.add_box((0.0, 0.03,  0.72), (0.56, 0.06, 0.08), MAT_PAD)
    for sign in (-1.0, 1.0):
        b.add_box((0.22 * sign, 0.04, 0.20), (0.055, 0.055, 1.04), MAT_FRAME)
        # Rear support columns up to hip pads
        b.add_tube((0.18 * sign, 0.06, -0.26), (0.18 * sign, 0.78, -0.18), 0.030, 0.028, mat=MAT_FRAME)
        # Front vertical footplate posts
        b.add_tube((0.20 * sign, 0.06, 0.68), (0.20 * sign, 0.76, 0.68), 0.028, 0.026, mat=MAT_FRAME)
    # Cross bridge & twin contoured half-moon hip/glute pads under Hips (y=0.94, z=-0.18)
    b.add_box((0.0, 0.72, -0.18), (0.44, 0.06, 0.28), MAT_FRAME)
    for sign in (-1.0, 1.0):
        b.add_tube((0.12 * sign, 0.80, -0.30), (0.12 * sign, 0.80, -0.06), 0.11, 0.11, segs=16, mat=MAT_PAD)
    # Accent frame bar + steel footplate + twin horizontal foam ankle rollers (z=+0.56, y=0.52 & 0.74)
    b.add_box((0.0, 0.42, 0.22), (0.08, 0.05, 0.88), MAT_ACCENT)
    b.add_box((0.0, 0.60, 0.72), (0.46, 0.34, 0.035), MAT_FRAME)
    b.add_wheel_x((0.0, 0.50, 0.56), 0.065, 0.46, segs=14, mat=MAT_PAD)
    b.add_wheel_x((0.0, 0.74, 0.58), 0.065, 0.46, segs=14, mat=MAT_PAD)
    b.export("GhdMachine", "ghd.glb")


def build_incline_bench() -> None:
    """
    Studio-grade adjustable 52° commercial incline bench (`incline_bench.glb`) aligned to
    `incline_db_press`:
      - Grounded front/rear T-bar stabilizer feet with matte rubber caps (`y = 0.000`)
      - Heavy central spine frame + upright hinge post + notched incline ladder rack
      - Angled telescoping backrest support strut + satin `Mat_Accent` adjustment pins
      - Angled seat pan (`-12°` thigh support) + 52° padded backrest supporting pelvis through head
    """
    b = PropMeshBuilder()

    # Grounded rubber-capped T-bar stabilizer feet (sole cleanly at y=0.000)
    b.add_box((0.0, 0.024,  0.42), (0.48, 0.048, 0.056), MAT_FRAME)
    b.add_box((0.0, 0.024, -0.44), (0.54, 0.048, 0.056), MAT_FRAME)
    for sx in (-0.255, 0.255):
        b.add_box((sx, 0.022,  0.42), (0.040, 0.044, 0.062), MAT_PAD)
    for sx in (-0.285, 0.285):
        b.add_box((sx, 0.022, -0.44), (0.040, 0.044, 0.062), MAT_PAD)

    # Central heavy steel spine connecting front & rear stabilizers
    b.add_box((0.0, 0.085, -0.01), (0.072, 0.072, 0.88), MAT_FRAME)

    # Front angled upright supporting seat pan + hinge gusset
    b.add_tube((0.0, 0.085, 0.36), (0.0, 0.385, 0.28), 0.032, 0.030, segs=12, mat=MAT_FRAME)
    b.add_tube((0.0, 0.085, 0.09), (0.0, 0.365, 0.09), 0.034, 0.032, segs=12, mat=MAT_FRAME)
    b.add_box((0.0, 0.355, 0.09), (0.14, 0.065, 0.080), MAT_ACCENT)  # Pivot hinge housing

    # Seat under-frame & contoured matte seat cushion (tilted -12° so front lifts gently under thighs)
    b.add_box((0.0, 0.372, 0.265), (0.18, 0.036, 0.31), MAT_FRAME, rot_x_deg=-12.0)
    b.add_box((0.0, 0.410, 0.270), (0.31, 0.066, 0.34), MAT_PAD, rot_x_deg=-12.0)

    # Backrest under-rail & 52° padded backrest cushion (top face flush behind spine/chest/head)
    # Center (0, 0.740, -0.181) with rot_x=+52° -> rises +Y as it extends -Z
    b.add_box((0.0, 0.710, -0.218), (0.16, 0.038, 0.78), MAT_FRAME, rot_x_deg=52.0)
    b.add_box((0.0, 0.740, -0.181), (0.30, 0.066, 0.86), MAT_PAD, rot_x_deg=52.0)

    # Rear notched adjustment ladder rack + angled telescoping support strut + accent pop-pin
    b.add_box((0.0, 0.132, -0.20), (0.095, 0.034, 0.46), MAT_ACCENT)
    b.add_tube((0.0, 0.135, -0.34), (0.0, 0.765, -0.265), 0.024, 0.022, segs=12, mat=MAT_FRAME)
    # Subtle rear transport wheels on rear foot
    for sx in (-0.21, 0.21):
        b.add_wheel_x((sx, 0.044, -0.495), radius=0.044, width=0.024, segs=16, mat=MAT_PAD)
        b.add_wheel_x((sx, 0.044, -0.495), radius=0.018, width=0.028, segs=12, mat=MAT_ACCENT)

    b.export("InclineBench", "incline_bench.glb")


def patch_manifest() -> None:
    with open(MANIFEST_PATH, "r", encoding="utf-8") as f:
        manifest = json.load(f)
    clips = manifest["clips"]

    # 1. Remove misleading PLANK_ALIGNMENT ankle-to-chest diagonal lines on quadruped/bent-knee/inverted moves
    clear_plank_guide = {
        "bird_dog", "bear_crawl", "mtn_climber", "inchworm", "hspu", "hswalk", "wall_walk",
    }
    cleared = []
    for cid in clear_plank_guide:
        if cid in clips and clips[cid].get("formGuide") == "PLANK_ALIGNMENT":
            clips[cid]["formGuide"] = "NONE"
            cleared.append(cid)

    # 2. Bind the 5 stylized machine props to all 6 machine exercises + dedicated incline_bench.glb
    machine_bindings = {
        "bike": {
            "assetPath": "animations/props/assault_bike.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": 0.0},
            "staticRotationDeg": None,
            "staticScale": None,
        },
        "row": {
            "assetPath": "animations/props/rower.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": 0.0},
            "staticRotationDeg": None,
            "staticScale": None,
        },
        "ski": {
            "assetPath": "animations/props/skierg.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": 0.0},
            "staticRotationDeg": None,
            "staticScale": None,
        },
        "sled_push": {
            "assetPath": "animations/props/sled.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": 0.16},
            "staticRotationDeg": None,
            "staticScale": None,
        },
        "sled_drag": {
            "assetPath": "animations/props/sled.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": -0.18},
            "staticRotationDeg": {"x": 0.0, "y": 180.0, "z": 0.0},
            "staticScale": None,
        },
        "ghd_situp": {
            "assetPath": "animations/props/ghd.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": 0.0},
            "staticRotationDeg": None,
            "staticScale": None,
        },
        "incline_db_press": {
            "assetPath": "animations/props/incline_bench.glb",
            "attachNode": None,
            "staticPosition": {"x": 0.0, "y": 0.0, "z": 0.0},
            "staticRotationDeg": None,
            "staticScale": None,
        },
    }
    for cid, binding in machine_bindings.items():
        if cid not in clips:
            continue
        props = [
            p for p in clips[cid].get("props", [])
            if p["assetPath"] != binding["assetPath"]
            and not (cid == "incline_db_press" and p["assetPath"] == "animations/props/bench.glb")
        ]
        props.append(binding)
        clips[cid]["props"] = props

    with open(MANIFEST_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=4, sort_keys=False)
        f.write("\n")
    print(f"[machine_props] Cleared PLANK_ALIGNMENT on {sorted(cleared)}; bound machine + incline_bench props in manifest.json")


def main() -> None:
    build_assault_bike()
    build_rower()
    build_skierg()
    build_sled()
    build_ghd()
    build_incline_bench()
    patch_manifest()


if __name__ == "__main__":
    main()
