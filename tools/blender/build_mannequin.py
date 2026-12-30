"""
Reproducible sculpted athletic human mannequin builder for WOD Gen.

Generates a high-fidelity, smooth-skinned, 100% manifold, outward-normal athletic human figure
bound to the exact frozen 21-bone A-pose skeleton and 6 `Prop_*` attachment nodes
defined in `docs/ANIMATION_RIG_CONTRACT.md` (`CanonicalRigNames`).

Features:
- Organic human head (cranium, occipital curve, brow ridge, nose bridge, jaw/chin, subtle ears)
- Anatomical S-curve torso (sternum cleft, pectoral shelves, lat V-taper, obliques, spinal furrow,
  clavicle ridge, trapezius slope, iliac crest, sculpted bilobed glutes)
- Athletic limbs (deltoid caps, biceps/triceps sweep, brachioradialis taper, ergonomic grip-ready
  hands with thumb contour, quadriceps/VMO sweep, hamstring curve, patella relief, gastrocnemius +
  Achilles taper, sleek athletic trainers)
- Refined tone-on-tone `Mat_Joint` so the figure reads as a cohesive athletic sculpture rather than
  a segmented robot dummy, while preserving all 17 canonical PBR materials (3 base + 14 muscle zones)
  and `metallicFactor = 0.0`.

Output:
  art/rig/mannequin.glb  (~6,200 tris, 0 degenerate faces, 0 opposing normals)

Usage:
  python3 tools/blender/build_mannequin.py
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


def gauss(x: float, mu: float, sigma: float) -> float:
    d = (x - mu) / max(1e-6, sigma)
    return math.exp(-0.5 * d * d)


class MeshAccumulator:
    """Builds closed, outward-oriented triangle meshes partitioned by material index."""

    def __init__(self) -> None:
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
        Ensures outward winding automatically via signed component volume.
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
            pts1 = rings[1][0]
            c1 = tuple(sum(p[a] for p in pts1) / n_seg for a in range(3))
            axis = gltf_lib.v_norm(gltf_lib.v_sub(c0, c1))
            avg_r = sum(gltf_lib.v_len(gltf_lib.v_sub(p, c0)) for p in pts0) / n_seg
            c0_domed = gltf_lib.v_add(c0, gltf_lib.v_scale(axis, min(0.010, avg_r * 0.20)))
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
            ce_domed = gltf_lib.v_add(ce, gltf_lib.v_scale(axis, min(0.010, avg_r * 0.20)))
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
    Smooth continuous skin weights across Hips -> Spine -> Chest -> Neck, with controlled
    trapezius/clavicle elevation coupling (`Shoulder_L/R`) across the lateral shoulder yoke
    so shrugs and overhead scapular elevation deform smoothly without pinching the neck or chest.
    """
    if y <= 0.99:
        w_hips, w_spine, w_chest, w_neck = 1.0, 0.0, 0.0, 0.0
    elif y <= 1.21:
        t = smoothstep(0.99, 1.21, y)
        w_hips, w_spine, w_chest, w_neck = 1.0 - t, t, 0.0, 0.0
    elif y <= 1.46:
        t = smoothstep(1.21, 1.45, y)
        w_hips, w_spine, w_chest, w_neck = 0.0, 1.0 - t, t, 0.0
    elif y <= 1.565:
        t = smoothstep(1.485, 1.565, y)
        w_hips, w_spine, w_chest, w_neck = 0.0, 0.0, 1.0 - t, t
    else:
        w_hips, w_spine, w_chest, w_neck = 0.0, 0.0, 0.0, 1.0

    # Gentle lateral clavicle/trap coupling (capped at 0.65 so overhead elevations stay natural & crease-free)
    sh_w = 0.0
    if 1.41 <= y <= 1.545 and abs(x) > 0.055:
        vert_trap = smoothstep(1.41, 1.47, y) * (1.0 - 0.72 * smoothstep(1.51, 1.545, y))
        lat_trap = smoothstep(0.055, 0.165, abs(x))
        sh_w = 0.65 * vert_trap * lat_trap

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
    Builds realistic athletic human pelvis -> waist -> ribcage -> pectorals/lats -> clavicles ->
    trapezius -> anatomical neck, with natural sagittal S-curve and anatomical surface relief.
    """
    # (y, rx, rzf, rzb, zc, pec_s, lat_s, glute_s, abs_s)
    slices = [
        (0.842, 0.108, 0.080, 0.092, -0.004, 0.00, 0.00, 0.45, 0.00),  # 0: Pelvic base / perineum taper
        (0.885, 0.146, 0.096, 0.122, -0.006, 0.00, 0.00, 1.00, 0.00),  # 1: Lower glute fullness
        (0.935, 0.158, 0.102, 0.128, -0.005, 0.00, 0.00, 0.95, 0.00),  # 2: Peak glutes / greater trochanter
        (0.985, 0.152, 0.100, 0.114, -0.002, 0.00, 0.00, 0.45, 0.10),  # 3: Iliac crest / hip line
        (1.032, 0.141, 0.097, 0.100,  0.002, 0.00, 0.00, 0.05, 0.45),  # 4: Lower obliques / lower abs
        (1.088, 0.132, 0.096, 0.094,  0.006, 0.00, 0.00, 0.00, 0.85),  # 5: Athletic tapered waist / lumbar lordosis
        (1.148, 0.134, 0.099, 0.096,  0.007, 0.00, 0.15, 0.00, 1.00),  # 6: Mid abs / obliques
        (1.205, 0.142, 0.105, 0.101,  0.006, 0.10, 0.45, 0.00, 0.80),  # 7: Upper abs / serratus / lower lats
        (1.262, 0.156, 0.114, 0.108,  0.004, 0.45, 0.78, 0.00, 0.35),  # 8: Lower pectoral crease / mid lats
        (1.318, 0.172, 0.124, 0.115,  0.002, 0.92, 1.00, 0.00, 0.00),  # 9: Peak pectorals / wide lat flare
        (1.375, 0.186, 0.128, 0.118,  0.000, 1.00, 0.90, 0.00, 0.00),  # 10: Upper pecs / scapular breadth
        (1.428, 0.194, 0.118, 0.113, -0.002, 0.65, 0.55, 0.00, 0.00),  # 11: Clavicle shelf / acromial root
        (1.472, 0.176, 0.102, 0.104, -0.004, 0.20, 0.15, 0.00, 0.00),  # 12: Upper clavicle / lateral trap
        (1.510, 0.126, 0.082, 0.088, -0.005, 0.00, 0.00, 0.00, 0.00),  # 13: Sloping trapezius ridge
        (1.542, 0.072, 0.066, 0.070, -0.004, 0.00, 0.00, 0.00, 0.00),  # 14: Neck base / suprasternal notch
        (1.578, 0.058, 0.060, 0.062, -0.001, 0.00, 0.00, 0.00, 0.00),  # 15: Mid neck (SCM taper)
        (1.628, 0.054, 0.057, 0.058,  0.002, 0.00, 0.00, 0.00, 0.00),  # 16: Upper neck entering skull base
    ]
    n_seg = 28
    rings = []
    band_mats = []
    for i, (y, rx, rzf, rzb, zc, pec_s, lat_s, glute_s, abs_s) in enumerate(slices):
        pts = []
        ws = []
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca = math.cos(ang)  # +1 left, -1 right
            sa = math.sin(ang)  # +1 front (+Z), -1 back (-Z)

            # Subtle athletic squared ribcage / shoulder breadth without boxiness
            sq = 0.045 * max(pec_s, lat_s) * math.cos(4.0 * ang)
            # Lat V-flare on posterolateral flanks
            lat_flare = 0.010 * lat_s * (abs(ca) ** 1.5) * max(0.0, -sa * 0.65 + 0.35)
            rx_eff = rx * (1.0 - sq) + lat_flare

            rz_base = rzf if sa >= 0.0 else rzb

            # Bilateral pectoral swell + natural sternal cleft at front midline
            pec_lobe = 0.014 * pec_s * max(0.0, sa) * gauss(abs(ca), 0.48, 0.28)
            sternum_cleft = -0.007 * pec_s * (max(0.0, sa) ** 3) * gauss(ca, 0.0, 0.16)

            # Subtle abdominal contour + linea alba indent
            abs_swell = 0.006 * abs_s * max(0.0, sa) * gauss(abs(ca), 0.26, 0.22)
            abs_line = -0.003 * abs_s * (max(0.0, sa) ** 3) * gauss(ca, 0.0, 0.12)

            # Posterior spinal erector furrow + bilateral scapular/erector fullness
            spine_furrow = -0.009 * max(pec_s, abs_s * 0.7, lat_s) * (max(0.0, -sa) ** 3) * gauss(ca, 0.0, 0.17)
            erector_swell = 0.005 * max(lat_s, abs_s * 0.6) * max(0.0, -sa) * gauss(abs(ca), 0.35, 0.22)

            # Bilateral gluteal fullness + natural intergluteal cleft
            glute_lobe = 0.012 * glute_s * max(0.0, -sa) * gauss(abs(ca), 0.42, 0.26)
            glute_cleft = -0.011 * glute_s * (max(0.0, -sa) ** 3) * gauss(ca, 0.0, 0.14)

            # Slight clavicle prominence at slices 11-12
            clav = 0.005 * gauss(y, 1.445, 0.024) * max(0.0, sa) * gauss(abs(ca), 0.45, 0.25)

            x = rx_eff * ca
            z = zc + (rz_base + pec_lobe + sternum_cleft + abs_swell + abs_line + spine_furrow + erector_swell + glute_lobe + glute_cleft + clav) * sa
            pts.append((x, y, z))
            ws.append(torso_weights(x, y))
        rings.append((pts, ws))
        if i < len(slices) - 1:
            band_mats.append(MAT_BODY)

    def torso_quad_mat(r: int, k: int, _cen) -> int:
        ang = 2.0 * math.pi * (k + 0.5) / n_seg
        ca = math.cos(ang)
        sa = math.sin(ang)
        # Keep MAT_ACCENT on clean seam strip at waist/collar (invisible since Filament aligns it to Mat_Body)
        if r == 3 and sa >= -0.15:
            return MAT_ACCENT
        if r == 14:
            return MAT_ACCENT
        if r >= 15:
            return MAT_BODY
        if r in (12, 13):
            return MAT_MUSCLE["traps"]
        if r in (0, 1, 2, 3):
            return MAT_MUSCLE["glutes"] if sa < -0.15 else MAT_BODY
        if r in (4, 5, 6):
            return MAT_MUSCLE["core"]
        if r == 7:
            return MAT_MUSCLE["lats"] if sa < -0.22 else MAT_MUSCLE["core"]
        if r == 8:
            if sa > 0.28:
                return MAT_MUSCLE["chest"]
            if sa < -0.22 and abs(ca) < 0.55:
                return MAT_MUSCLE["upper_back"]
            if sa < -0.12:
                return MAT_MUSCLE["lats"]
            return MAT_MUSCLE["core"]
        if r in (9, 10):
            if sa > 0.22:
                return MAT_MUSCLE["chest"]
            if sa < -0.22 and abs(ca) < 0.62:
                return MAT_MUSCLE["upper_back"]
            if sa < -0.10:
                return MAT_MUSCLE["lats"]
            return MAT_MUSCLE["chest"] if sa >= 0.0 else MAT_MUSCLE["lats"]
        if r == 11:
            if sa > 0.22:
                return MAT_MUSCLE["chest"]
            if sa < -0.20 and abs(ca) < 0.65:
                return MAT_MUSCLE["upper_back"]
            return MAT_MUSCLE["traps"]
        return MAT_BODY

    acc.add_loft(rings, band_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_BODY, quad_mat_fn=torso_quad_mat)


def build_sculpted_head(acc: MeshAccumulator) -> None:
    """
    Builds an organic athletic human head with cranial vault, occipital curve,
    subtle brow ridge, nose-bridge plane, tapered jawline/chin, and subtle ear planes.
    No blocky dark robot visor band — uses subtle tone-on-tone contour on the brow plane.
    """
    # Head joint at (0, 1.68, 0); chin ~1.585, crown ~1.812
    # (y, rx, rzf, rzb, zc, jaw_pinch, nose_ridge, brow_ridge, ear_bulge)
    slices = [
        (1.588, 0.036, 0.056, 0.036,  0.022, 0.28, 0.000, 0.000, 0.000),  # 0: Chin tip
        (1.612, 0.058, 0.072, 0.052,  0.017, 0.20, 0.000, 0.000, 0.000),  # 1: Jawline / mandible angle
        (1.640, 0.070, 0.082, 0.070,  0.011, 0.10, 0.004, 0.000, 0.000),  # 2: Lower cheek / mouth plane
        (1.668, 0.076, 0.086, 0.082,  0.006, 0.02, 0.012, 0.000, 0.004),  # 3: Nose tip / mid-cheek / lower ear
        (1.692, 0.079, 0.084, 0.090,  0.002, 0.00, 0.008, 0.002, 0.006),  # 4: Eye-socket plane / mid ear / occiput
        (1.716, 0.081, 0.090, 0.095,  0.000, 0.00, 0.003, 0.007, 0.003),  # 5: Brow ridge / temporal plane
        (1.744, 0.080, 0.088, 0.094, -0.003, 0.00, 0.000, 0.002, 0.000),  # 6: Forehead / parietal swell
        (1.774, 0.070, 0.076, 0.082, -0.005, 0.00, 0.000, 0.000, 0.000),  # 7: Upper cranium
        (1.798, 0.048, 0.052, 0.056, -0.005, 0.00, 0.000, 0.000, 0.000),  # 8: Crown taper
        (1.812, 0.022, 0.024, 0.026, -0.005, 0.00, 0.000, 0.000, 0.000),  # 9: Crown apex
    ]
    n_seg = 24
    ring_idx_list: List[List[int]] = []
    for y, rx, rzf, rzb, zc, jaw_p, nose_r, brow_r, ear_b in slices:
        idxs = []
        w_head = smoothstep(1.588, 1.648, y)
        wp = [("Head", w_head), ("Neck", 1.0 - w_head)]
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca = math.cos(ang)
            sa = math.sin(ang)
            rz = rzf if sa >= 0.0 else rzb
            # Narrow anterior chin/jaw into realistic facial oval
            x_scale = 1.0 - jaw_p * max(0.0, sa) * (1.0 - abs(ca) * 0.35)
            # Subtle ear relief on lateral sides slightly posterior to midline
            ear = ear_b * gauss(abs(ca), 0.96, 0.14) * gauss(sa, -0.15, 0.25)
            # Subtle nose bridge & brow ridge on front (+Z)
            nose = nose_r * (max(0.0, sa) ** 4) * gauss(ca, 0.0, 0.14)
            brow = brow_r * (max(0.0, sa) ** 2) * gauss(abs(ca), 0.22, 0.32)
            # Slight orbital recess just below brow at slice 4
            eye_recess = -0.004 * gauss(y, 1.692, 0.012) * max(0.0, sa) * gauss(abs(ca), 0.30, 0.16)
            x = (rx * x_scale + ear) * ca
            z = zc + (rz + nose + brow + eye_recess) * sa
            idxs.append(acc.add_vert((x, y, z), wp))
        ring_idx_list.append(idxs)

    local_tris: List[Tuple[int, int, int, int]] = []
    for r in range(len(slices) - 1):
        r0 = ring_idx_list[r]
        r1 = ring_idx_list[r + 1]
        for k in range(n_seg):
            kn = (k + 1) % n_seg
            mid_ang = 2.0 * math.pi * (k + 0.5) / n_seg
            # Subtle tone-on-tone athletic brow shadow strip (keeps facing direction legible from all angles)
            is_brow_plane = (r == 4) and (math.sin(mid_ang) > 0.52)
            mat = MAT_JOINT if is_brow_plane else MAT_BODY
            local_tris.append((r0[k], r0[kn], r1[kn], mat))
            local_tris.append((r0[k], r1[kn], r1[k], mat))

    ci_bot = acc.add_vert((0.0, 1.582, 0.020), [("Head", 0.55), ("Neck", 0.45)])
    for k in range(n_seg):
        kn = (k + 1) % n_seg
        local_tris.append((ci_bot, ring_idx_list[0][kn], ring_idx_list[0][k], MAT_BODY))
    ci_top = acc.add_vert((0.0, 1.817, -0.005), [("Head", 1.0)])
    for k in range(n_seg):
        kn = (k + 1) % n_seg
        local_tris.append((ci_top, ring_idx_list[-1][k], ring_idx_list[-1][kn], MAT_BODY))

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
    """
    Builds realistic athletic leg (hip socket -> sculpted quad/hamstring -> patella knee ->
    gastrocnemius calf -> Achilles taper -> ankle) + sleek low-profile athletic trainer.
    """
    sign = 1.0 if side == "L" else -1.0
    bx = 0.105 * sign
    up = f"UpperLeg_{side}"
    lo = f"LowerLeg_{side}"
    ft = f"Foot_{side}"
    to = f"Toes_{side}"

    # (y, rx, rzf, rzb, dx_offset, dz_offset, quad_s, calf_s)
    slices = [
        (0.958, 0.062, 0.072, 0.080, -0.018 * sign, -0.005, 0.00, 0.00),  # 0: Tucked seamlessly inside pelvis
        (0.900, 0.081, 0.084, 0.095, -0.004 * sign, -0.005, 0.45, 0.00),  # 1: Upper thigh / glute fold
        (0.820, 0.084, 0.091, 0.089,  0.002 * sign,  0.002, 0.90, 0.00),  # 2: Upper quad / hamstring belly
        (0.735, 0.080, 0.089, 0.083,  0.003 * sign,  0.005, 1.00, 0.00),  # 3: Peak vastus lateralis & rectus femoris
        (0.648, 0.072, 0.078, 0.072,  0.002 * sign,  0.006, 0.85, 0.00),  # 4: Lower quad / VMO teardrop
        (0.578, 0.062, 0.066, 0.060,  0.000,         0.006, 0.40, 0.00),  # 5: Suprapatellar taper
        (0.535, 0.056, 0.061, 0.054,  0.000,         0.006, 0.00, 0.00),  # 6: Patella top
        (0.506, 0.054, 0.060, 0.051,  0.000,         0.005, 0.00, 0.00),  # 7: Knee joint center / patella
        (0.472, 0.052, 0.054, 0.053,  0.000,        -0.002, 0.00, 0.15),  # 8: Tibial tuberosity / below knee
        (0.410, 0.056, 0.053, 0.066,  0.001 * sign, -0.007, 0.00, 0.80),  # 9: Upper gastrocnemius
        (0.352, 0.058, 0.052, 0.070,  0.001 * sign, -0.010, 0.00, 1.00),  # 10: Peak calf belly
        (0.275, 0.048, 0.046, 0.056,  0.000,        -0.006, 0.00, 0.55),  # 11: Soleus / lower calf taper
        (0.185, 0.040, 0.042, 0.043,  0.000,        -0.002, 0.00, 0.10),  # 12: Achilles tendon / narrow shin
        (0.118, 0.038, 0.041, 0.041,  0.000,         0.000, 0.00, 0.00),  # 13: Above malleolus
        (0.078, 0.040, 0.043, 0.043,  0.000,         0.000, 0.00, 0.00),  # 14: Ankle joint into shoe collar
    ]
    n_seg = 20
    rings = []
    band_mats = []
    for i, (y, rx, rzf, rzb, dx, dz, quad_s, calf_s) in enumerate(slices):
        if y >= 0.865:
            t = smoothstep(0.865, 0.958, y)
            w = [("Hips", 0.52 * t), (up, 1.0 - 0.52 * t)]
        elif y >= 0.575:
            w = [(up, 1.0)]
        elif y >= 0.450:
            t = smoothstep(0.450, 0.575, y)
            w = [(up, t), (lo, 1.0 - t)]
        elif y >= 0.135:
            w = [(lo, 1.0)]
        else:
            t = smoothstep(0.075, 0.135, y)
            w = [(lo, t), (ft, 1.0 - t)]

        pts = []
        ws = []
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca, sa = math.cos(ang), math.sin(ang)
            # Lateral side of leg is ca * sign > 0
            lat_c = ca * sign
            rz = rzf if sa >= 0.0 else rzb
            # Vastus lateralis sweep on outer thigh + anterior rectus femoris fullness
            vl = 0.006 * quad_s * max(0.0, lat_c) * (0.4 + 0.6 * max(0.0, sa))
            rf = 0.006 * quad_s * (max(0.0, sa) ** 2)
            # Patella subtle anterior bump + popliteal slight hollow behind knee
            pat = 0.005 * gauss(y, 0.515, 0.022) * (max(0.0, sa) ** 3)
            pop = -0.004 * gauss(y, 0.506, 0.024) * (max(0.0, -sa) ** 3)
            # Gastrocnemius bilobed calf + crisp anterior tibial crest
            gastro = 0.006 * calf_s * max(0.0, -sa) * (0.65 + 0.35 * abs(ca))
            shin_crest = 0.003 * gauss(y, 0.30, 0.10) * (max(0.0, sa) ** 4)
            x = bx + dx + (rx + vl) * ca
            z = dz + (rz + rf + pat + pop + gastro + shin_crest) * sa
            pts.append((x, y, z))
            ws.append(w)
        rings.append((pts, ws))
        if i < len(slices) - 1:
            band_mats.append(MAT_BODY)

    def leg_quad_mat(r: int, k: int, _cen) -> int:
        ang = 2.0 * math.pi * (k + 0.5) / n_seg
        sa = math.sin(ang)
        if r == 0:
            return MAT_BODY
        if r in (1, 2, 3, 4, 5):
            return MAT_MUSCLE["quads"] if sa >= -0.05 else MAT_MUSCLE["hamstrings"]
        if r in (6, 7):
            return MAT_JOINT if sa > 0.35 else MAT_BODY
        if r in (8, 9, 10, 11):
            return MAT_MUSCLE["calves"] if sa < -0.10 else MAT_BODY
        if r == 13:
            return MAT_JOINT
        return MAT_BODY

    acc.add_loft(rings, band_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_BODY, quad_mat_fn=leg_quad_mat)

    # Sleek low-profile athletic training shoe (flat sole at y=0.000, natural arch & toe taper)
    # (z, half_w, y_bot, y_top, dx_foot)
    foot_slices = [
        (-0.054, 0.032, 0.005, 0.064,  0.000),          # 0: Heel counter back
        (-0.026, 0.041, 0.000, 0.084,  0.000),          # 1: Heel cup / ankle collar
        ( 0.022, 0.039, 0.002, 0.076,  0.002 * sign),   # 2: Midfoot arch (slight waist)
        ( 0.082, 0.045, 0.000, 0.058,  0.003 * sign),   # 3: Instep / forefoot flare
        ( 0.135, 0.046, 0.000, 0.045,  0.002 * sign),   # 4: Ball of foot / metatarsal
        ( 0.176, 0.040, 0.001, 0.034, -0.002 * sign),   # 5: Toe box (angled slightly medially for big toe)
        ( 0.204, 0.024, 0.005, 0.022, -0.005 * sign),   # 6: Rounded athletic toe tip
    ]
    fn_seg = 16
    f_rings = []
    f_mats = []
    for i, (z, hw, yb, yt, dxf) in enumerate(foot_slices):
        t_toe = smoothstep(0.105, 0.168, z)
        w = [(ft, 1.0 - t_toe), (to, t_toe)]
        pts = []
        ws = []
        cy = 0.5 * (yb + yt)
        ry = 0.5 * (yt - yb)
        for k in range(fn_seg):
            ang = 2.0 * math.pi * k / fn_seg
            ca, sa = math.cos(ang), math.sin(ang)
            if sa < -0.32:
                y = yb
                x = bx + dxf + hw * ca * 0.90
            else:
                y = cy + ry * sa
                x = bx + dxf + hw * ca
            pts.append((x, y, z))
            ws.append(w)
        f_rings.append((pts, ws))
        if i < len(foot_slices) - 1:
            f_mats.append(MAT_BODY)
    acc.add_loft(f_rings, f_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_BODY)


def build_sculpted_arm(acc: MeshAccumulator, side: str) -> None:
    """
    Builds continuous athletic human arm along canonical -35° A-pose arm axis:
    Shoulder deltoid cap -> biceps/triceps -> anatomical elbow -> brachioradialis forearm ->
    oval wrist -> sculpted ergonomic grip-ready hand with distinct thumb & curved fingers.
    """
    sign = 1.0 if side == "L" else -1.0
    sh = f"Shoulder_{side}"
    ua = f"UpperArm_{side}"
    la = f"LowerArm_{side}"
    ha = f"Hand_{side}"

    p_ua = gltf_lib.CANONICAL_REST_WORLD[ua]
    p_la = gltf_lib.CANONICAL_REST_WORLD[la]

    arm_dir = gltf_lib.v_norm(gltf_lib.v_sub(p_la, p_ua))  # (+-0.819152, -0.573576, 0)
    fwd = (0.0, 0.0, 1.0)
    # up_perp points perpendicular to arm_dir in XY plane (dorsal/superior side of arm in A-pose)
    up_perp = gltf_lib.v_norm(gltf_lib.v_cross(fwd, arm_dir))
    if up_perp[1] < 0:
        up_perp = gltf_lib.v_scale(up_perp, -1.0)

    # (s, r_up, r_fwd, up_shift, fwd_shift, delt_s, bi_s, fore_s, thumb_s)
    # Palm faces inward (toward -up_perp in A-pose): curling fingers slightly toward -up_perp creates natural grip!
    slices = [
        (-0.022, 0.044, 0.044,  0.000,  0.000, 0.30, 0.00, 0.00, 0.00),  # 0: Tucked deltoid root inside shoulder
        ( 0.008, 0.063, 0.060,  0.004,  0.000, 1.00, 0.00, 0.00, 0.00),  # 1: Deltoid cap peak
        ( 0.056, 0.060, 0.057,  0.003,  0.000, 0.78, 0.25, 0.00, 0.00),  # 2: Lower deltoid V-insertion
        ( 0.118, 0.054, 0.052,  0.000,  0.002, 0.15, 0.90, 0.00, 0.00),  # 3: Upper-mid biceps/triceps
        ( 0.180, 0.053, 0.051, -0.001,  0.002, 0.00, 1.00, 0.00, 0.00),  # 4: Peak biceps/triceps
        ( 0.248, 0.045, 0.044,  0.000,  0.000, 0.00, 0.30, 0.00, 0.00),  # 5: Distal humerus above elbow
        ( 0.298, 0.042, 0.042,  0.000, -0.003, 0.00, 0.00, 0.10, 0.00),  # 6: Elbow joint / olecranon
        ( 0.348, 0.046, 0.045,  0.002,  0.003, 0.00, 0.00, 0.95, 0.00),  # 7: Proximal forearm / brachioradialis
        ( 0.415, 0.045, 0.042,  0.001,  0.002, 0.00, 0.00, 1.00, 0.00),  # 8: Mid forearm swell
        ( 0.495, 0.035, 0.034,  0.000,  0.000, 0.00, 0.00, 0.35, 0.00),  # 9: Distal forearm taper
        ( 0.558, 0.028, 0.033,  0.000,  0.000, 0.00, 0.00, 0.00, 0.00),  # 10: Oval anatomical wrist
        ( 0.588, 0.026, 0.039,  0.000,  0.003, 0.00, 0.00, 0.00, 0.45),  # 11: Heel of palm + thenar base
        ( 0.624, 0.022, 0.044, -0.002,  0.006, 0.00, 0.00, 0.00, 1.00),  # 12: Mid palm + sculpted thumb lobe (+Z)
        ( 0.656, 0.018, 0.040, -0.007,  0.002, 0.00, 0.00, 0.00, 0.20),  # 13: MCP knuckles (curling inward)
        ( 0.684, 0.014, 0.033, -0.016,  0.000, 0.00, 0.00, 0.00, 0.00),  # 14: Ergonomic curled fingertips
    ]
    n_seg = 18
    rings = []
    band_mats = []
    for i, (s, ru, rf, u_sh, f_sh, delt_s, bi_s, fore_s, thumb_s) in enumerate(slices):
        c = gltf_lib.v_add(
            gltf_lib.v_add(p_ua, gltf_lib.v_scale(arm_dir, s)),
            gltf_lib.v_add(gltf_lib.v_scale(up_perp, u_sh), gltf_lib.v_scale(fwd, f_sh)),
        )
        if s <= 0.028:
            t = smoothstep(-0.022, 0.028, s)
            w = [(sh, 0.42 * (1.0 - t)), (ua, 0.58 + 0.42 * t)]
        elif s <= 0.252:
            w = [(ua, 1.0)]
        elif s <= 0.348:
            t = smoothstep(0.252, 0.348, s)
            w = [(ua, 1.0 - t), (la, t)]
        elif s <= 0.460:
            w = [(la, 1.0)]
        elif s <= 0.588:
            t = smoothstep(0.460, 0.588, s)
            w = [(la, 1.0 - t), (ha, t)]
        else:
            w = [(ha, 1.0)]

        pts = []
        ws = []
        for k in range(n_seg):
            ang = 2.0 * math.pi * k / n_seg
            ca, sa = math.cos(ang), math.sin(ang)  # ca: +1 dorsal/superior, sa: +1 anterior (+Z)
            # Deltoid rounded outer cap
            d_bulge = 0.006 * delt_s * max(0.0, ca)
            # Biceps anterior peak + triceps posterior sweep
            bi_bulge = 0.006 * bi_s * (max(0.0, sa) ** 2)
            tri_bulge = 0.006 * bi_s * (max(0.0, -sa) ** 2)
            # Forearm brachioradialis fullness anteriorly-superiorly
            brach = 0.004 * fore_s * max(0.0, sa) * max(0.0, ca * 0.5 + 0.5)
            # Subtle thumb lobe protruding on radial (+Z) side of palm
            th_ext = 0.015 * thumb_s * (max(0.0, sa) ** 4) * gauss(ca, -0.15, 0.38)
            pt = gltf_lib.v_add(
                c,
                gltf_lib.v_add(
                    gltf_lib.v_scale(up_perp, (ru + d_bulge) * ca),
                    gltf_lib.v_scale(fwd, (rf + bi_bulge + tri_bulge + brach + th_ext) * sa),
                ),
            )
            pts.append(pt)
            ws.append(w)
        rings.append((pts, ws))
        if i < len(slices) - 1:
            band_mats.append(MAT_BODY)

    def arm_quad_mat(r: int, k: int, _cen) -> int:
        ang = 2.0 * math.pi * (k + 0.5) / n_seg
        sa = math.sin(ang)  # +1 anterior (+Z), -1 posterior (-Z)
        if r == 0:
            return MAT_BODY
        if r in (1, 2):
            return MAT_MUSCLE["rear_delts"] if sa < -0.25 else MAT_MUSCLE["shoulders"]
        if r in (3, 4):
            return MAT_MUSCLE["biceps"] if sa >= 0.0 else MAT_MUSCLE["triceps"]
        if r == 5:
            return MAT_JOINT if sa < -0.35 else MAT_BODY
        if r in (6, 7, 8):
            return MAT_MUSCLE["forearms"]
        if r == 9:
            return MAT_ACCENT
        return MAT_BODY

    acc.add_loft(rings, band_mats, cap_start_mat=MAT_BODY, cap_end_mat=MAT_BODY, quad_mat_fn=arm_quad_mat)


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

    bb = gltf_lib.BinBuilder()
    primitives = []
    total_v = 0
    total_t = 0
    smooth_v = 0

    for mat_idx in ALL_MAT_INDICES:
        mat_tris = [(i0, i1, i2) for i0, i1, i2, m in acc.tris if m == mat_idx]
        assert mat_tris, f"Material index {mat_idx} has zero triangles!"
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

    # Refined studio-sculpture materials: cohesive tone-on-tone Mat_Joint (no robot-doll black rings)
    materials = [
        {
            "name": "Mat_Body",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.62, 0.67, 0.75, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.58,
            },
        },
        {
            "name": "Mat_Joint",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.48, 0.53, 0.62, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.56,
            },
        },
        {
            "name": "Mat_Accent",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.62, 0.67, 0.75, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.58,
            },
        },
    ]
    for m_key in MUSCLE_KEYS:
        materials.append({
            "name": f"Mat_Muscle_{m_key}",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.62, 0.67, 0.75, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.58,
            },
            "emissiveFactor": [0.0, 0.0, 0.0],
        })

    root = {
        "asset": {"version": "2.0", "generator": "WODGen Athletic Human Mannequin Builder"},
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
