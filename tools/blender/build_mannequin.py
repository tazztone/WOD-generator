"""
Reproducible sculpted athletic humanoid mannequin builder for WOD Gen.

Generates a smooth-skinned, 100% manifold, outward-normal athletic mannequin
bound to the exact frozen 21-bone A-pose skeleton and 6 `Prop_*` attachment nodes
defined in `docs/ANIMATION_RIG_CONTRACT.md` (`CanonicalRigNames`).

Output:
  art/rig/mannequin.glb  (~3,000 tris, 0 degenerate faces, 0 opposing normals)

Usage:
  python3 tools/blender/build_mannequin.py
  blender -b --python tools/blender/build_mannequin.py
"""

import math
import os
import struct
import sys
from typing import Dict, List, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
OUT_MANNEQUIN = os.path.join(REPO_ROOT, "art", "rig", "mannequin.glb")

# Material indices matching CanonicalRigNames (3 base + 14 anatomical muscle zones)
MAT_BODY = 0
MAT_JOINT = 1
MAT_ACCENT = 2

MUSCLE_KEYS: List[str] = [
    "chest",
    "shoulders",
    "rear_delts",
    "traps",
    "upper_back",
    "lats",
    "biceps",
    "triceps",
    "forearms",
    "core",
    "glutes",
    "quads",
    "hamstrings",
    "calves",
]
MAT_MUSCLE: Dict[str, int] = {key: 3 + idx for idx, key in enumerate(MUSCLE_KEYS)}
ALL_MAT_INDICES: List[int] = [MAT_BODY, MAT_JOINT, MAT_ACCENT] + [MAT_MUSCLE[k] for k in MUSCLE_KEYS]

BONE_IDX = {name: i for i, name in enumerate(gltf_lib.DEFORMING_BONES)}


def normalize_weights(pairs: List[Tuple[str, float]]) -> Tuple[Tuple[int, int, int, int], Tuple[float, float, float, float]]:
    """Aggregates, clamps to top-4 bones, and normalizes skin weights to sum=1.0."""
    agg: Dict[str, float] = {}
    for name, w in pairs:
        if w > 1e-5:
            agg[name] = agg.get(name, 0.0) + float(w)
    items = sorted(agg.items(), key=lambda kv: kv[1], reverse=True)[:4]
    if not items:
        return (0, 0, 0, 0), (1.0, 0.0, 0.0, 0.0)
    total = sum(w for _, w in items)
    j = [BONE_IDX[name] for name, _ in items]
    w = [val / total for _, val in items]
    while len(j) < 4:
        j.append(0)
        w.append(0.0)
    return (j[0], j[1], j[2], j[3]), (w[0], w[1], w[2], w[3])


def smoothstep(edge0: float, edge1: float, x: float) -> float:
    if abs(edge1 - edge0) < 1e-7:
        return 1.0 if x >= edge1 else 0.0
    t = max(0.0, min(1.0, (x - edge0) / (edge1 - edge0)))
    return t * t * (3.0 - 2.0 * t)


class MeshAccumulator:
    """Builds closed, outward-oriented triangle meshes partitioned by material index."""

    def __init__(self) -> None:
        # Per-material vertex buffers for clean glTF primitives (no cross-material seams)
        self.verts: List[Tuple[float, float, float]] = []
        self.joints: List[Tuple[int, int, int, int]] = []
        self.weights: List[Tuple[float, float, float, float]] = []
        self.tris: List[Tuple[int, int, int, int]] = []  # (i0, i1, i2, mat_idx)

    def add_vert(
        self,
        pos: Tuple[float, float, float],
        w_pairs: List[Tuple[str, float]],
    ) -> int:
        j, w = normalize_weights(w_pairs)
        idx = len(self.verts)
        self.verts.append(pos)
        self.joints.append(j)
        self.weights.append(w)
        return idx

    def add_tri(self, i0: int, i1: int, i2: int, mat: int) -> None:
        p0, p1, p2 = self.verts[i0], self.verts[i1], self.verts[i2]
        cross = gltf_lib.v_cross(gltf_lib.v_sub(p1, p0), gltf_lib.v_sub(p2, p0))
        if gltf_lib.v_len(cross) > 1e-9:
            self.tris.append((i0, i1, i2, mat))

    def add_loft(
        self,
        rings: List[Tuple[List[Tuple[float, float, float]], List[List[Tuple[str, float]]]]],
        band_mats: List[int],
        cap_start_mat: int = MAT_BODY,
        cap_end_mat: int = MAT_BODY,
        cap_start: bool = True,
        cap_end: bool = True,
        quad_mat_fn=None,
    ) -> None:
        """
        Adds a watertight lofted tube across `rings`.
        If `quad_mat_fn(r, k, centroid)` is provided, classifies each quad face cleanly
        by `(ring_idx, seg_idx, face_centroid)` so anatomical muscle zones follow exact edge loops.
        Ensures outward winding automatically using signed component volume.
        """
        n_rings = len(rings)
        n_seg = len(rings[0][0])
        ring_indices: List[List[int]] = []
        for pts, wlist in rings:
            assert len(pts) == n_seg
            idxs = [self.add_vert(pts[k], wlist[k]) for k in range(n_seg)]
            ring_indices.append(idxs)

        local_tris: List[Tuple[int, int, int, int]] = []
        for r in range(n_rings - 1):
            r0 = ring_indices[r]
            r1 = ring_indices[r + 1]
            default_m = band_mats[r]
            for k in range(n_seg):
                kn = (k + 1) % n_seg
                if quad_mat_fn is not None:
                    p00, p01 = self.verts[r0[k]], self.verts[r0[kn]]
                    p10, p11 = self.verts[r1[k]], self.verts[r1[kn]]
                    cen_q = tuple(0.25 * (p00[a] + p01[a] + p10[a] + p11[a]) for a in range(3))
                    m = quad_mat_fn(r, k, cen_q)
                else:
                    m = default_m
                local_tris.append((r0[k], r0[kn], r1[kn], m))
                local_tris.append((r0[k], r1[kn], r1[k], m))

        if cap_start:
            pts0, w0 = rings[0]
            c0 = tuple(sum(p[a] for p in pts0) / n_seg for a in range(3))
            # Slightly domed cap center to avoid flat coplanar normal artifacts
            pts1 = rings[1][0]
            c1 = tuple(sum(p[a] for p in pts1) / n_seg for a in range(3))
            axis = gltf_lib.v_norm(gltf_lib.v_sub(c0, c1))
            avg_r = sum(gltf_lib.v_len(gltf_lib.v_sub(p, c0)) for p in pts0) / n_seg
            c0_domed = gltf_lib.v_add(c0, gltf_lib.v_scale(axis, min(0.012, avg_r * 0.22)))
            ci = self.add_vert(c0_domed, w0[0])
            r0 = ring_indices[0]
            for k in range(n_seg):
                kn = (k + 1) % n_seg
                local_tris.append((ci, r0[kn], r0[k], cap_start_mat))

        if cap_end:
            pts_e, we = rings[-1]
            ce = tuple(sum(p[a] for p in pts_e) / n_seg for a in range(3))
            pts_p = rings[-2][0]
            cp = tuple(sum(p[a] for p in pts_p) / n_seg for a in range(3))
            axis = gltf_lib.v_norm(gltf_lib.v_sub(ce, cp))
            avg_r = sum(gltf_lib.v_len(gltf_lib.v_sub(p, ce)) for p in pts_e) / n_seg
            ce_domed = gltf_lib.v_add(ce, gltf_lib.v_scale(axis, min(0.012, avg_r * 0.22)))
            ci = self.add_vert(ce_domed, we[0])
            re = ring_indices[-1]
            for k in range(n_seg):
                kn = (k + 1) % n_seg
                local_tris.append((ci, re[k], re[kn], cap_end_mat))

        # Check signed volume relative to component centroid and flip all if negative (guarantees 100% outward!)
        all_vi = sorted({i for t in local_tris for i in t[:3]})
        cen = tuple(sum(self.verts[i][a] for i in all_vi) / len(all_vi) for a in range(3))
        vol = 0.0
        for i0, i1, i2, _ in local_tris:
            a = gltf_lib.v_sub(self.verts[i0], cen)
            b = gltf_lib.v_sub(self.verts[i1], cen)
            c = gltf_lib.v_sub(self.verts[i2], cen)
            vol += gltf_lib.v_dot(a, gltf_lib.v_cross(b, c)) / 6.0
        flip = vol < 0.0
        for i0, i1, i2, m in local_tris:
            if flip:
                self.add_tri(i0, i2, i1, m)
            else:
                self.add_tri(i0, i1, i2, m)


def torso_weights(x: float, y: float) -> List[Tuple[str, float]]:
    """
    Smooth continuous skin weights across Hips -> Spine -> Chest -> Neck, with anatomical
    trapezius/clavicle elevation coupling (`Shoulder_L/R`) across the upper shoulder yoke
    so barbell shrugs visibly elevate the trapezius ridge toward the ears while keeping
    the neck midline stationary.
    """
    if y <= 0.98:
        w_hips, w_spine, w_chest, w_neck = 1.0, 0.0, 0.0, 0.0
    elif y <= 1.20:
        t = smoothstep(0.98, 1.20, y)
        w_hips, w_spine, w_chest, w_neck = 1.0 - t, t, 0.0, 0.0
    elif y <= 1.46:
        t = smoothstep(1.20, 1.44, y)
        w_hips, w_spine, w_chest, w_neck = 0.0, 1.0 - t, t, 0.0
    elif y <= 1.56:
        t = smoothstep(1.48, 1.56, y)
        w_hips, w_spine, w_chest, w_neck = 0.0, 0.0, 1.0 - t, t
    else:
        w_hips, w_spine, w_chest, w_neck = 0.0, 0.0, 0.0, 1.0

    sh_w = 0.0
    if 1.40 <= y <= 1.55 and abs(x) > 0.045:
        vert_trap = smoothstep(1.40, 1.465, y) * (1.0 - 0.65 * smoothstep(1.515, 1.55, y))
        lat_trap = smoothstep(0.045, 0.155, abs(x))
        sh_w = 0.85 * vert_trap * lat_trap

    base_scale = 1.0 - sh_w
    pairs = [
        ("Hips", w_hips * base_scale),
        ("Spine", w_spine * base_scale),
        ("Chest", w_chest * base_scale),
        ("Neck", w_neck * base_scale),
    ]
    if sh_w > 1e-4:
        sh_name = "Shoulder_L" if x > 0 else "Shoulder_R"
        pairs.append((sh_name, sh_w))
    return pairs


def build_sculpted_torso(acc: MeshAccumulator) -> None:
    """
    Builds continuous athletic pelvis -> waist -> ribcage -> pectorals/lats -> traps -> neck,
    partitioned on clean edge loops into glutes, core (incl. lumbar), chest, lats, upper_back, traps.
    """
    slices = [
        (0.848, 0.118, 0.088, 0.098, -0.004, 0.0, MAT_BODY),   # 0: Pelvic base
        (0.898, 0.154, 0.106, 0.124, -0.006, 0.0, MAT_BODY),   # 1: Glute fullness
        (0.955, 0.162, 0.108, 0.120, -0.004, 0.0, MAT_BODY),   # 2: Hips crest
        (0.995, 0.148, 0.102, 0.106, -0.002, 0.0, MAT_ACCENT), # 3: Waistband bottom (Accent belt)
        (1.045, 0.138, 0.098, 0.098,  0.000, 0.0, MAT_BODY),   # 4: Waistband top
        (1.120, 0.129, 0.096, 0.096,  0.002, 0.0, MAT_BODY),   # 5: Athletic tapered waist / lumbar
        (1.185, 0.136, 0.102, 0.102,  0.003, 0.15, MAT_BODY),  # 6: Lower obliques / lower lats
        (1.255, 0.149, 0.110, 0.108,  0.005, 0.4, MAT_BODY),   # 7: Lower ribcage / lower pecs
        (1.320, 0.166, 0.120, 0.114,  0.006, 0.75, MAT_BODY),  # 8: Mid lats / pecs / rhomboids
        (1.388, 0.184, 0.128, 0.118,  0.006, 1.0, MAT_BODY),   # 9: Upper pecs / upper back / upper lats
        (1.455, 0.194, 0.118, 0.112,  0.002, 0.7, MAT_BODY),   # 10: Clavicle / shoulder shelf
        (1.505, 0.148, 0.092, 0.094, -0.002, 0.2, MAT_BODY),   # 11: Trapezius ridge
        (1.535, 0.072, 0.068, 0.070, -0.003, 0.0, MAT_ACCENT), # 12: Collar accent bottom
        (1.562, 0.062, 0.062, 0.064, -0.002, 0.0, MAT_BODY),   # 13: Collar accent top / neck base
        (1.625, 0.056, 0.058, 0.058,  0.000, 0.0, MAT_BODY),   # 14: Upper neck into head
    ]
    n_seg = 24
    rings = []
    band_mats = []
    for i, (y, rx, rzf, rzb, zc, psculpt, mat_above) in enumerate(slices):
        pts = []
        ws = []
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca = math.cos(ang)  # +1 left, -1 right
            sa = math.sin(ang)  # +1 front (+Z), -1 back (-Z)
            sq = 0.06 * psculpt * math.cos(4.0 * ang)
            rx_eff = rx * (1.0 - sq)
            rz_base = rzf if sa >= 0.0 else rzb
            pec = 0.012 * psculpt * max(0.0, sa) * (0.4 + 0.6 * math.sin(min(math.pi, abs(ca) * math.pi)))
            furrow = -0.009 * psculpt * (max(0.0, -sa) ** 3) * (1.0 - abs(ca))
            x = rx_eff * ca
            z = zc + (rz_base + pec + furrow) * sa
            pts.append((x, y, z))
            ws.append(torso_weights(x, y))
        rings.append((pts, ws))
        if i < len(slices) - 1:
            band_mats.append(mat_above)

    def torso_quad_mat(r: int, k: int, _cen) -> int:
        # Priority-ordered anatomical zone classification with zero torso gaps or ambiguous overlaps
        ang = 2.0 * math.pi * (k + 0.5) / n_seg
        ca = math.cos(ang)
        sa = math.sin(ang)
        if r == 3 or r == 12:
            return MAT_ACCENT
        if r == 13:
            return MAT_BODY
        if r in (10, 11):
            return MAT_MUSCLE["traps"]
        if r in (0, 1, 2):
            return MAT_MUSCLE["glutes"] if sa < -0.15 else MAT_BODY
        if r in (4, 5):
            # Full abdominal + oblique + posterior lumbar core wrap
            return MAT_MUSCLE["core"]
        if r == 6:
            return MAT_MUSCLE["lats"] if sa < -0.25 else MAT_MUSCLE["core"]
        if r == 7:
            if sa > 0.30:
                return MAT_MUSCLE["chest"]
            if sa < -0.20 and abs(ca) < 0.55:
                return MAT_MUSCLE["upper_back"]
            if sa < -0.15:
                return MAT_MUSCLE["lats"]
            return MAT_MUSCLE["core"]
        if r == 8:
            if sa > 0.25:
                return MAT_MUSCLE["chest"]
            if sa < -0.25 and abs(ca) < 0.62:
                return MAT_MUSCLE["upper_back"]
            if sa < -0.10:
                return MAT_MUSCLE["lats"]
            return MAT_MUSCLE["chest"] if sa >= 0.0 else MAT_MUSCLE["lats"]
        if r == 9:
            if sa > 0.20:
                return MAT_MUSCLE["chest"]
            if sa < -0.20 and abs(ca) < 0.65:
                return MAT_MUSCLE["upper_back"]
            if sa < -0.10:
                return MAT_MUSCLE["lats"]
            return MAT_MUSCLE["traps"]
        return MAT_BODY

    acc.add_loft(rings, band_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_BODY, quad_mat_fn=torso_quad_mat)


def build_sculpted_head(acc: MeshAccumulator) -> None:
    """Builds sculpted anatomical ovoid head with integrated flush dark brow/visor contour."""
    # Head joint is at (0, 1.68, 0); crown ~1.805, chin ~1.585
    # Sculpted slices from chin to crown
    slices = [
        (1.592, 0.044, 0.056, 0.042,  0.018),  # Chin
        (1.622, 0.066, 0.078, 0.064,  0.014),  # Jawline
        (1.662, 0.078, 0.088, 0.082,  0.008),  # Lower cheek / nose bridge base
        (1.686, 0.082, 0.092, 0.088,  0.004),  # Visor lower edge
        (1.716, 0.084, 0.094, 0.092,  0.002),  # Visor upper edge / brow
        (1.752, 0.080, 0.088, 0.090, -0.002),  # Upper cranium
        (1.784, 0.062, 0.068, 0.070, -0.004),  # Crown shoulder
        (1.804, 0.030, 0.034, 0.034, -0.004),  # Crown top
    ]
    n_seg = 18
    rings = []
    # Build face-by-face so the front-facing brow visor arc (slices 3->4, front angles) gets MAT_JOINT!
    ring_idx_list: List[List[int]] = []
    for y, rx, rzf, rzb, zc in slices:
        idxs = []
        w_head = smoothstep(1.59, 1.65, y)
        wp = [("Head", w_head), ("Neck", 1.0 - w_head)]
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca = math.cos(ang)
            sa = math.sin(ang)
            rz = rzf if sa >= 0.0 else rzb
            # Slight visor flush contour on front brow
            x = rx * ca
            z = zc + rz * sa
            idxs.append(acc.add_vert((x, y, z), wp))
        ring_idx_list.append(idxs)

    local_tris: List[Tuple[int, int, int, int]] = []
    for r in range(len(slices) - 1):
        r0 = ring_idx_list[r]
        r1 = ring_idx_list[r + 1]
        for k in range(n_seg):
            kn = (k + 1) % n_seg
            mid_ang = 2.0 * math.pi * (k + 0.5) / n_seg
            # Front brow visor band on slice 3->4 where sin(ang) > 0.45 (+Z face)
            is_visor = (r == 3) and (math.sin(mid_ang) > 0.45)
            mat = MAT_JOINT if is_visor else MAT_BODY
            local_tris.append((r0[k], r0[kn], r1[kn], mat))
            local_tris.append((r0[k], r1[kn], r1[k], mat))

    # Caps (chin & crown)
    ci_bot = acc.add_vert((0.0, 1.584, 0.016), [("Head", 0.5), ("Neck", 0.5)])
    for k in range(n_seg):
        kn = (k + 1) % n_seg
        local_tris.append((ci_bot, ring_idx_list[0][kn], ring_idx_list[0][k], MAT_BODY))
    ci_top = acc.add_vert((0.0, 1.812, -0.004), [("Head", 1.0)])
    for k in range(n_seg):
        kn = (k + 1) % n_seg
        local_tris.append((ci_top, ring_idx_list[-1][k], ring_idx_list[-1][kn], MAT_BODY))

    # Outward volume check
    cen = (0.0, 1.70, 0.0)
    vol = 0.0
    for i0, i1, i2, _ in local_tris:
        a = gltf_lib.v_sub(acc.verts[i0], cen)
        b = gltf_lib.v_sub(acc.verts[i1], cen)
        c = gltf_lib.v_sub(acc.verts[i2], cen)
        vol += gltf_lib.v_dot(a, gltf_lib.v_cross(b, c)) / 6.0
    for i0, i1, i2, m in local_tris:
        if vol < 0:
            acc.add_tri(i0, i2, i1, m)
        else:
            acc.add_tri(i0, i1, i2, m)


def build_sculpted_leg(acc: MeshAccumulator, side: str) -> None:
    """Builds continuous athletic leg (hip -> quad -> knee -> calf -> ankle) + sculpted sneaker foot."""
    sign = 1.0 if side == "L" else -1.0
    bx = 0.105 * sign
    up = f"UpperLeg_{side}"
    lo = f"LowerLeg_{side}"
    ft = f"Foot_{side}"
    to = f"Toes_{side}"

    # Leg loft from tucked hip socket (y=0.960) down to ankle collar (y=0.078)
    # (y, rx, rzf, rzb, dx_offset, dz_offset, mat_below)
    slices = [
        (0.960, 0.064, 0.074, 0.082, -0.018 * sign, -0.006, MAT_BODY),   # Tucked inside pelvis (seamless!)
        (0.905, 0.080, 0.086, 0.094, -0.004 * sign, -0.005, MAT_BODY),   # Upper thigh / hip transition
        (0.815, 0.082, 0.090, 0.088,  0.000,         0.003, MAT_BODY),   # Upper quad/hamstring fullness
        (0.715, 0.078, 0.086, 0.082,  0.001 * sign,  0.004, MAT_BODY),   # Mid quad
        (0.615, 0.069, 0.074, 0.070,  0.000,         0.004, MAT_BODY),   # Lower quad taper
        (0.545, 0.059, 0.063, 0.057,  0.000,         0.004, MAT_JOINT),  # Knee band top
        (0.510, 0.056, 0.061, 0.054,  0.000,         0.004, MAT_JOINT),  # Knee center
        (0.475, 0.054, 0.055, 0.054,  0.000,        -0.002, MAT_BODY),   # Knee band bottom
        (0.365, 0.057, 0.054, 0.068,  0.000,        -0.008, MAT_BODY),   # Gastrocnemius calf swell
        (0.240, 0.047, 0.046, 0.052,  0.000,        -0.004, MAT_BODY),   # Lower shin taper
        (0.125, 0.040, 0.042, 0.042,  0.000,         0.000, MAT_JOINT),  # Ankle collar top
        (0.078, 0.041, 0.044, 0.044,  0.000,         0.000, MAT_JOINT),  # Ankle center
    ]
    n_seg = 16
    rings = []
    band_mats = []
    for i, (y, rx, rzf, rzb, dx, dz, mat_below) in enumerate(slices):
        # Smooth joint skinning weights
        if y >= 0.87:
            t = smoothstep(0.87, 0.96, y)
            w = [("Hips", 0.55 * t), (up, 1.0 - 0.55 * t)]
        elif y >= 0.57:
            w = [(up, 1.0)]
        elif y >= 0.45:
            t = smoothstep(0.45, 0.57, y)
            w = [(up, t), (lo, 1.0 - t)]
        elif y >= 0.14:
            w = [(lo, 1.0)]
        else:
            t = smoothstep(0.075, 0.14, y)
            w = [(lo, t), (ft, 1.0 - t)]

        pts = []
        ws = []
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca, sa = math.cos(ang), math.sin(ang)
            rz = rzf if sa >= 0.0 else rzb
            pts.append((bx + dx + rx * ca, y, dz + rz * sa))
            ws.append(w)
        rings.append((pts, ws))
        if i < len(slices) - 1:
            band_mats.append(mat_below)

    def leg_quad_mat(r: int, k: int, _cen) -> int:
        ang = 2.0 * math.pi * (k + 0.5) / n_seg
        sa = math.sin(ang)  # +1 front (+Z), -1 back (-Z)
        if r == 0:
            return MAT_BODY
        if r in (1, 2, 3, 4):
            return MAT_MUSCLE["quads"] if sa >= 0.0 else MAT_MUSCLE["hamstrings"]
        if r in (5, 6):
            return MAT_JOINT
        if r in (7, 8):
            return MAT_MUSCLE["calves"] if sa < -0.10 else MAT_BODY
        if r == 9:
            return MAT_BODY
        return MAT_JOINT

    acc.add_loft(rings, band_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_JOINT, quad_mat_fn=leg_quad_mat)

    # Sculpted athletic sneaker / foot lofted along Z from heel (-0.056) to toe tip (+0.205), flat sole at y=0.000
    # (z, half_w, y_bot, y_top, mat_fwd)
    foot_slices = [
        (-0.054, 0.036, 0.004, 0.068, MAT_BODY),  # Heel back
        (-0.025, 0.044, 0.000, 0.086, MAT_BODY),  # Heel / ankle cup
        ( 0.030, 0.046, 0.000, 0.080, MAT_BODY),  # Midfoot / instep
        ( 0.105, 0.049, 0.000, 0.056, MAT_BODY),  # Ball of foot
        ( 0.165, 0.046, 0.000, 0.044, MAT_BODY),  # Toe box
        ( 0.202, 0.032, 0.003, 0.028, MAT_BODY),  # Toe tip
    ]
    fn_seg = 12
    f_rings = []
    f_mats = []
    for i, (z, hw, yb, yt, mf) in enumerate(foot_slices):
        # Smooth foot -> toes blend around ball of foot (z=0.10..0.16)
        t_toe = smoothstep(0.10, 0.165, z)
        w = [(ft, 1.0 - t_toe), (to, t_toe)]
        pts = []
        ws = []
        cy = 0.5 * (yb + yt)
        ry = 0.5 * (yt - yb)
        for k in range(fn_seg):
            ang = 2.0 * math.pi * k / fn_seg
            ca, sa = math.cos(ang), math.sin(ang)
            # Flatten bottom sole cleanly at y_bot
            if sa < -0.35:
                y = yb
                x = bx + hw * ca * 0.92
            else:
                y = cy + ry * sa
                x = bx + hw * ca
            pts.append((x, y, z))
            ws.append(w)
        f_rings.append((pts, ws))
        if i < len(foot_slices) - 1:
            f_mats.append(mf)
    acc.add_loft(f_rings, f_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_BODY)


def build_sculpted_arm(acc: MeshAccumulator, side: str) -> None:
    """
    Builds continuous athletic arm along exact canonical -35° A-pose arm axis:
    Shoulder -> UpperArm (deltoid + bicep/tricep) -> LowerArm (elbow + forearm) -> wrist cuff -> sculpted hand.
    """
    sign = 1.0 if side == "L" else -1.0
    sh = f"Shoulder_{side}"
    ua = f"UpperArm_{side}"
    la = f"LowerArm_{side}"
    ha = f"Hand_{side}"

    p_ua = gltf_lib.CANONICAL_REST_WORLD[ua]  # (+-0.185, 1.470, 0)
    p_la = gltf_lib.CANONICAL_REST_WORLD[la]  # (+-0.430746, 1.297927, 0)
    p_ha = gltf_lib.CANONICAL_REST_WORLD[ha]  # (+-0.660108, 1.137326, 0)

    # Arm unit axis pointing distally along A-pose arm
    arm_dir = gltf_lib.v_norm(gltf_lib.v_sub(p_la, p_ua))  # (+-0.819152, -0.573576, 0)
    # Orthonormal cross-section basis around arm_dir
    fwd = (0.0, 0.0, 1.0)
    up_perp = gltf_lib.v_norm(gltf_lib.v_cross(fwd, arm_dir))
    if up_perp[1] < 0:
        up_perp = gltf_lib.v_scale(up_perp, -1.0)

    # Distance s along arm starting from UpperArm joint (s=0.0 -> elbow s=0.30 -> wrist s=0.58 -> fingertip s=0.68)
    # Proximal deltoid cap starts smoothly at s=-0.020 tucked inside the torso shoulder shelf so arms rotating
    # forward (front rack) or downward (shrugs) never stretch a pointy horn above the shoulder.
    # (s, r_up, r_fwd, mat_distal)
    slices = [
        (-0.020, 0.044, 0.044, MAT_JOINT),   # 0: Rounded deltoid root tucked smoothly into shoulder socket
        ( 0.008, 0.062, 0.060, MAT_BODY),    # 1: Deltoid cap peak
        ( 0.068, 0.059, 0.056, MAT_BODY),    # 2: Lower deltoid taper (deltoid / bicep-tricep boundary)
        ( 0.150, 0.054, 0.052, MAT_BODY),    # 3: Mid bicep/tricep
        ( 0.245, 0.046, 0.045, MAT_JOINT),   # 4: Distal upper arm -> elbow collar
        ( 0.300, 0.043, 0.042, MAT_JOINT),   # 5: Elbow center
        ( 0.340, 0.045, 0.044, MAT_BODY),    # 6: Proximal forearm (brachioradialis)
        ( 0.430, 0.046, 0.043, MAT_BODY),    # 7: Mid forearm swell
        ( 0.520, 0.036, 0.034, MAT_ACCENT),  # 8: Wrist accent cuff start
        ( 0.556, 0.035, 0.033, MAT_JOINT),   # 9: Wrist accent cuff end -> wrist joint
        ( 0.585, 0.034, 0.038, MAT_BODY),    # 10: Hand base / palm heel
        ( 0.630, 0.026, 0.044, MAT_BODY),    # 11: Sculpted mitted palm
        ( 0.672, 0.018, 0.034, MAT_BODY),    # 12: Knuckle / fingertip curve
    ]
    n_seg = 16
    rings = []
    band_mats = []
    for i, (s, ru, rf, mat_d) in enumerate(slices):
        c = gltf_lib.v_add(p_ua, gltf_lib.v_scale(arm_dir, s))
        # Smooth joint weights along arm length (broad distal forearm -> hand blend prevents wrist candy-wrapper)
        if s <= 0.02:
            t = smoothstep(-0.025, 0.025, s)
            w = [(sh, 0.45 * (1.0 - t)), (ua, 0.55 + 0.45 * t)]
        elif s <= 0.25:
            w = [(ua, 1.0)]
        elif s <= 0.35:
            t = smoothstep(0.25, 0.35, s)
            w = [(ua, 1.0 - t), (la, t)]
        elif s <= 0.44:
            w = [(la, 1.0)]
        elif s <= 0.59:
            t = smoothstep(0.44, 0.59, s)
            w = [(la, 1.0 - t), (ha, t)]
        else:
            w = [(ha, 1.0)]

        pts = []
        ws = []
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca, sa = math.cos(ang), math.sin(ang)
            pt = gltf_lib.v_add(
                c,
                gltf_lib.v_add(gltf_lib.v_scale(up_perp, ru * ca), gltf_lib.v_scale(fwd, rf * sa)),
            )
            pts.append(pt)
            ws.append(w)
        rings.append((pts, ws))
        if i < len(slices) - 1:
            band_mats.append(mat_d)

    def arm_quad_mat(r: int, k: int, _cen) -> int:
        ang = 2.0 * math.pi * (k + 0.5) / n_seg
        sa = math.sin(ang)  # +1 anterior (+Z), -1 posterior (-Z)
        if r == 0:
            return MAT_JOINT
        if r == 1:
            return MAT_MUSCLE["rear_delts"] if sa < -0.25 else MAT_MUSCLE["shoulders"]
        if r in (2, 3):
            return MAT_MUSCLE["biceps"] if sa >= 0.0 else MAT_MUSCLE["triceps"]
        if r in (4, 5):
            return MAT_JOINT
        if r in (6, 7):
            return MAT_MUSCLE["forearms"]
        if r == 8:
            return MAT_ACCENT
        if r == 9:
            return MAT_JOINT
        return MAT_BODY

    acc.add_loft(rings, band_mats, cap_start_mat=MAT_JOINT, cap_end_mat=MAT_BODY, quad_mat_fn=arm_quad_mat)


def build_mannequin_glb(out_path: str) -> None:
    acc = MeshAccumulator()
    build_sculpted_torso(acc)
    build_sculpted_head(acc)
    build_sculpted_leg(acc, "L")
    build_sculpted_leg(acc, "R")
    build_sculpted_arm(acc, "L")
    build_sculpted_arm(acc, "R")

    # Compute smooth area-weighted vertex normals across the whole unified mesh
    v_nrm = [[0.0, 0.0, 0.0] for _ in range(len(acc.verts))]
    for i0, i1, i2, _ in acc.tris:
        p0, p1, p2 = acc.verts[i0], acc.verts[i1], acc.verts[i2]
        fn = gltf_lib.v_cross(gltf_lib.v_sub(p1, p0), gltf_lib.v_sub(p2, p0))
        for vi in (i0, i1, i2):
            v_nrm[vi][0] += fn[0]
            v_nrm[vi][1] += fn[1]
            v_nrm[vi][2] += fn[2]
    normals = [gltf_lib.v_norm(tuple(n), (0.0, 1.0, 0.0)) for n in v_nrm]

    # Verify zero inverted face normals vs vertex normals
    bad_faces = 0
    for i0, i1, i2, _ in acc.tris:
        p0, p1, p2 = acc.verts[i0], acc.verts[i1], acc.verts[i2]
        fn = gltf_lib.v_cross(gltf_lib.v_sub(p1, p0), gltf_lib.v_sub(p2, p0))
        vn = tuple(normals[i0][a] + normals[i1][a] + normals[i2][a] for a in range(3))
        if gltf_lib.v_dot(fn, vn) <= 0.0:
            bad_faces += 1
    assert bad_faces == 0, f"Found {bad_faces} inverted faces!"

    # Partition into 17 material primitives (3 base + 14 anatomical muscle zones),
    # copying exact unified positions, smooth normals, joints, and skin weights across seams.
    bb = gltf_lib.BinBuilder()
    primitives = []
    total_v = 0
    total_t = 0
    smooth_v = 0
    mat_tri_counts: Dict[int, int] = {}

    for mat_idx in ALL_MAT_INDICES:
        mat_tris = [(i0, i1, i2) for i0, i1, i2, m in acc.tris if m == mat_idx]
        assert mat_tris, f"Material index {mat_idx} has zero triangles!"
        mat_tri_counts[mat_idx] = len(mat_tris)
        remap: Dict[int, int] = {}
        local_pos: List[float] = []
        local_nrm: List[float] = []
        local_jnt: List[int] = []
        local_wgt: List[float] = []
        local_idx: List[int] = []

        for tri in mat_tris:
            for gvi in tri:
                if gvi not in remap:
                    remap[gvi] = len(remap)
                    local_pos.extend(acc.verts[gvi])
                    local_nrm.extend(normals[gvi])
                    local_jnt.extend(acc.joints[gvi])
                    w = acc.weights[gvi]
                    local_wgt.extend(w)
                    if sum(1 for x in w if x > 1e-4) > 1:
                        smooth_v += 1
                local_idx.append(remap[gvi])

        total_v += len(remap)
        total_t += len(mat_tris)

        pos_acc = bb.add_floats(local_pos, "VEC3", target=34962, include_minmax=True)
        nrm_acc = bb.add_floats(local_nrm, "VEC3", target=34962)
        jnt_raw = struct.pack(f"<{len(local_jnt)}B", *local_jnt)
        jnt_acc = bb.add_raw(jnt_raw, len(remap), 5121, "VEC4", target=34962)
        wgt_acc = bb.add_floats(local_wgt, "VEC4", target=34962)
        idx_raw = struct.pack(f"<{len(local_idx)}H", *local_idx)
        idx_acc = bb.add_raw(idx_raw, len(local_idx), 5123, "SCALAR", target=34963)

        primitives.append({
            "attributes": {
                "POSITION": pos_acc,
                "NORMAL": nrm_acc,
                "JOINTS_0": jnt_acc,
                "WEIGHTS_0": wgt_acc,
            },
            "indices": idx_acc,
            "material": mat_idx,
        })

    assert len(primitives) == len(ALL_MAT_INDICES), "Missing material primitive!"
    ibm_acc = bb.add_floats(gltf_lib.canonical_ibms_flat(), "MAT4")

    materials = [
        {
            "name": "Mat_Body",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.62, 0.67, 0.75, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.62,
            },
        },
        {
            "name": "Mat_Joint",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.12, 0.16, 0.22, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.52,
            },
        },
        {
            "name": "Mat_Accent",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.62, 0.67, 0.75, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.62,
            },
        },
    ]
    for m_key in MUSCLE_KEYS:
        materials.append({
            "name": f"Mat_Muscle_{m_key}",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.62, 0.67, 0.75, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.62,
            },
            "emissiveFactor": [0.0, 0.0, 0.0],
        })

    root = {
        "asset": {"version": "2.0", "generator": "WODGen Sculpted Mannequin Builder"},
        "scene": 0,
        "scenes": [{"name": "Scene", "nodes": [0]}],
        "nodes": gltf_lib.build_canonical_nodes(mesh_idx=0, skin_idx=0),
        "meshes": [{"name": "Mannequin", "primitives": primitives}],
        "skins": [{
            "name": "MannequinSkin",
            "inverseBindMatrices": ibm_acc,
            "joints": [gltf_lib.CANONICAL_INDEX[b] for b in gltf_lib.DEFORMING_BONES],
            "skeleton": gltf_lib.CANONICAL_INDEX["Hips"],
        }],
        "materials": materials,
        "accessors": bb.accessors,
        "bufferViews": bb.buffer_views,
        "buffers": [{"byteLength": len(bb.buf)}],
    }

    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    gltf_lib.save_glb(out_path, root, bytes(bb.buf))
    sz_kb = os.path.getsize(out_path) / 1024.0
    print(
        f"[build_mannequin] Wrote {out_path} ({sz_kb:.1f} KB): "
        f"verts={total_v}, tris={total_t}, smooth_skinned_verts={smooth_v}/{total_v}, bad_faces={bad_faces}"
    )


if __name__ == "__main__":
    build_mannequin_glb(OUT_MANNEQUIN)
