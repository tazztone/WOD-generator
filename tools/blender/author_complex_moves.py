"""
Parametric 3D IK animation authoring tool for WOD Gen complex exercises.

Authors true multi-plane 3D animations onto the canonical 21-bone A-pose rig
with analytical 2-bone limb IK, 3D spine/pelvis/head-gaze solvers, and tight
`Prop_*` grip/barbell bindings. Outputs individual `.glb` clips under
`art/animations/<pack>/<exerciseId>.glb` with `extras` metadata (`phases`,
`teachingFrameT`, `durationSec`, `defaultYawDeg`) ready for `pack_gltf_assets.py --mark-authored`.

Usage:
  python3 tools/blender/author_complex_moves.py --group core
  python3 tools/blender/author_complex_moves.py --group olympic
  python3 tools/blender/author_complex_moves.py --group all
"""

import argparse
import math
import os
import sys
from typing import Any, Callable, Dict, List, Optional, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib  # noqa: E402

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
MANNEQUIN_GLB = os.path.join(REPO_ROOT, "art", "rig", "mannequin.glb")

# Canonical bone lengths from REST_LOCAL_OFFSETS
LEN_THIGH = 0.440
LEN_SHIN = 0.430
LEN_UPPER_ARM = 0.300
LEN_FOREARM = 0.280

# Canonical A-pose rest directions in parent bone space
REST_DIR_LEG = (0.0, -1.0, 0.0)
REST_DIR_ARM_L = gltf_lib.v_norm((0.245746, -0.172073, 0.0))
REST_DIR_ARM_R = gltf_lib.v_norm((-0.245746, -0.172073, 0.0))
REST_DIR_TOES = gltf_lib.v_norm((0.0, -0.080, 0.170))


# ---------------- Math & Interpolation Helpers ----------------

def deg(a: float) -> float:
    return math.radians(a)


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def v_lerp(a, b, t: float):
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)


def ease_cos(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 0.5 - 0.5 * math.cos(math.pi * t)


def ease_in_out_cubic(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 4 * t * t * t if t < 0.5 else 1 - ((-2 * t + 2) ** 3) / 2


def q_euler_yxz(yaw_deg: float = 0.0, pitch_deg: float = 0.0, roll_deg: float = 0.0):
    """Right-handed glTF rotation: yaw (+Y), then pitch (+X: + leans forward), then roll (+Z)."""
    qy = gltf_lib.q_from_axis_angle((0.0, 1.0, 0.0), deg(yaw_deg))
    qx = gltf_lib.q_from_axis_angle((1.0, 0.0, 0.0), deg(pitch_deg))
    qz = gltf_lib.q_from_axis_angle((0.0, 0.0, 1.0), deg(roll_deg))
    return gltf_lib.q_mul(gltf_lib.q_mul(qy, qx), qz)


def eval_keyframes(kfs: List[Tuple[float, Dict[str, Any]]], t: float, ease_fn=ease_cos) -> Dict[str, Any]:
    """Smoothly interpolates scalar & 3-tuple pose parameters across sorted `(t, dict)` keyframes."""
    t = max(0.0, min(1.0, t))
    for i in range(len(kfs) - 1):
        t0, d0 = kfs[i]
        t1, d1 = kfs[i + 1]
        if t <= t1 or i == len(kfs) - 2:
            span = max(1e-6, t1 - t0)
            u = ease_fn((t - t0) / span)
            out: Dict[str, Any] = {}
            for k in d0:
                v0, v1 = d0[k], d1[k]
                if isinstance(v0, tuple):
                    out[k] = v_lerp(v0, v1, u)
                else:
                    out[k] = lerp(float(v0), float(v1), u)
            return out
    return dict(kfs[-1][1])


# ---------------- Analytical 3D Two-Bone Limb IK ----------------

def solve_two_bone_ik(
    root_pos: Tuple[float, float, float],
    target_pos: Tuple[float, float, float],
    l1: float,
    l2: float,
    pole_dir: Tuple[float, float, float],
    max_flex_deg: float = 150.0,
) -> Tuple[Tuple[float, float, float], Tuple[float, float, float], Tuple[float, float, float]]:
    """
    Computes exact mid-joint (knee/elbow), clamped end-joint (ankle/wrist), and the
    exact orthogonalized unit bend-plane pole `pole_u` using Law of Cosines,
    clamping minimum reach so joints never fold past anatomical flexion (`max_flex_deg`).
    """
    diff = gltf_lib.v_sub(target_pos, root_pos)
    dist = gltf_lib.v_len(diff)
    cos_max_flex = math.cos(math.radians(min(168.0, max(60.0, max_flex_deg))))
    anat_min_d = math.sqrt(max(1e-4, l1 * l1 + l2 * l2 + 2.0 * l1 * l2 * cos_max_flex))
    min_d = max(abs(l1 - l2) + 0.015, anat_min_d)
    max_d = l1 + l2 - 0.0005
    clamped_d = max(min_d, min(max_d, dist))
    axis = gltf_lib.v_norm(diff, (0.0, -1.0, 0.0))
    end_pos = gltf_lib.v_add(root_pos, gltf_lib.v_scale(axis, clamped_d))

    # Orthogonalize pole vector against root->end axis with dual fallback axes
    pole_ortho = gltf_lib.v_sub(pole_dir, gltf_lib.v_scale(axis, gltf_lib.v_dot(pole_dir, axis)))
    if gltf_lib.v_len(pole_ortho) < 1e-4:
        for alt in ((0.0, 0.0, 1.0), (1.0, 0.0, 0.0), (0.0, 1.0, 0.0)):
            cand = gltf_lib.v_sub(alt, gltf_lib.v_scale(axis, gltf_lib.v_dot(alt, axis)))
            if gltf_lib.v_len(cand) >= 1e-3:
                pole_ortho = cand
                break
    pole_u = gltf_lib.v_norm(pole_ortho)

    cos_a = (l1 * l1 + clamped_d * clamped_d - l2 * l2) / (2.0 * l1 * clamped_d)
    cos_a = max(-1.0, min(1.0, cos_a))
    sin_a = math.sqrt(max(0.0, 1.0 - cos_a * cos_a))

    mid_pos = gltf_lib.v_add(
        root_pos,
        gltf_lib.v_add(
            gltf_lib.v_scale(axis, l1 * cos_a),
            gltf_lib.v_scale(pole_u, l1 * sin_a),
        ),
    )
    return mid_pos, end_pos, pole_u


def bone_world_rot_from_dir_and_up(
    rest_dir: Tuple[float, float, float],
    rest_ref: Tuple[float, float, float],
    target_dir: Tuple[float, float, float],
    target_ref: Tuple[float, float, float],
):
    """
    Constructs a twist-stabilized world quaternion rotating `rest_dir -> target_dir`
    while aligning the perpendicular reference vector `rest_ref -> target_ref`.
    """
    rd = gltf_lib.v_norm(rest_dir)
    rr = gltf_lib.v_norm(gltf_lib.v_sub(rest_ref, gltf_lib.v_scale(rd, gltf_lib.v_dot(rest_ref, rd))))
    rs = gltf_lib.v_norm(gltf_lib.v_cross(rd, rr))

    td = gltf_lib.v_norm(target_dir)
    tr_proj = gltf_lib.v_sub(target_ref, gltf_lib.v_scale(td, gltf_lib.v_dot(target_ref, td)))
    if gltf_lib.v_len(tr_proj) < 1e-4:
        alt = (0.0, 0.0, 1.0) if abs(td[2]) < 0.8 else (1.0, 0.0, 0.0)
        tr_proj = gltf_lib.v_sub(alt, gltf_lib.v_scale(td, gltf_lib.v_dot(alt, td)))
    tr = gltf_lib.v_norm(tr_proj)
    ts = gltf_lib.v_norm(gltf_lib.v_cross(td, tr))

    # M = [td, tr, ts] * [rd, rr, rs]^T -> column k of M is sum_j T_j * R_j[k]
    def col(k: int):
        return (
            td[0] * rd[k] + tr[0] * rr[k] + ts[0] * rs[k],
            td[1] * rd[k] + tr[1] * rr[k] + ts[1] * rs[k],
            td[2] * rd[k] + tr[2] * rr[k] + ts[2] * rs[k],
        )

    return gltf_lib.q_from_basis(col(0), col(1), col(2))


class RigPoseSolver:
    """Builds a full 21-bone + 6-prop pose cleanly in world space, then outputs local quaternions."""

    def __init__(self) -> None:
        self.local_t: Dict[str, Tuple[float, float, float]] = {}
        self.local_r: Dict[str, Tuple[float, float, float, float]] = {
            b: (0.0, 0.0, 0.0, 1.0) for b in gltf_lib.DEFORMING_BONES
        }
        self.wp: Dict[str, Tuple[float, float, float]] = {}
        self.wr: Dict[str, Tuple[float, float, float, float]] = {}

    def _refresh_fk(self) -> None:
        self.wp, self.wr = gltf_lib.eval_clip_fk_frame(self.local_t, self.local_r)

    def set_torso(
        self,
        hips_pos: Tuple[float, float, float],
        hips_rot,
        spine_rot=(0.0, 0.0, 0.0, 1.0),
        chest_rot=(0.0, 0.0, 0.0, 1.0),
        neck_rot=(0.0, 0.0, 0.0, 1.0),
        head_rot=(0.0, 0.0, 0.0, 1.0),
        sh_l_rot=(0.0, 0.0, 0.0, 1.0),
        sh_r_rot=(0.0, 0.0, 0.0, 1.0),
    ) -> None:
        self.local_t["Hips"] = hips_pos
        self.local_r["Hips"] = hips_rot
        self.local_r["Spine"] = spine_rot
        self.local_r["Chest"] = chest_rot
        self.local_r["Neck"] = neck_rot
        self.local_r["Head"] = head_rot
        self.local_r["Shoulder_L"] = sh_l_rot
        self.local_r["Shoulder_R"] = sh_r_rot
        self._refresh_fk()

    def aim_head_at(self, world_target: Tuple[float, float, float], blend: float = 0.75) -> None:
        """Rotates Neck + Head smoothly so the athlete's brow visor (+Z) tracks `world_target`."""
        self._refresh_fk()
        head_p = self.wp["Head"]
        to_t = gltf_lib.v_norm(gltf_lib.v_sub(world_target, head_p), (0.0, 0.0, 1.0))
        chest_r = self.wr["Chest"]
        chest_up = gltf_lib.q_rot(chest_r, (0.0, 1.0, 0.0))
        # Target world rot where local +Z = to_t and local +Y aligns near world up / chest up
        up_ref = gltf_lib.v_norm(v_lerp(chest_up, (0.0, 1.0, 0.0), 0.5))
        q_world = bone_world_rot_from_dir_and_up((0.0, 0.0, 1.0), (0.0, 1.0, 0.0), to_t, up_ref)
        q_rel = gltf_lib.q_mul(gltf_lib.q_conj(chest_r), q_world)
        # Split angle gently 40% Neck, 60% Head
        ang = 2.0 * math.acos(max(-1.0, min(1.0, abs(q_rel[3]))))
        if ang > 1e-4:
            sign = 1.0 if q_rel[3] >= 0 else -1.0
            ax = gltf_lib.v_norm((q_rel[0] * sign, q_rel[1] * sign, q_rel[2] * sign))
            clamped = min(ang * blend, deg(68.0))
            self.local_r["Neck"] = gltf_lib.q_from_axis_angle(ax, clamped * 0.40)
            self.local_r["Head"] = gltf_lib.q_from_axis_angle(ax, clamped * 0.60)
        self._refresh_fk()

    def solve_leg(
        self,
        side: str,
        ankle_target: Tuple[float, float, float],
        knee_pole: Tuple[float, float, float],
        foot_world_fwd: Tuple[float, float, float] = (0.0, 0.0, 1.0),
        foot_world_up: Tuple[float, float, float] = (0.0, 1.0, 0.0),
    ) -> None:
        self._refresh_fk()
        up_b, lo_b, ft_b = f"UpperLeg_{side}", f"LowerLeg_{side}", f"Foot_{side}"
        hip_p = self.wp[up_b]
        knee_p, ankle_p, pole_u = solve_two_bone_ik(hip_p, ankle_target, LEN_THIGH, LEN_SHIN, knee_pole)

        thigh_dir = gltf_lib.v_norm(gltf_lib.v_sub(knee_p, hip_p))
        shin_dir = gltf_lib.v_norm(gltf_lib.v_sub(ankle_p, knee_p))
        # Exact singularity-free patella (+Z) direction in the solved IK bend plane
        pat_th = gltf_lib.v_norm(
            gltf_lib.v_sub(pole_u, gltf_lib.v_scale(thigh_dir, gltf_lib.v_dot(pole_u, thigh_dir))),
            pole_u,
        )
        pat_sh = gltf_lib.v_norm(
            gltf_lib.v_sub(pole_u, gltf_lib.v_scale(shin_dir, gltf_lib.v_dot(pole_u, shin_dir))),
            pole_u,
        )
        if gltf_lib.v_len(gltf_lib.v_cross(thigh_dir, shin_dir)) > 0.08:
            tri_pat = gltf_lib.v_sub(thigh_dir, shin_dir)
            assert gltf_lib.v_dot(tri_pat, pat_th) > 0.0, f"Knee pole convention inverted on {side}"

        q_up_w = bone_world_rot_from_dir_and_up(REST_DIR_LEG, (0.0, 0.0, 1.0), thigh_dir, pat_th)
        self.local_r[up_b] = gltf_lib.q_mul(gltf_lib.q_conj(self.wr["Hips"]), q_up_w)

        q_lo_w = bone_world_rot_from_dir_and_up(REST_DIR_LEG, (0.0, 0.0, 1.0), shin_dir, pat_sh)
        self.local_r[lo_b] = gltf_lib.q_mul(gltf_lib.q_conj(q_up_w), q_lo_w)

        # Foot orientation: local +Z aligns with foot_world_fwd, local +Y aligns with foot_world_up
        q_ft_w = bone_world_rot_from_dir_and_up((0.0, 0.0, 1.0), (0.0, 1.0, 0.0), foot_world_fwd, foot_world_up)
        self.local_r[ft_b] = gltf_lib.q_mul(gltf_lib.q_conj(q_lo_w), q_ft_w)
        self._refresh_fk()

    def solve_arm(
        self,
        side: str,
        hand_target: Tuple[float, float, float],
        elbow_pole: Tuple[float, float, float],
        pronation_deg: float = 0.0,
    ) -> None:
        """
        Solves 2-bone arm IK with singularity-free bend-plane olecranon orientation (`pole_u`)
        and anatomical forearm pronation/supination split (`35% LowerArm / 65% Hand`):
          - `pronation_deg =  0°`: neutral grip (palms facing inward)
          - `pronation_deg = -90°`: supinated (palms facing athlete / up in curl)
          - `pronation_deg = +90°`: pronated (palms facing forward / down)
        """
        self._refresh_fk()
        sh_b, ua_b, la_b, ha_b = f"Shoulder_{side}", f"UpperArm_{side}", f"LowerArm_{side}", f"Hand_{side}"
        rest_d = REST_DIR_ARM_L if side == "L" else REST_DIR_ARM_R
        sh_p = self.wp[ua_b]
        elbow_p, wrist_p, pole_u = solve_two_bone_ik(
            sh_p, hand_target, LEN_UPPER_ARM, LEN_FOREARM, elbow_pole, max_flex_deg=144.0
        )

        ua_dir = gltf_lib.v_norm(gltf_lib.v_sub(elbow_p, sh_p))
        la_dir = gltf_lib.v_norm(gltf_lib.v_sub(wrist_p, elbow_p))

        # Exact singularity-free olecranon (-Z) direction in the solved IK bend plane (zero blend wobble at 0°..165°)
        olec_ua = gltf_lib.v_norm(
            gltf_lib.v_sub(pole_u, gltf_lib.v_scale(ua_dir, gltf_lib.v_dot(pole_u, ua_dir))),
            pole_u,
        )
        olec_la = gltf_lib.v_norm(
            gltf_lib.v_sub(pole_u, gltf_lib.v_scale(la_dir, gltf_lib.v_dot(pole_u, la_dir))),
            pole_u,
        )
        if gltf_lib.v_len(gltf_lib.v_cross(ua_dir, la_dir)) > 0.08:
            tri_olec = gltf_lib.v_sub(ua_dir, la_dir)
            assert gltf_lib.v_dot(tri_olec, olec_ua) > 0.0, f"Elbow pole convention inverted on {side}"

        q_ua_w = bone_world_rot_from_dir_and_up(rest_d, (0.0, 0.0, -1.0), ua_dir, olec_ua)
        self.local_r[ua_b] = gltf_lib.q_mul(gltf_lib.q_conj(self.wr[sh_b]), q_ua_w)

        q_la_base = bone_world_rot_from_dir_and_up(rest_d, (0.0, 0.0, -1.0), la_dir, olec_la)
        sign = 1.0 if side == "L" else -1.0
        axial_rad = deg(pronation_deg) * sign
        if abs(axial_rad) > 1e-4:
            q_la_w = gltf_lib.q_mul(gltf_lib.q_from_axis_angle(la_dir, axial_rad * 0.35), q_la_base)
            q_ha_w = gltf_lib.q_mul(gltf_lib.q_from_axis_angle(la_dir, axial_rad), q_la_base)
            self.local_r[la_b] = gltf_lib.q_mul(gltf_lib.q_conj(q_ua_w), q_la_w)
            self.local_r[ha_b] = gltf_lib.q_mul(gltf_lib.q_conj(q_la_w), q_ha_w)
        else:
            self.local_r[la_b] = gltf_lib.q_mul(gltf_lib.q_conj(q_ua_w), q_la_base)
            self.local_r[ha_b] = (0.0, 0.0, 0.0, 1.0)
        self._refresh_fk()

    def attach_hand_prop(self, side: str, prop_name: str, palm_offset: float = 0.036) -> None:
        """
        Locks a dumbbell/kettlebell prop cleanly to `Hand_{side}` using the hand's evaluated
        world frame so shaft rotation matches forearm pronation/supination 1:1 with zero slip.
        """
        self._refresh_fk()
        h_pos = self.wp[f"Hand_{side}"]
        q_hand = self.wr[f"Hand_{side}"]
        rest_d = REST_DIR_ARM_L if side == "L" else REST_DIR_ARM_R
        # Forearm/finger axis (+Y of dumbbell), across-palm grip axis (+X of dumbbell shaft)
        f_dir = gltf_lib.v_norm(gltf_lib.q_rot(q_hand, rest_d), (0.0, 1.0, 0.0))
        grip_axis = gltf_lib.v_norm(gltf_lib.q_rot(q_hand, (0.0, 0.0, 1.0)), (1.0, 0.0, 0.0))
        bx = gltf_lib.v_norm(
            gltf_lib.v_sub(grip_axis, gltf_lib.v_scale(f_dir, gltf_lib.v_dot(grip_axis, f_dir))),
            (1.0, 0.0, 0.0),
        )
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, f_dir))
        by = gltf_lib.v_norm(gltf_lib.v_cross(bz, bx))
        palm_pos = gltf_lib.v_add(h_pos, gltf_lib.v_scale(f_dir, palm_offset))
        self.set_prop(prop_name, palm_pos, gltf_lib.q_from_basis(bx, by, bz))

    def set_prop(self, prop_name: str, pos: Tuple[float, float, float], rot=(0.0, 0.0, 0.0, 1.0)) -> None:
        self.local_t[prop_name] = pos
        self.local_r[prop_name] = gltf_lib.q_norm(rot)


def bake_authored_clip(
    exercise_id: str,
    pack_key: str,
    duration_sec: float,
    fps: int,
    eval_frame_fn: Callable[[float, RigPoseSolver], None],
    prop_nodes_used: List[str],
    phases: List[Dict[str, Any]],
    teaching_frame_t: float,
    default_yaw_deg: float,
    form_guide: Optional[str] = None,
    motion_path_target: Optional[str] = None,
) -> str:
    """Evaluates `eval_frame_fn(t, solver)` across `[0, 1]` and writes canonical `.glb` clip."""
    n_steps = max(24, int(round(duration_sec * fps)))
    times = [duration_sec * (i / float(n_steps)) for i in range(n_steps + 1)]

    bone_rot_tracks: Dict[str, List[Tuple[float, float, float, float]]] = {b: [] for b in gltf_lib.DEFORMING_BONES}
    hips_pos_track: List[Tuple[float, float, float]] = []
    prop_pos_tracks: Dict[str, List[Tuple[float, float, float]]] = {p: [] for p in prop_nodes_used}
    prop_rot_tracks: Dict[str, List[Tuple[float, float, float, float]]] = {p: [] for p in prop_nodes_used}

    for i in range(n_steps + 1):
        t = i / float(n_steps)
        # Exact closure at t=1.0 using t=0.0
        t_eval = 0.0 if i == n_steps else t
        solver = RigPoseSolver()
        eval_frame_fn(t_eval, solver)
        hips_pos_track.append(solver.local_t.get("Hips", gltf_lib.REST_LOCAL_OFFSETS["Hips"]))
        for b in gltf_lib.DEFORMING_BONES:
            bone_rot_tracks[b].append(solver.local_r[b])
        for p in prop_nodes_used:
            prop_pos_tracks[p].append(solver.local_t.get(p, (0.0, 0.0, 0.0)))
            prop_rot_tracks[p].append(solver.local_r.get(p, (0.0, 0.0, 0.0, 1.0)))

    channels: List[Dict[str, Any]] = []
    channels.append({
        "node_name": "Hips",
        "path": "translation",
        "times": times,
        "values": [c for pt in hips_pos_track for c in pt],
        "interpolation": "LINEAR",
    })
    for b in gltf_lib.DEFORMING_BONES:
        qs = gltf_lib.ensure_hemisphere(bone_rot_tracks[b])
        channels.append({
            "node_name": b,
            "path": "rotation",
            "times": times,
            "values": [c for q in qs for c in q],
            "interpolation": "LINEAR",
        })
    for p in prop_nodes_used:
        channels.append({
            "node_name": p,
            "path": "translation",
            "times": times,
            "values": [c for pt in prop_pos_tracks[p] for c in pt],
            "interpolation": "LINEAR",
        })
        qs = gltf_lib.ensure_hemisphere(prop_rot_tracks[p])
        channels.append({
            "node_name": p,
            "path": "rotation",
            "times": times,
            "values": [c for q in qs for c in q],
            "interpolation": "LINEAR",
        })

    extras: Dict[str, Any] = {
        "durationSec": round(duration_sec, 4),
        "phases": phases,
        "teachingFrameT": round(teaching_frame_t, 4),
        "defaultYawDeg": round(default_yaw_deg, 2),
    }
    if form_guide:
        extras["formGuide"] = form_guide
    if motion_path_target:
        extras["motionPathTarget"] = motion_path_target

    out_path = os.path.join(REPO_ROOT, "art", "animations", pack_key, f"{exercise_id}.glb")
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    stats = gltf_lib.build_canonical_pack_glb(
        mannequin_glb_path=MANNEQUIN_GLB,
        clips=[{"name": exercise_id, "channels": channels, "extras": extras}],
        out_glb_path=out_path,
        verify_loop_tol=0.005,
    )
    print(f"[author] {exercise_id:18s} -> {pack_key}/{exercise_id}.glb ({n_steps+1} frames, loopGap={stats['max_loop_gap_mm']:.2f}mm)")
    return out_path


# ==============================================================================
# PHASE 3: CORE / FLOOR / QUADRUPED / ARNOLD PRESS AUTHORED MOVES
# ==============================================================================

def author_arnold_press() -> None:
    """
    Biomechanical Arnold Press (3.4 s cycle with 1.5x eccentric lowering tempo):
      SET     (0.00..0.12): Supinated front rack — elbows tucked forward-down in front of lower chest,
                            palms facing athlete (`pronation=-85°`), DB shafts horizontal side-by-side.
      PUSH    (0.12..0.44): Smooth shoulder horizontal abduction into scapular plane (~30° fwd) with
                            elbows stacked under wrists while forearms, hands, and DBs pronate 170°
                            synchronously into overhead drive.
      LOCKOUT (0.44..0.56): Crisp athletic overhead stack (`~15°` soft elbow lock, 98.4% arm reach,
                            +9° clavicle elevation), palms facing forward, DB shafts horizontal.
      LOWER   (0.56..0.92): Controlled 1.5x slower eccentric reversal back into supinated front rack.
    """
    # Compute exact lockout vertical offset above elevated shoulder for ~15° soft lock (never IK-clamps!)
    arm_reach_lock = math.sqrt(LEN_UPPER_ARM**2 + LEN_FOREARM**2 + 2 * LEN_UPPER_ARM * LEN_FOREARM * math.cos(deg(15.0)))
    assert arm_reach_lock <= (LEN_UPPER_ARM + LEN_FOREARM) * 0.992

    kfs = [
        # t, hx, hy_rel_sh (relative to elevated shoulder Y), hz, px, py, pz, pron_deg, sh_elev, sp
        # At SET: elbows tucked forward -> olecranon points +Z -> pron=-85° turns palms to face athlete (-Z), DBs horizontal!
        (0.00, {"hx": 0.155, "hy":  0.03, "hz": 0.29, "px": 0.10, "py": -0.68, "pz":  0.72, "pron": -85.0, "sh": 0.0, "sp":  1.5}),
        (0.12, {"hx": 0.155, "hy":  0.03, "hz": 0.29, "px": 0.10, "py": -0.68, "pz":  0.72, "pron": -85.0, "sh": 0.0, "sp":  1.5}),
        # Mid-arc open & rotate: shoulder externally rotates + abducts into scapular plane (~90° elbow bend, wrists stacked over elbows),
        # while forearm pronates smoothly through neutral (-85° -> -40°) so palms turn smoothly from facing-face -> neutral -> forward!
        (0.27, {"hx": 0.375, "hy":  0.24, "hz": 0.11, "px": 0.72, "py": -0.68, "pz":  0.12, "pron": -38.0, "sh": 3.5, "sp": -1.0}),
        # Overhead lockout: shoulder abducted with elbows under bar/DBs, pron=-18° aligns palms PURE FORWARD (+Z) & DB shafts HORIZONTAL (+-X)!
        (0.44, {"hx": 0.220, "hy": arm_reach_lock - 0.006, "hz": 0.02, "px": 0.88, "py": -0.40, "pz": -0.22, "pron": -18.0, "sh": 9.0, "sp": -2.0}),
        (0.56, {"hx": 0.220, "hy": arm_reach_lock - 0.006, "hz": 0.02, "px": 0.88, "py": -0.40, "pz": -0.22, "pron": -18.0, "sh": 9.0, "sp": -2.0}),
        # Controlled 1.5x slower eccentric reversal
        (0.75, {"hx": 0.375, "hy":  0.24, "hz": 0.11, "px": 0.72, "py": -0.68, "pz":  0.12, "pron": -38.0, "sh": 3.5, "sp": -1.0}),
        (0.92, {"hx": 0.155, "hy":  0.03, "hz": 0.29, "px": 0.10, "py": -0.68, "pz":  0.72, "pron": -85.0, "sh": 0.0, "sp":  1.5}),
        (1.00, {"hx": 0.155, "hy":  0.03, "hz": 0.29, "px": 0.10, "py": -0.68, "pz":  0.72, "pron": -85.0, "sh": 0.0, "sp":  1.5}),
    ]

    def eval_fn(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs, t, ease_cos)
        sh_elev = p["sh"]
        s.set_torso(
            hips_pos=(0.0, 0.950, 0.0),
            hips_rot=q_euler_yxz(0.0, 0.0, 0.0),
            spine_rot=q_euler_yxz(0.0, p["sp"] * 0.5, 0.0),
            chest_rot=q_euler_yxz(0.0, p["sp"] * 0.5, 0.0),
            head_rot=q_euler_yxz(0.0, -p["sp"] * 0.8, 0.0),
            sh_l_rot=q_euler_yxz(0.0, 0.0,  sh_elev),
            sh_r_rot=q_euler_yxz(0.0, 0.0, -sh_elev),
        )
        s.solve_leg("L", ( 0.135, 0.080, 0.0), ( 0.04, 0.0, 1.0))
        s.solve_leg("R", (-0.135, 0.080, 0.0), (-0.04, 0.0, 1.0))

        sh_y = s.wp["UpperArm_L"][1]
        hand_y = sh_y + p["hy"]
        s.solve_arm("L", ( p["hx"], hand_y, p["hz"]), ( p["px"], p["py"], p["pz"]), pronation_deg=p["pron"])
        s.solve_arm("R", (-p["hx"], hand_y, p["hz"]), (-p["px"], p["py"], p["pz"]), pronation_deg=p["pron"])

        # Lock dumbbells directly to evaluated Hand world frame so palm + DB rotate 1:1 with zero slip!
        s.attach_hand_prop("L", "Prop_Hand_L", palm_offset=0.036)
        s.attach_hand_prop("R", "Prop_Hand_R", palm_offset=0.036)

    phases = [
        {"startT": 0.0, "endT": 0.12, "phaseKey": "SET", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.12, "endT": 0.44, "phaseKey": "PUSH", "inspectT": 0.27, "cueIndex": 1},
        {"startT": 0.44, "endT": 0.56, "phaseKey": "LOCKOUT", "inspectT": 0.50, "cueIndex": 2},
        {"startT": 0.56, "endT": 0.92, "phaseKey": "LOWER", "inspectT": 0.75, "cueIndex": 1},
        {"startT": 0.92, "endT": 1.0, "phaseKey": "SET", "inspectT": 0.96, "cueIndex": 0},
    ]
    bake_authored_clip(
        "arnold_press", "strength_gym", 3.4, 30, eval_fn,
        ["Prop_Hand_R", "Prop_Hand_L"], phases,
        teaching_frame_t=0.27, default_yaw_deg=42.0,
        form_guide="LOCKOUT_STACK", motion_path_target="HAND",
    )


def author_bb_shrug() -> None:
    """
    Anatomical Straight-Arm Barbell Shrug (2.8 s cycle with 1.4x controlled eccentric):
      SET     (0.00..0.14): Relaxed depressed clavicles (-4°), straight arms hanging down
                            holding barbell cleanly at upper-thigh level (zero curling!).
      PULL    (0.14..0.42): Pure bilateral clavicular/scapular elevation (+26° local Z on
                            Shoulder_L, -26° on Shoulder_R) + subtle 4° posterior retraction,
                            heaving shoulders, traps, straight arms, and barbell ~6.5 cm straight up.
      SQUEEZE (0.42..0.60): Crisp peak trap squeeze hold [TEACHING_FRAME] with tall still head.
      LOWER   (0.60..0.90): Controlled 1.4x eccentric descent back to full scapular stretch.
    """
    GRIP_HALF = 0.245
    # Reach corresponding to ~5.5° natural soft elbow lock (zero bicep curl!)
    ARM_REACH = math.sqrt(LEN_UPPER_ARM**2 + LEN_FOREARM**2 + 2 * LEN_UPPER_ARM * LEN_FOREARM * math.cos(deg(5.5)))

    kfs = [
        # t, sh_elev (deg local Z on Shoulder_L; negated on Shoulder_R), sh_retract (deg local Y), bar_z
        (0.00, {"elev": -4.0, "ret": 0.0, "bz": 0.115}),
        (0.14, {"elev": -4.0, "ret": 0.0, "bz": 0.115}),
        (0.42, {"elev": 26.0, "ret": 4.5, "bz": 0.112}),
        (0.60, {"elev": 26.0, "ret": 4.5, "bz": 0.112}),
        (0.90, {"elev": -4.0, "ret": 0.0, "bz": 0.115}),
        (1.00, {"elev": -4.0, "ret": 0.0, "bz": 0.115}),
    ]

    def eval_fn(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs, t, ease_cos)
        elev = p["elev"]
        ret = p["ret"]
        # Steady athletic torso (3° forward lean so bar brushes front of thighs cleanly; head stays plumb still!)
        s.set_torso(
            hips_pos=(0.0, 0.950, 0.0),
            hips_rot=q_euler_yxz(0.0, 0.0, 0.0),
            spine_rot=q_euler_yxz(0.0, 1.5, 0.0),
            chest_rot=q_euler_yxz(0.0, 1.5, 0.0),
            neck_rot=q_euler_yxz(0.0, -1.5, 0.0),
            head_rot=q_euler_yxz(0.0, -1.5, 0.0),
            # Positive local Z on Shoulder_L elevates (+X -> +Y); negative local Z on Shoulder_R elevates (-X -> +Y)
            sh_l_rot=q_euler_yxz(-ret, 0.0,  elev),
            sh_r_rot=q_euler_yxz( ret, 0.0, -elev),
        )
        s.solve_leg("L", ( 0.145, 0.080, 0.0), ( 0.04, 0.0, 1.0))
        s.solve_leg("R", (-0.145, 0.080, 0.0), (-0.04, 0.0, 1.0))

        # Place hands straight below elevated shoulders at exact straight-arm reach (elbow bend ~5.5°, zero curl!)
        sh_l = s.wp["UpperArm_L"]
        dx = GRIP_HALF - sh_l[0]
        dz = p["bz"] - sh_l[2]
        horiz_sq = dx * dx + dz * dz
        dy = -math.sqrt(max(0.01, ARM_REACH * ARM_REACH - horiz_sq))
        hand_y = sh_l[1] + dy

        # Pronated overhand grip (+85°), olecranon pointing cleanly backward-outward
        s.solve_arm("L", ( GRIP_HALF, hand_y, p["bz"]), ( 0.25, 0.0, -1.0), pronation_deg=85.0)
        s.solve_arm("R", (-GRIP_HALF, hand_y, p["bz"]), (-0.25, 0.0, -1.0), pronation_deg=85.0)

        # Lock Prop_Barbell cleanly into evaluated palm midpoint
        h_l = s.wp["Hand_L"]
        h_r = s.wp["Hand_R"]
        f_l = gltf_lib.v_norm(gltf_lib.v_sub(h_l, s.wp["LowerArm_L"]), (0.0, -1.0, 0.0))
        f_r = gltf_lib.v_norm(gltf_lib.v_sub(h_r, s.wp["LowerArm_R"]), (0.0, -1.0, 0.0))
        palm_l = gltf_lib.v_add(h_l, gltf_lib.v_scale(f_l, 0.028))
        palm_r = gltf_lib.v_add(h_r, gltf_lib.v_scale(f_r, 0.028))
        bar_pos = (0.0, 0.5 * (palm_l[1] + palm_r[1]), 0.5 * (palm_l[2] + palm_r[2]))
        s.set_prop("Prop_Barbell", bar_pos, (0.0, 0.0, 0.0, 1.0))

    phases = [
        {"startT": 0.0, "endT": 0.14, "phaseKey": "SET", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.14, "endT": 0.42, "phaseKey": "PULL", "inspectT": 0.28, "cueIndex": 1},
        {"startT": 0.42, "endT": 0.60, "phaseKey": "SQUEEZE", "inspectT": 0.50, "cueIndex": 2},
        {"startT": 0.60, "endT": 0.90, "phaseKey": "LOWER", "inspectT": 0.75, "cueIndex": 1},
        {"startT": 0.90, "endT": 1.0, "phaseKey": "SET", "inspectT": 0.95, "cueIndex": 0},
    ]
    bake_authored_clip(
        "bb_shrug", "strength_gym", 2.8, 30, eval_fn,
        ["Prop_Barbell"], phases,
        teaching_frame_t=0.50, default_yaw_deg=38.0,
        form_guide="BAR_PATH_LINE", motion_path_target="HAND",
    )


def author_russian_twist() -> None:
    """
    Athletic 3D Russian Twist:
      45° V-sit recline, tall neutral spine, hovered bent legs with subtle counter-balance hip sway,
      symmetrical +-52° ribcage rotation (Spine + Chest + head gaze follow), hands sweeping low outside each hip.
    """
    kfs = [
        # t, twist_deg (+ left, - right), hand_pos, counter_leg_x
        (0.00, {"tw":   0.0, "hx":  0.00, "hy": 0.54, "hz": 0.34, "lx":  0.00}),
        (0.25, {"tw":  54.0, "hx":  0.34, "hy": 0.29, "hz": 0.16, "lx": -0.05}),
        (0.50, {"tw":   0.0, "hx":  0.00, "hy": 0.54, "hz": 0.34, "lx":  0.00}),
        (0.75, {"tw": -54.0, "hx": -0.34, "hy": 0.29, "hz": 0.16, "lx":  0.05}),
        (1.00, {"tw":   0.0, "hx":  0.00, "hy": 0.54, "hz": 0.34, "lx":  0.00}),
    ]

    def eval_fn(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs, t, ease_cos)
        tw = p["tw"]
        # Seated on sit-bones (y=0.145 clears sculpted glute mesh cleanly above y=0)
        s.set_torso(
            hips_pos=(0.0, 0.145, -0.06),
            hips_rot=q_euler_yxz(-tw * 0.08, -36.0, 0.0),
            spine_rot=q_euler_yxz(tw * 0.42, -4.0, -tw * 0.06),
            chest_rot=q_euler_yxz(tw * 0.58, 6.0, -tw * 0.08),
        )
        # Hovered bent legs with slight counter-balance sway
        lx = p["lx"]
        s.solve_leg("L", ( 0.095 + lx, 0.22, 0.64), ( 0.06 + lx, 1.0, 0.25), (0.0, 0.72, 0.69), (0.0, 0.69, -0.72))
        s.solve_leg("R", (-0.095 + lx, 0.22, 0.64), (-0.06 + lx, 1.0, 0.25), (0.0, 0.72, 0.69), (0.0, 0.69, -0.72))

        # Hands clasped together sweeping outside each hip
        hp_c = (p["hx"], p["hy"], p["hz"])
        s.solve_arm("L", (hp_c[0] + 0.025, hp_c[1], hp_c[2]), ( 0.55, -0.55, 0.35))
        s.solve_arm("R", (hp_c[0] - 0.025, hp_c[1], hp_c[2]), (-0.55, -0.55, 0.35))
        s.aim_head_at(hp_c, blend=0.55)

    phases = [
        {"startT": 0.0, "endT": 0.12, "phaseKey": "SET", "inspectT": 0.04, "cueIndex": 0},
        {"startT": 0.12, "endT": 0.48, "phaseKey": "SQUEEZE", "inspectT": 0.25, "cueIndex": 1},
        {"startT": 0.48, "endT": 1.0, "phaseKey": "REACH", "inspectT": 0.75, "cueIndex": 2},
    ]
    bake_authored_clip(
        "russian_twist", "dynamic_core", 2.4, 30, eval_fn, [], phases,
        teaching_frame_t=0.25, default_yaw_deg=44.0,
        form_guide="NONE", motion_path_target="HAND",
    )


def author_tgu() -> None:
    """
    True 3D Multi-Plane Turkish Get-Up (with horizontal-grip dumbbell in R hand):
      0.00 (SET)     : Supine start — R knee bent, L leg angled out, L arm 40° out, R arm locked vertical overhead.
      0.12 (DRIVE_UP): Roll onto L elbow (true 3D roll/yaw!).
      0.22 (DRIVE_UP): Tall L hand post + high hip bridge (sweeping L leg cleanly underneath).
      0.36 (DRIVE_UP): Tall half-kneeling press stack [TEACHING_FRAME] — L knee grounded, R foot planted forward, R arm plumb vertical!
      0.50..0.58 (LOCKOUT): Full standing overhead lockout.
      0.68 -> 0.78 -> 0.88 -> 1.00: Exact controlled reverse back to supine.
    """
    kfs = [
        # Supine start (head toward -Z, feet toward +Z; hips_pitch = -86° lies on back; cleared for back/glute mesh thickness)
        (0.00, {
            "hp": (0.00, 0.165, -0.05), "hyaw": 0.0, "hpitch": -86.0, "hroll": 0.0,
            "sp_p": 4.0, "sp_y": 0.0, "ch_p": 4.0, "ch_y": 0.0,
            "af_r": (-0.16, 0.08,  0.44), "kp_r": (-0.10, 1.0,  0.15), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.28, 0.105,  0.76), "kp_l": ( 0.10, 1.0,  0.10), "ff_l": (0.2, 0.6, 0.75),
            "hl":   ( 0.48, 0.085, -0.28), "pl":   ( 0.60, -0.4, -0.20),
            "hr_off": (0.0, 0.57, 0.02), "gaze": 0.85,
        }),
        # Roll onto L elbow (true 3D torso roll + pitch up!)
        (0.13, {
            "hp": (0.02, 0.185, -0.02), "hyaw": 14.0, "hpitch": -54.0, "hroll": -22.0,
            "sp_p": 8.0, "sp_y": -10.0, "ch_p": 6.0, "ch_y": -12.0,
            "af_r": (-0.17, 0.08,  0.44), "kp_r": (-0.15, 1.0,  0.20), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.28, 0.105,  0.74), "kp_l": ( 0.15, 1.0,  0.10), "ff_l": (0.2, 0.5, 0.82),
            "hl":   ( 0.44, 0.095, -0.14), "pl":   ( 0.35, -0.95, -0.45),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.85,
        }),
        # Tall L hand post + high hip bridge (sweeping L leg back under hips)
        (0.24, {
            "hp": (0.02, 0.415,  0.04), "hyaw": 18.0, "hpitch": -26.0, "hroll": -18.0,
            "sp_p": 6.0, "sp_y": -12.0, "ch_p": 4.0, "ch_y": -10.0,
            "af_r": (-0.16, 0.08,  0.42), "kp_r": (-0.12, 0.7,  0.70), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.18, 0.105,  0.18), "kp_l": ( 0.30, 0.1,  0.90), "ff_l": (0.1, 0.0, 1.0),
            "hl":   ( 0.38, 0.095, -0.26), "pl":   ( 0.60, 0.1, -0.60),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.85,
        }),
        # Tall half-kneeling stack [TEACHING_FRAME]: L knee grounded behind, R foot planted forward, R arm plumb vertical!
        (0.36, {
            "hp": (0.00, 0.585,  0.04), "hyaw": 4.0, "hpitch": 2.0, "hroll": 0.0,
            "sp_p": 0.0, "sp_y": 0.0, "ch_p": 0.0, "ch_y": 0.0,
            "af_r": (-0.14, 0.08,  0.42), "kp_r": (-0.08, 0.2,  1.00), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.12, 0.225, -0.44), "kp_l": ( 0.06, -0.45, 0.88), "ff_l": (0.0, -0.68, 0.73),
            "hl":   ( 0.42, 0.88,  0.04), "pl":   ( 0.70, -0.5, -0.40),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.55,
        }),
        # Full standing overhead lockout
        (0.50, {
            "hp": (0.00, 0.95,  0.00), "hyaw": 0.0, "hpitch": 0.0, "hroll": 0.0,
            "sp_p": 0.0, "sp_y": 0.0, "ch_p": 0.0, "ch_y": 0.0,
            "af_r": (-0.13, 0.08,  0.02), "kp_r": (-0.05, 0.0,  1.00), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.13, 0.08, -0.02), "kp_l": ( 0.05, 0.0,  1.00), "ff_l": (0.0, 0.0, 1.0),
            "hl":   ( 0.40, 1.00,  0.02), "pl":   ( 0.65, -0.5, -0.50),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.15,
        }),
        (0.58, {
            "hp": (0.00, 0.95,  0.00), "hyaw": 0.0, "hpitch": 0.0, "hroll": 0.0,
            "sp_p": 0.0, "sp_y": 0.0, "ch_p": 0.0, "ch_y": 0.0,
            "af_r": (-0.13, 0.08,  0.02), "kp_r": (-0.05, 0.0,  1.00), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.13, 0.08, -0.02), "kp_l": ( 0.05, 0.0,  1.00), "ff_l": (0.0, 0.0, 1.0),
            "hl":   ( 0.40, 1.00,  0.02), "pl":   ( 0.65, -0.5, -0.50),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.15,
        }),
        # Controlled reverse: half-kneel -> tall hand post -> elbow -> supine
        (0.70, {
            "hp": (0.00, 0.585,  0.04), "hyaw": 4.0, "hpitch": 2.0, "hroll": 0.0,
            "sp_p": 0.0, "sp_y": 0.0, "ch_p": 0.0, "ch_y": 0.0,
            "af_r": (-0.14, 0.08,  0.42), "kp_r": (-0.08, 0.2,  1.00), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.12, 0.225, -0.44), "kp_l": ( 0.06, -0.45, 0.88), "ff_l": (0.0, -0.68, 0.73),
            "hl":   ( 0.42, 0.88,  0.04), "pl":   ( 0.70, -0.5, -0.40),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.55,
        }),
        (0.80, {
            "hp": (0.02, 0.415,  0.04), "hyaw": 18.0, "hpitch": -26.0, "hroll": -18.0,
            "sp_p": 6.0, "sp_y": -12.0, "ch_p": 4.0, "ch_y": -10.0,
            "af_r": (-0.16, 0.08,  0.42), "kp_r": (-0.12, 0.7,  0.70), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.18, 0.105,  0.18), "kp_l": ( 0.30, 0.1,  0.90), "ff_l": (0.1, 0.0, 1.0),
            "hl":   ( 0.38, 0.095, -0.26), "pl":   ( 0.60, 0.1, -0.60),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.85,
        }),
        (0.90, {
            "hp": (0.02, 0.185, -0.02), "hyaw": 14.0, "hpitch": -54.0, "hroll": -22.0,
            "sp_p": 8.0, "sp_y": -10.0, "ch_p": 6.0, "ch_y": -12.0,
            "af_r": (-0.17, 0.08,  0.44), "kp_r": (-0.15, 1.0,  0.20), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.28, 0.105,  0.74), "kp_l": ( 0.15, 1.0,  0.10), "ff_l": (0.2, 0.5, 0.82),
            "hl":   ( 0.44, 0.095, -0.14), "pl":   ( 0.35, -0.95, -0.45),
            "hr_off": (0.0, 0.57, 0.0), "gaze": 0.85,
        }),
        (1.00, {
            "hp": (0.00, 0.165, -0.05), "hyaw": 0.0, "hpitch": -86.0, "hroll": 0.0,
            "sp_p": 4.0, "sp_y": 0.0, "ch_p": 4.0, "ch_y": 0.0,
            "af_r": (-0.16, 0.08,  0.44), "kp_r": (-0.10, 1.0,  0.15), "ff_r": (0.0, 0.0, 1.0),
            "af_l": ( 0.28, 0.105,  0.76), "kp_l": ( 0.10, 1.0,  0.10), "ff_l": (0.2, 0.6, 0.75),
            "hl":   ( 0.48, 0.085, -0.28), "pl":   ( 0.60, -0.4, -0.20),
            "hr_off": (0.0, 0.57, 0.02), "gaze": 0.85,
        }),
    ]

    def eval_fn(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs, t, ease_cos)
        s.set_torso(
            hips_pos=p["hp"],
            hips_rot=q_euler_yxz(p["hyaw"], p["hpitch"], p["hroll"]),
            spine_rot=q_euler_yxz(p["sp_y"], p["sp_p"], 0.0),
            chest_rot=q_euler_yxz(p["ch_y"], p["ch_p"], 0.0),
        )
        s.solve_leg("R", p["af_r"], p["kp_r"], p["ff_r"])
        s.solve_leg("L", p["af_l"], p["kp_l"], p["ff_l"])
        s.solve_arm("L", p["hl"], p["pl"])

        # Right arm ALWAYS stacked plumb vertical straight above R shoulder!
        sh_r = s.wp["UpperArm_R"]
        hr_target = gltf_lib.v_add(sh_r, p["hr_off"])
        s.solve_arm("R", hr_target, (-0.5, 0.0, -0.5))

        # Horizontal-grip dumbbell stacked cleanly over R hand
        h_r = s.wp["Hand_R"]
        f_r = gltf_lib.v_norm(gltf_lib.v_sub(h_r, s.wp["LowerArm_R"]), (0.0, 1.0, 0.0))
        bx = gltf_lib.v_norm(gltf_lib.v_sub((1.0, 0.0, 0.0), gltf_lib.v_scale(f_r, f_r[0])), (1.0, 0.0, 0.0))
        by = f_r
        bz = gltf_lib.v_norm(gltf_lib.v_cross(bx, by))
        by = gltf_lib.v_norm(gltf_lib.v_cross(bz, bx))
        palm_r = gltf_lib.v_add(h_r, gltf_lib.v_scale(f_r, 0.035))
        s.set_prop("Prop_Hand_R", palm_r, gltf_lib.q_from_basis(bx, by, bz))

        # Keep eyes locked on the dumbbell during floor/post/kneel phases!
        if p["gaze"] > 0.05:
            s.aim_head_at(h_r, blend=p["gaze"])

    phases = [
        {"startT": 0.0, "endT": 0.12, "phaseKey": "SET", "inspectT": 0.04, "cueIndex": 0},
        {"startT": 0.12, "endT": 0.44, "phaseKey": "DRIVE_UP", "inspectT": 0.36, "cueIndex": 1},
        {"startT": 0.44, "endT": 0.60, "phaseKey": "LOCKOUT", "inspectT": 0.52, "cueIndex": 2},
        {"startT": 0.60, "endT": 0.90, "phaseKey": "LOWER", "inspectT": 0.74, "cueIndex": 2},
        {"startT": 0.90, "endT": 1.0, "phaseKey": "SET", "inspectT": 0.95, "cueIndex": 0},
    ]
    bake_authored_clip(
        "tgu", "dynamic_core", 5.6, 30, eval_fn, ["Prop_Hand_R"], phases,
        teaching_frame_t=0.36, default_yaw_deg=34.0,
        form_guide="NONE", motion_path_target="HAND",
    )


def author_side_plank() -> None:
    """
    True 90° Forearm-Supported Side Plank:
      Body aligned along Z (head toward +Z, feet toward -Z) rolled cleanly onto right side
      so chest faces -X (directly toward Side 0° and 3/4 24° camera!).
      Bottom R elbow directly under R shoulder (y=0.05), R forearm resting flat on floor pointing -X (forward from chest).
      Legs stacked straight with lower foot outer edge grounded; top L arm reaching straight skyward!
      Subtle athletic isometric hip-lift brace cycle.
    """
    # Build side plank orientation:
    # Start upright (+Y head, +Z front, +X left).
    # Rotate +90° around Y (so front faces +X? Wait: -90° around Y makes +Z face -X toward camera!).
    # Wait: let's construct exact orthonormal basis for the torso!
    #   torso_up (+Y_local, hips->head): diagonal along (+Z, +Y) at slope angle alpha!
    #   torso_fwd (+Z_local, chest front): facing -X (toward camera at yaw=0..30°!)
    #   torso_left (+X_local, right->left shoulder): perpendicular in YZ plane pointing UP-BACK!
    # Verify right-hand rule: torso_left x torso_up = torso_fwd (-X)!
    #   If torso_up = (0, sin(a), cos(a)) and torso_left = (0, cos(a), -sin(a)):
    #   torso_left x torso_up = (cos^2(a) + sin^2(a), 0, 0) = (+1, 0, 0)!
    #   Flip so torso_fwd = (-1, 0, 0): torso_up = (0, sin(a), cos(a)), torso_left = (0, -cos(a), sin(a))?
    #   No, left shoulder MUST be on TOP (+Y)! So torso_left = (0, +cos(a), -sin(a)) => torso_fwd = (+1, 0, 0) OR
    #   put head toward -Z and feet toward +Z, OR lie on LEFT forearm with chest facing -X!
    #   YES! Lying on LEFT forearm (head toward +Z, feet toward -Z, R shoulder on TOP (+Y), L shoulder on BOTTOM (-Y)):
    #   torso_up = (0, sin(a), cos(a)), torso_left = (0, -cos(a), sin(a)) -> torso_left x torso_up = (-1, 0, 0) = -X (faces camera!!)!
    #   Let's check: R shoulder is at -X_local = (0, +cos(a), -sin(a)) -> TOP!
    #   L shoulder is at +X_local = (0, -cos(a), +sin(a)) -> BOTTOM!
    #   Chest front (+Z_local) = (-1, 0, 0) -> faces Side 0° and 3/4 +24° cameras directly!
    kfs = [
        (0.00, {"slope": 16.5, "hip_y": 0.365, "arm_top_tilt": 0.0}),
        (0.50, {"slope": 19.5, "hip_y": 0.415, "arm_top_tilt": 3.0}),
        (1.00, {"slope": 16.5, "hip_y": 0.365, "arm_top_tilt": 0.0}),
    ]

    def eval_fn(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs, t, ease_cos)
        a = deg(p["slope"])
        ca, sa = math.cos(a), math.sin(a)
        torso_up = (0.0, sa, ca)       # Hips -> Chest -> Head (+Z, +Y)
        torso_left = (0.0, -ca, sa)    # Bottom side (L shoulder/hip)
        torso_fwd = (-1.0, 0.0, 0.0)   # Chest faces -X (toward camera!)
        q_body = gltf_lib.q_from_basis(torso_left, torso_up, torso_fwd)

        # Position hips so bottom ankle (at -0.87 * torso_up + 0.105 * torso_left) rests cleanly at y = 0.06m
        hip_z = 0.08
        hip_y = p["hip_y"]
        s.set_torso(
            hips_pos=(0.0, hip_y, hip_z),
            hips_rot=q_body,
            spine_rot=(0.0, 0.0, 0.0, 1.0),
            chest_rot=(0.0, 0.0, 0.0, 1.0),
        )

        # Stacked straight legs aligned with torso_up, resting outer edge of bottom L foot flush on floor (y >= 0.00)
        foot_z = hip_z - 0.85 * ca
        foot_y_bot = max(0.080, hip_y - 0.85 * sa - 0.05)
        s.solve_leg("L", ( 0.00, foot_y_bot,        foot_z), (-1.0, 0.0, 0.0), (-1.0, 0.0, 0.0), torso_up)
        s.solve_leg("R", (-0.01, foot_y_bot + 0.15, foot_z), (-1.0, 0.0, 0.0), (-1.0, 0.0, 0.0), torso_up)

        # Bottom supporting LEFT arm: upper arm vertical down to elbow at floor (radius ~4.5cm -> center at y=0.055)
        sh_l = s.wp["UpperArm_L"]
        elbow_y = max(0.060, sh_l[1] - LEN_UPPER_ARM)
        hand_l_target = (sh_l[0] - LEN_FOREARM * 0.96, elbow_y, sh_l[2] + 0.02)
        s.solve_arm("L", hand_l_target, (0.35, -0.94, 0.0))

        # Top RIGHT arm: straight vertical lockout skyward (stacked directly over shoulder!)
        sh_r = s.wp["UpperArm_R"]
        hand_r_target = (sh_r[0], sh_r[1] + LEN_UPPER_ARM + LEN_FOREARM - 0.004, sh_r[2] + math.sin(deg(p["arm_top_tilt"])) * 0.05)
        s.solve_arm("R", hand_r_target, (0.2, 0.0, -1.0))

    phases = [
        {"startT": 0.0, "endT": 0.30, "phaseKey": "SET", "inspectT": 0.14, "cueIndex": 0},
        {"startT": 0.30, "endT": 0.72, "phaseKey": "SQUEEZE", "inspectT": 0.50, "cueIndex": 1},
        {"startT": 0.72, "endT": 1.0, "phaseKey": "LOCKOUT", "inspectT": 0.86, "cueIndex": 2},
    ]
    bake_authored_clip(
        "side_plank", "plank_iso", 3.0, 30, eval_fn, [], phases,
        teaching_frame_t=0.50, default_yaw_deg=24.0,
        form_guide="PLANK_ALIGNMENT", motion_path_target="HIP",
    )


def author_bear_crawl() -> None:
    """
    Crisp Athletic Tabletop Bear Crawl:
      Flat horizontal tabletop back (y ~ 0.58), wrists under shoulders,
      knees hovering 4-6 cm above floor (~90° hip & knee flexion) with tucked toes,
      clear alternating contralateral stride (R hand + L foot <-> L hand + R foot).
    """
    # Continuous smooth sinusoidal treadmill crawl cycle (exact 0.00 mm loop closure!)
    def eval_fn(t: float, s: RigPoseSolver) -> None:
        phi = 2.0 * math.pi * t
        s1 = math.sin(phi)
        c1 = math.cos(phi)

        # Subtle tabletop stabilization rhythm (no sagging or big sway; height clears mesh radius cleanly above y=0)
        hip_y = 0.61 + 0.012 * math.cos(2.0 * phi)
        roll_deg = 2.5 * s1
        yaw_deg = 3.5 * s1

        # Torso horizontal facing +Z (+87° pitch forward from vertical)
        s.set_torso(
            hips_pos=(0.0, hip_y, -0.22),
            hips_rot=q_euler_yxz(yaw_deg, 86.0, roll_deg),
            spine_rot=q_euler_yxz(-yaw_deg * 0.4, 2.0, -roll_deg * 0.4),
            chest_rot=q_euler_yxz(-yaw_deg * 0.4, 2.0, -roll_deg * 0.4),
            neck_rot=q_euler_yxz(0.0, -28.0, 0.0),
            head_rot=q_euler_yxz(0.0, -24.0, 0.0),
        )

        # Contralateral stride:
        # Phase A (s1 > 0, peak at t=0.25): R hand & L foot swing forward; L hand & R foot plant & push back
        # Phase B (s1 < 0, peak at t=0.75): L hand & R foot swing forward; R hand & L foot plant & push back
        stride_h = 0.14
        stride_f = 0.13

        # Right hand: forward at t=0.25 (s1=+1), lifts slightly during forward swing (c1 > 0)
        hr_z = 0.32 + stride_h * s1
        hr_y = 0.040 + 0.055 * max(0.0, c1)
        # Left hand: opposite phase (-s1, -c1)
        hl_z = 0.32 - stride_h * s1
        hl_y = 0.040 + 0.055 * max(0.0, -c1)

        # Left foot pairs with Right hand (+s1 forward, lifts when c1 > 0); tucked toes flush on floor (y >= 0.00)
        # Knee sits around z = -0.22 +- 0.08, y ~ 0.13 (hovering cleanly above floor!)
        fl_z = -0.50 + stride_f * s1
        fl_y = 0.225 + 0.045 * max(0.0, c1)
        fr_z = -0.50 - stride_f * s1
        fr_y = 0.225 + 0.045 * max(0.0, -c1)

        # Right hand / left hand wrists stay cleanly above floor (palm thickness ~3.5cm)
        hr_y = 0.105 + 0.055 * max(0.0, c1)
        hl_y = 0.105 + 0.055 * max(0.0, -c1)
        s.solve_arm("R", (-0.19, hr_y, hr_z), (-0.25, 0.20, -1.0))
        s.solve_arm("L", ( 0.19, hl_y, hl_z), ( 0.25, 0.20, -1.0))

        # Knee pole pointing forward-down (+Z, -Y) keeps knees hovering cleanly ~6 cm above floor!
        s.solve_leg("L", ( 0.13, fl_y, fl_z), ( 0.05, -0.55, 0.85), (0.0, -0.78, 0.62), (0.0, 0.62, 0.78))
        s.solve_leg("R", (-0.13, fr_y, fr_z), (-0.05, -0.55, 0.85), (0.0, -0.78, 0.62), (0.0, 0.62, 0.78))

    phases = [
        {"startT": 0.0, "endT": 0.20, "phaseKey": "SET", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.20, "endT": 0.56, "phaseKey": "DRIVE_UP", "inspectT": 0.25, "cueIndex": 1},
        {"startT": 0.56, "endT": 1.0, "phaseKey": "REACH", "inspectT": 0.75, "cueIndex": 2},
    ]
    bake_authored_clip(
        "bear_crawl", "locomotion", 1.8, 30, eval_fn, [], phases,
        teaching_frame_t=0.25, default_yaw_deg=30.0,
        form_guide="NONE", motion_path_target="HAND",
    )


def _rot_y(pt: Tuple[float, float, float], yaw_deg: float, pivot_z: float = 0.0) -> Tuple[float, float, float]:
    """Rotates point `pt` around vertical Y axis passing through `(0, 0, pivot_z)`."""
    r = deg(yaw_deg)
    c, s = math.cos(r), math.sin(r)
    x = pt[0]
    z = pt[2] - pivot_z
    return (x * c + z * s, pt[1], -x * s + z * c + pivot_z)


def _rot_vec_y(v: Tuple[float, float, float], yaw_deg: float) -> Tuple[float, float, float]:
    r = deg(yaw_deg)
    c, s = math.cos(r), math.sin(r)
    return (v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c)


def author_box_overs() -> None:
    """
    Authors true 2-way 180°-turnaround `box_step_over` (box top y=0.44m) and `box_jump_over`
    (box top y=0.50m) so the athlete ALWAYS faces the plyo box when crossing, pivots 180°
    athletically on the far side, crosses back facing the box, and pivots back for a seamless
    0.00mm loop.
    """

    # ---- 1. Box Step-Over (box top y=0.44, z in [-0.21, +0.21]) ----
    # One forward crossing in facing frame (+Z toward box, start z=-0.52, end z=+0.52)
    step_pass_kfs = [
        # Start standing facing box at z=-0.52
        (0.00, {"hy": 0.94, "hz": -0.52, "pitch":  4.0, "fl": ( 0.13, 0.08, -0.52), "fr": (-0.13, 0.08, -0.52), "hl": ( 0.23, 0.96, -0.44), "hr": (-0.23, 0.96, -0.44)}),
        # Lift & plant L foot cleanly on top of box (y=0.44 -> ankle y=0.52, z=-0.02)
        (0.22, {"hy": 0.90, "hz": -0.34, "pitch": 18.0, "fl": ( 0.13, 0.52, -0.02), "fr": (-0.13, 0.08, -0.52), "hl": ( 0.22, 1.05, -0.14), "hr": (-0.23, 0.88, -0.40)}),
        # Drive up standing atop box; R foot sweeps up to tap/cross cleanly over box
        (0.48, {"hy": 1.34, "hz":  0.00, "pitch":  8.0, "fl": ( 0.13, 0.52, -0.02), "fr": (-0.13, 0.58,  0.06), "hl": ( 0.24, 1.36, -0.06), "hr": (-0.24, 1.44,  0.14)}),
        # Step R foot down onto far floor (z=+0.52) while L foot stays anchored on box
        (0.74, {"hy": 0.94, "hz":  0.32, "pitch": 14.0, "fl": ( 0.13, 0.52,  0.02), "fr": (-0.13, 0.08,  0.52), "hl": ( 0.23, 1.02,  0.42), "hr": (-0.23, 0.96,  0.22)}),
        # Bring L foot down beside R on far side (z=+0.52), standing upright ready to pivot 180°
        (1.00, {"hy": 0.94, "hz":  0.52, "pitch":  4.0, "fl": ( 0.13, 0.08,  0.52), "fr": (-0.13, 0.08,  0.52), "hl": ( 0.23, 0.96,  0.60), "hr": (-0.23, 0.96,  0.60)}),
    ]

    def eval_step_over(t: float, s: RigPoseSolver) -> None:
        if t < 0.38:
            # Forward pass 1 (+Z, yaw=0°)
            u = t / 0.38
            p = eval_keyframes(step_pass_kfs, u, ease_cos)
            yaw, piv = 0.0, 0.0
            hp = (0.0, p["hy"], p["hz"])
            fl, fr, hl, hr = p["fl"], p["fr"], p["hl"], p["hr"]
            pitch = p["pitch"]
        elif t < 0.50:
            # Athletic 180° turnaround pivot on far side (z=+0.52) with alternating foot lift
            u = (t - 0.38) / 0.12
            yaw = 180.0 * ease_cos(u)
            piv = 0.52
            l_lift = 0.055 * math.sin(math.pi * min(1.0, u * 2.0)) if u < 0.5 else 0.0
            r_lift = 0.055 * math.sin(math.pi * max(0.0, (u - 0.5) * 2.0)) if u >= 0.5 else 0.0
            hp = (0.0, 0.94 - 0.02 * math.sin(math.pi * u), 0.52)
            fl = ( 0.13, 0.08 + l_lift, 0.52)
            fr = (-0.13, 0.08 + r_lift, 0.52)
            hl = ( 0.23, 0.96, 0.58)
            hr = (-0.23, 0.96, 0.58)
            pitch = 4.0
        elif t < 0.88:
            # Return pass 2 (-Z, yaw=180° — facing box again!)
            u = (t - 0.50) / 0.38
            p = eval_keyframes(step_pass_kfs, u, ease_cos)
            yaw, piv = 180.0, 0.0
            hp = (0.0, p["hy"], p["hz"])
            fl, fr, hl, hr = p["fl"], p["fr"], p["hl"], p["hr"]
            pitch = p["pitch"]
        else:
            # Athletic 180° return pivot on near side (z=-0.52) back to yaw=360° (=0°)
            u = (t - 0.88) / 0.12
            yaw = 180.0 + 180.0 * ease_cos(u)
            piv = -0.52
            l_lift = 0.055 * math.sin(math.pi * min(1.0, u * 2.0)) if u < 0.5 else 0.0
            r_lift = 0.055 * math.sin(math.pi * max(0.0, (u - 0.5) * 2.0)) if u >= 0.5 else 0.0
            hp = (0.0, 0.94 - 0.02 * math.sin(math.pi * u), -0.52)
            fl = ( 0.13, 0.08 + l_lift, -0.52)
            fr = (-0.13, 0.08 + r_lift, -0.52)
            hl = ( 0.23, 0.96, -0.46)
            hr = (-0.23, 0.96, -0.46)
            pitch = 4.0

        # Transform local facing pose into world space by yaw around pivot_z
        if piv == 0.0:
            w_hp = _rot_y(hp, yaw, 0.0)
            w_fl = _rot_y(fl, yaw, 0.0)
            w_fr = _rot_y(fr, yaw, 0.0)
            w_hl = _rot_y(hl, yaw, 0.0)
            w_hr = _rot_y(hr, yaw, 0.0)
        else:
            # During pivot at z=piv: rotate local offsets around (0, 0, piv)
            local_yaw = yaw if piv > 0 else (yaw - 180.0)
            base_yaw = 0.0 if piv > 0 else 180.0
            # Foot/hand positions relative to pivot in local facing frame
            def piv_xform(pt):
                rel = (pt[0], pt[1], pt[2] - piv)
                r1 = _rot_vec_y(rel, base_yaw + local_yaw)
                return (r1[0], pt[1], r1[2] + piv)
            w_hp = (0.0, hp[1], piv)
            w_fl = piv_xform(fl)
            w_fr = piv_xform(fr)
            w_hl = piv_xform(hl)
            w_hr = piv_xform(hr)

        fwd_w = _rot_vec_y((0.0, 0.0, 1.0), yaw)
        s.set_torso(
            hips_pos=w_hp,
            hips_rot=q_euler_yxz(yaw, pitch * 0.45, 0.0),
            spine_rot=q_euler_yxz(0.0, pitch * 0.30, 0.0),
            chest_rot=q_euler_yxz(0.0, pitch * 0.25, 0.0),
            head_rot=q_euler_yxz(0.0, -pitch * 0.55, 0.0),
        )
        s.solve_leg("L", w_fl, _rot_vec_y(( 0.08, 0.0, 1.0), yaw), fwd_w, (0.0, 1.0, 0.0))
        s.solve_leg("R", w_fr, _rot_vec_y((-0.08, 0.0, 1.0), yaw), fwd_w, (0.0, 1.0, 0.0))
        s.solve_arm("L", w_hl, _rot_vec_y(( 0.30, -0.35, -0.85), yaw))
        s.solve_arm("R", w_hr, _rot_vec_y((-0.30, -0.35, -0.85), yaw))

    phases_bso = [
        {"startT": 0.00, "endT": 0.08, "phaseKey": "SET", "inspectT": 0.04, "cueIndex": 0},
        {"startT": 0.08, "endT": 0.26, "phaseKey": "DRIVE_UP", "inspectT": 0.18, "cueIndex": 1},
        {"startT": 0.26, "endT": 0.50, "phaseKey": "STEP_DOWN", "inspectT": 0.34, "cueIndex": 2},
        {"startT": 0.50, "endT": 0.74, "phaseKey": "DRIVE_UP", "inspectT": 0.68, "cueIndex": 1},
        {"startT": 0.74, "endT": 1.00, "phaseKey": "STEP_DOWN", "inspectT": 0.84, "cueIndex": 2},
    ]
    bake_authored_clip(
        "box_step_over", "lunge_box", 4.4, 30, eval_step_over, [], phases_bso,
        teaching_frame_t=0.18, default_yaw_deg=26.0,
        form_guide="NONE", motion_path_target="HIP",
    )

    # ---- 2. Box Jump-Over (box top y=0.50, z in [-0.26, +0.26]) ----
    jump_pass_kfs = [
        # Start standing at z=-0.60 facing box
        (0.00, {"hy": 0.94, "hz": -0.60, "pitch":  4.0, "fl": ( 0.14, 0.08, -0.60), "fr": (-0.14, 0.08, -0.60), "hl": ( 0.23, 0.94, -0.56), "hr": (-0.23, 0.94, -0.56)}),
        # Explosive countermovement load (arms swing back, hips drop)
        (0.18, {"hy": 0.68, "hz": -0.64, "pitch": 30.0, "fl": ( 0.15, 0.08, -0.60), "fr": (-0.15, 0.08, -0.60), "hl": ( 0.25, 0.82, -0.94), "hr": (-0.25, 0.82, -0.94)}),
        # Airborne flight peak clearing front edge of 0.50m box (knees tucked!)
        (0.36, {"hy": 1.38, "hz": -0.26, "pitch": 12.0, "fl": ( 0.15, 0.72, -0.20), "fr": (-0.15, 0.72, -0.20), "hl": ( 0.24, 1.72, -0.02), "hr": (-0.24, 1.72, -0.02)}),
        # Soft athletic quarter-squat landing cleanly on top of 0.50m box (ankle y=0.58)
        (0.54, {"hy": 1.24, "hz": -0.02, "pitch": 20.0, "fl": ( 0.15, 0.58,  0.00), "fr": (-0.15, 0.58,  0.00), "hl": ( 0.24, 1.36,  0.24), "hr": (-0.24, 1.36,  0.24)}),
        # Hop / step down off far side of box
        (0.76, {"hy": 1.06, "hz":  0.34, "pitch": 14.0, "fl": ( 0.15, 0.36,  0.36), "fr": (-0.15, 0.36,  0.36), "hl": ( 0.25, 1.18,  0.46), "hr": (-0.25, 1.18,  0.46)}),
        # Absorb landing on far side (z=+0.60)
        (0.90, {"hy": 0.76, "hz":  0.58, "pitch": 22.0, "fl": ( 0.15, 0.08,  0.60), "fr": (-0.15, 0.08,  0.60), "hl": ( 0.24, 0.96,  0.76), "hr": (-0.24, 0.96,  0.76)}),
        # Stand tall ready for 180° turnaround pivot
        (1.00, {"hy": 0.94, "hz":  0.60, "pitch":  4.0, "fl": ( 0.14, 0.08,  0.60), "fr": (-0.14, 0.08,  0.60), "hl": ( 0.23, 0.94,  0.64), "hr": (-0.23, 0.94,  0.64)}),
    ]

    def eval_jump_over(t: float, s: RigPoseSolver) -> None:
        if t < 0.38:
            u = t / 0.38
            p = eval_keyframes(jump_pass_kfs, u, ease_cos)
            yaw, piv = 0.0, 0.0
            hp = (0.0, p["hy"], p["hz"])
            fl, fr, hl, hr = p["fl"], p["fr"], p["hl"], p["hr"]
            pitch = p["pitch"]
        elif t < 0.50:
            u = (t - 0.38) / 0.12
            yaw = 180.0 * ease_cos(u)
            piv = 0.60
            l_lift = 0.055 * math.sin(math.pi * min(1.0, u * 2.0)) if u < 0.5 else 0.0
            r_lift = 0.055 * math.sin(math.pi * max(0.0, (u - 0.5) * 2.0)) if u >= 0.5 else 0.0
            hp = (0.0, 0.94 - 0.02 * math.sin(math.pi * u), 0.60)
            fl = ( 0.14, 0.08 + l_lift, 0.60)
            fr = (-0.14, 0.08 + r_lift, 0.60)
            hl = ( 0.23, 0.94, 0.64)
            hr = (-0.23, 0.94, 0.64)
            pitch = 4.0
        elif t < 0.88:
            u = (t - 0.50) / 0.38
            p = eval_keyframes(jump_pass_kfs, u, ease_cos)
            yaw, piv = 180.0, 0.0
            hp = (0.0, p["hy"], p["hz"])
            fl, fr, hl, hr = p["fl"], p["fr"], p["hl"], p["hr"]
            pitch = p["pitch"]
        else:
            u = (t - 0.88) / 0.12
            yaw = 180.0 + 180.0 * ease_cos(u)
            piv = -0.60
            l_lift = 0.055 * math.sin(math.pi * min(1.0, u * 2.0)) if u < 0.5 else 0.0
            r_lift = 0.055 * math.sin(math.pi * max(0.0, (u - 0.5) * 2.0)) if u >= 0.5 else 0.0
            hp = (0.0, 0.94 - 0.02 * math.sin(math.pi * u), -0.60)
            fl = ( 0.14, 0.08 + l_lift, -0.60)
            fr = (-0.14, 0.08 + r_lift, -0.60)
            hl = ( 0.23, 0.94, -0.56)
            hr = (-0.23, 0.94, -0.56)
            pitch = 4.0

        if piv == 0.0:
            w_hp = _rot_y(hp, yaw, 0.0)
            w_fl = _rot_y(fl, yaw, 0.0)
            w_fr = _rot_y(fr, yaw, 0.0)
            w_hl = _rot_y(hl, yaw, 0.0)
            w_hr = _rot_y(hr, yaw, 0.0)
        else:
            local_yaw = yaw if piv > 0 else (yaw - 180.0)
            base_yaw = 0.0 if piv > 0 else 180.0
            def piv_xform(pt):
                rel = (pt[0], pt[1], pt[2] - piv)
                r1 = _rot_vec_y(rel, base_yaw + local_yaw)
                return (r1[0], pt[1], r1[2] + piv)
            w_hp = (0.0, hp[1], piv)
            w_fl = piv_xform(fl)
            w_fr = piv_xform(fr)
            w_hl = piv_xform(hl)
            w_hr = piv_xform(hr)

        fwd_w = _rot_vec_y((0.0, 0.0, 1.0), yaw)
        s.set_torso(
            hips_pos=w_hp,
            hips_rot=q_euler_yxz(yaw, pitch * 0.45, 0.0),
            spine_rot=q_euler_yxz(0.0, pitch * 0.30, 0.0),
            chest_rot=q_euler_yxz(0.0, pitch * 0.25, 0.0),
            head_rot=q_euler_yxz(0.0, -pitch * 0.55, 0.0),
        )
        s.solve_leg("L", w_fl, _rot_vec_y(( 0.08, 0.0, 1.0), yaw), fwd_w, (0.0, 1.0, 0.0))
        s.solve_leg("R", w_fr, _rot_vec_y((-0.08, 0.0, 1.0), yaw), fwd_w, (0.0, 1.0, 0.0))
        s.solve_arm("L", w_hl, _rot_vec_y(( 0.35, -0.35, -0.85), yaw))
        s.solve_arm("R", w_hr, _rot_vec_y((-0.35, -0.35, -0.85), yaw))

    phases_bjo = [
        {"startT": 0.00, "endT": 0.08, "phaseKey": "LOAD", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.08, "endT": 0.24, "phaseKey": "JUMP", "inspectT": 0.14, "cueIndex": 1},
        {"startT": 0.24, "endT": 0.50, "phaseKey": "LAND", "inspectT": 0.34, "cueIndex": 2},
        {"startT": 0.50, "endT": 0.74, "phaseKey": "JUMP", "inspectT": 0.64, "cueIndex": 1},
        {"startT": 0.74, "endT": 1.00, "phaseKey": "LAND", "inspectT": 0.84, "cueIndex": 2},
    ]
    bake_authored_clip(
        "box_jump_over", "cardio_plyo", 4.2, 30, eval_jump_over, [], phases_bjo,
        teaching_frame_t=0.20, default_yaw_deg=26.0,
        form_guide="NONE", motion_path_target="HIP",
    )


# ==============================================================================
# PHASE 4: 9 BARBELL OLYMPIC LIFTS
# ==============================================================================

def _eval_barbell_lift_frame(
    p: Dict[str, Any],
    s: RigPoseSolver,
    grip_half: float,
) -> None:
    """
    Hardened Olympic barbell lift frame solver:
      - Plantarflexed triple extension (`heel_lift`) + natural scapulo-humeral elevation (`shrug`)
      - Chin/head retraction (`head_tilt`) during face clearance before pushing head through window
      - Asymmetric split stance support (`fl_z`, `fr_z`, `back_heel_lift`)
      - Singularity-free elbow turnover arc (stays lateral so LowerArm never snaps 180°)
      - Exact `< 1 cm` Prop_Barbell lock to palm midpoint inside gripped hands
    """
    shrug_deg = p.get("shrug", 0.0)
    shrug_q_l = q_euler_yxz(0.0, 0.0, shrug_deg)
    shrug_q_r = q_euler_yxz(0.0, 0.0, -shrug_deg)
    pitch = p["pitch"]
    head_tilt = p.get("head_tilt", 0.0)
    s.set_torso(
        hips_pos=(0.0, p["hy"], p["hz"]),
        hips_rot=q_euler_yxz(0.0, pitch * 0.52, 0.0),
        spine_rot=q_euler_yxz(0.0, pitch * 0.26, 0.0),
        chest_rot=q_euler_yxz(0.0, pitch * 0.22, 0.0),
        neck_rot=q_euler_yxz(0.0, -pitch * 0.42 + head_tilt * 0.45, 0.0),
        head_rot=q_euler_yxz(0.0, -pitch * 0.42 + head_tilt * 0.55, 0.0),
        sh_l_rot=shrug_q_l,
        sh_r_rot=shrug_q_r,
    )

    sw = p.get("sw", 0.16)
    hl = p.get("heel_lift", 0.0)
    fl_z = p.get("fl_z", 0.0)
    fr_z = p.get("fr_z", 0.0)
    bhl = p.get("back_heel_lift", 0.0)

    hl_l = hl
    ff_l = gltf_lib.v_norm((0.0, -hl_l * 3.5, 1.0))
    fu_l = gltf_lib.v_norm((0.0, 1.0, hl_l * 3.5))
    s.solve_leg("L", ( sw, 0.080 + hl_l, fl_z), ( sw * 0.65, 0.08, 1.0), ff_l, fu_l)

    hl_r = max(hl, bhl)
    ff_r = gltf_lib.v_norm((0.0, -hl_r * 3.8, 1.0))
    fu_r = gltf_lib.v_norm((0.0, 1.0, hl_r * 3.8))
    s.solve_leg("R", (-sw, 0.080 + hl_r, fr_z), (-sw * 0.65, 0.08, 1.0), ff_r, fu_r)

    by = p["by"]
    bz = p["bz"]
    epx = p.get("epx", 0.55)
    epy = p.get("epy", -0.25)
    epz = p.get("epz", -0.55)
    pron = p.get("pron", 0.0)

    s.solve_arm("L", ( grip_half, by, bz), ( epx, epy, epz), pronation_deg=pron)
    s.solve_arm("R", (-grip_half, by, bz), (-epx, epy, epz), pronation_deg=pron)

    # Seat Prop_Barbell cleanly at actual evaluated palm midpoint so bar NEVER detaches from hands!
    h_l = s.wp["Hand_L"]
    h_r = s.wp["Hand_R"]
    f_l = gltf_lib.v_norm(gltf_lib.v_sub(h_l, s.wp["LowerArm_L"]), (0.0, 1.0, 0.0))
    f_r = gltf_lib.v_norm(gltf_lib.v_sub(h_r, s.wp["LowerArm_R"]), (0.0, 1.0, 0.0))
    palm_l = gltf_lib.v_add(h_l, gltf_lib.v_scale(f_l, 0.022))
    palm_r = gltf_lib.v_add(h_r, gltf_lib.v_scale(f_r, 0.022))
    bar_pos = (0.0, 0.5 * (palm_l[1] + palm_r[1]), 0.5 * (palm_l[2] + palm_r[2]))
    s.set_prop("Prop_Barbell", bar_pos, (0.0, 0.0, 0.0, 1.0))


def author_snatch_family() -> None:
    """
    Authors snatch_bb, pwr_snatch, and hang_pwr_snatch with:
      - Clean shin/knee clearance (>=10.5 cm from leg bone centerlines) via vertical shins & knee sweep-back
      - Clean face/head clearance (>=13.0 cm from head center) on both ascent and descent
      - Continuous lateral elbow pole arc (zero joint snaps) + scapular elevation at lockout
    """
    SNATCH_GRIP = 0.45

    # 1. Full Snatch (snatch_bb)
    kfs_snatch = [
        # Floor setup: feet back (z=-0.12), hips back, shins vertical, bar cleanly ahead of knees & shins (>=11 cm!)
        (0.00, {"hy": 0.56, "hz": -0.32, "pitch": 57.0, "sw": 0.16, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        (0.09, {"hy": 0.56, "hz": -0.32, "pitch": 57.0, "sw": 0.16, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        # First pull: knees sweep back cleanly as bar clears knee height
        (0.21, {"hy": 0.78, "hz": -0.24, "pitch": 42.0, "sw": 0.16, "fl_z": -0.07, "fr_z": -0.07, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.60, "bz": 0.22, "epx": 0.80, "epy":  0.10, "epz": -0.42}),
        # Second pull: explosive triple extension + shrug, bar close to upper hip crease
        (0.32, {"hy": 0.98, "hz": -0.04, "pitch": -2.0, "sw": 0.16, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.050,"shrug": 14.0, "head_tilt": -4.0, "by": 1.12, "bz": 0.15, "epx": 0.92, "epy":  0.30, "epz": -0.25}),
        # High pull / turnover waypoint: bar clears face at bz=0.145 while athlete drops under
        (0.40, {"hy": 0.74, "hz": -0.08, "pitch":  8.0, "sw": 0.19, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug": 12.0, "head_tilt": -8.0, "by": 1.56, "bz": 0.14, "epx": 0.82, "epy":  0.02, "epz": -0.40}),
        # Deep OHS catch [TEACHING_FRAME]: bar locked overhead, head cleanly through window
        (0.49, {"hy": 0.49, "hz": -0.07, "pitch": 15.0, "sw": 0.21, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug": 10.0, "head_tilt":  0.0, "by": 1.56, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.57, {"hy": 0.49, "hz": -0.07, "pitch": 15.0, "sw": 0.21, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug": 10.0, "head_tilt":  0.0, "by": 1.56, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        # Stand to full overhead lockout
        (0.69, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.98, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.75, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.98, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        # Controlled lower clearing face smoothly -> hip -> floor
        (0.82, {"hy": 0.93, "hz": -0.05, "pitch":  4.0, "sw": 0.17, "fl_z": -0.02, "fr_z": -0.02, "heel_lift": 0.00, "shrug":  5.0, "head_tilt": -9.0, "by": 1.72, "bz": 0.15, "epx": 0.78, "epy": -0.06, "epz": -0.45}),
        (0.88, {"hy": 0.86, "hz": -0.12, "pitch": 20.0, "sw": 0.16, "fl_z": -0.05, "fr_z": -0.05, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 1.12, "bz": 0.19, "epx": 0.80, "epy":  0.06, "epz": -0.44}),
        (0.94, {"hy": 0.72, "hz": -0.25, "pitch": 44.0, "sw": 0.16, "fl_z": -0.09, "fr_z": -0.09, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.56, "bz": 0.23, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        (1.00, {"hy": 0.56, "hz": -0.32, "pitch": 57.0, "sw": 0.16, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
    ]
    phases_sn = [
        {"startT": 0.0, "endT": 0.12, "phaseKey": "SET", "inspectT": 0.05, "cueIndex": 0},
        {"startT": 0.12, "endT": 0.39, "phaseKey": "PULL", "inspectT": 0.30, "cueIndex": 1},
        {"startT": 0.39, "endT": 0.59, "phaseKey": "BOTTOM", "inspectT": 0.49, "cueIndex": 2},
        {"startT": 0.59, "endT": 0.77, "phaseKey": "LOCKOUT", "inspectT": 0.72, "cueIndex": 2},
        {"startT": 0.77, "endT": 1.0, "phaseKey": "LOWER", "inspectT": 0.89, "cueIndex": 0},
    ]
    bake_authored_clip(
        "snatch_bb", "olympic", 3.6, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_snatch, t, ease_cos), s, SNATCH_GRIP),
        ["Prop_Barbell"], phases_sn, teaching_frame_t=0.49, default_yaw_deg=32.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 2. Power Snatch (pwr_snatch)
    kfs_psn = [
        (0.00, {"hy": 0.56, "hz": -0.32, "pitch": 57.0, "sw": 0.16, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        (0.09, {"hy": 0.56, "hz": -0.32, "pitch": 57.0, "sw": 0.16, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        (0.21, {"hy": 0.78, "hz": -0.24, "pitch": 42.0, "sw": 0.16, "fl_z": -0.07, "fr_z": -0.07, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.60, "bz": 0.22, "epx": 0.80, "epy":  0.10, "epz": -0.42}),
        (0.32, {"hy": 0.98, "hz": -0.04, "pitch": -2.0, "sw": 0.16, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.050,"shrug": 14.0, "head_tilt": -4.0, "by": 1.15, "bz": 0.15, "epx": 0.92, "epy":  0.30, "epz": -0.25}),
        (0.40, {"hy": 0.84, "hz": -0.08, "pitch":  6.0, "sw": 0.19, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug": 12.0, "head_tilt": -8.0, "by": 1.68, "bz": 0.145,"epx": 0.82, "epy":  0.02, "epz": -0.40}),
        (0.49, {"hy": 0.74, "hz": -0.08, "pitch": 12.0, "sw": 0.21, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug": 10.0, "head_tilt":  0.0, "by": 1.80, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.57, {"hy": 0.74, "hz": -0.08, "pitch": 12.0, "sw": 0.21, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug": 10.0, "head_tilt":  0.0, "by": 1.80, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.69, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.98, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.75, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.98, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.82, {"hy": 0.93, "hz": -0.05, "pitch":  4.0, "sw": 0.17, "fl_z": -0.02, "fr_z": -0.02, "heel_lift": 0.00, "shrug":  5.0, "head_tilt": -9.0, "by": 1.72, "bz": 0.15, "epx": 0.78, "epy": -0.06, "epz": -0.45}),
        (0.88, {"hy": 0.86, "hz": -0.12, "pitch": 20.0, "sw": 0.16, "fl_z": -0.05, "fr_z": -0.05, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 1.12, "bz": 0.19, "epx": 0.80, "epy":  0.06, "epz": -0.44}),
        (0.94, {"hy": 0.72, "hz": -0.25, "pitch": 44.0, "sw": 0.16, "fl_z": -0.09, "fr_z": -0.09, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.56, "bz": 0.23, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        (1.00, {"hy": 0.56, "hz": -0.32, "pitch": 57.0, "sw": 0.16, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
    ]
    bake_authored_clip(
        "pwr_snatch", "olympic", 3.3, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_psn, t, ease_cos), s, SNATCH_GRIP),
        ["Prop_Barbell"], phases_sn, teaching_frame_t=0.49, default_yaw_deg=32.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 3. Hang Power Snatch (hang_pwr_snatch)
    kfs_hpsn = [
        (0.00, {"hy": 0.93, "hz": -0.05, "pitch":  8.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.92, "bz": 0.16, "epx": 0.74, "epy":  0.05, "epz": -0.48}),
        (0.20, {"hy": 0.80, "hz": -0.19, "pitch": 40.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.58, "bz": 0.19, "epx": 0.78, "epy":  0.08, "epz": -0.45}),
        (0.34, {"hy": 0.98, "hz": -0.04, "pitch": -2.0, "sw": 0.16, "heel_lift": 0.050,"shrug": 14.0, "head_tilt": -4.0, "by": 1.15, "bz": 0.15, "epx": 0.92, "epy":  0.30, "epz": -0.25}),
        (0.42, {"hy": 0.84, "hz": -0.08, "pitch":  6.0, "sw": 0.19, "heel_lift": 0.00, "shrug": 12.0, "head_tilt": -8.0, "by": 1.68, "bz": 0.145,"epx": 0.82, "epy":  0.02, "epz": -0.40}),
        (0.50, {"hy": 0.74, "hz": -0.08, "pitch": 12.0, "sw": 0.21, "heel_lift": 0.00, "shrug": 10.0, "head_tilt":  0.0, "by": 1.80, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.58, {"hy": 0.74, "hz": -0.08, "pitch": 12.0, "sw": 0.21, "heel_lift": 0.00, "shrug": 10.0, "head_tilt":  0.0, "by": 1.80, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.70, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.98, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        (0.77, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.98, "bz": 0.00, "epx": 0.68, "epy": -0.18, "epz": -0.56}),
        # Explicit forehead-clearing descent waypoint (bz=0.155 at y=1.80, chin retracted)
        (0.84, {"hy": 0.94, "hz": -0.04, "pitch":  0.0, "sw": 0.17, "heel_lift": 0.00, "shrug":  6.0, "head_tilt": -10.0,"by": 1.80, "bz": 0.155,"epx": 0.76, "epy": -0.08, "epz": -0.46}),
        (0.91, {"hy": 0.92, "hz": -0.06, "pitch":  8.0, "sw": 0.17, "heel_lift": 0.00, "shrug":  2.0, "head_tilt": -4.0, "by": 1.40, "bz": 0.17, "epx": 0.78, "epy":  0.04, "epz": -0.46}),
        (1.00, {"hy": 0.93, "hz": -0.05, "pitch":  8.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  0.0, "head_tilt":  0.0, "by": 0.92, "bz": 0.16, "epx": 0.74, "epy":  0.05, "epz": -0.48}),
    ]
    phases_h = [
        {"startT": 0.0, "endT": 0.24, "phaseKey": "SET", "inspectT": 0.18, "cueIndex": 0},
        {"startT": 0.24, "endT": 0.44, "phaseKey": "PULL", "inspectT": 0.34, "cueIndex": 1},
        {"startT": 0.44, "endT": 0.62, "phaseKey": "BOTTOM", "inspectT": 0.50, "cueIndex": 2},
        {"startT": 0.62, "endT": 0.80, "phaseKey": "LOCKOUT", "inspectT": 0.74, "cueIndex": 2},
        {"startT": 0.80, "endT": 1.0, "phaseKey": "LOWER", "inspectT": 0.90, "cueIndex": 0},
    ]
    bake_authored_clip(
        "hang_pwr_snatch", "olympic", 3.0, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_hpsn, t, ease_cos), s, SNATCH_GRIP),
        ["Prop_Barbell"], phases_h, teaching_frame_t=0.50, default_yaw_deg=32.0,
        form_guide="NONE", motion_path_target="NONE",
    )


def author_clean_family() -> None:
    """
    Authors clean_bb, pwr_clean, and hang_pwr_clean with:
      - Zero leg clipping (>=10.5 cm clearance past shins and knees from setup through first pull)
      - Continuous lateral-downward elbow turnover & un-rack arcs (ZERO arm-plane flips!)
      - Anatomically realistic front-rack shelf on anterior deltoids (elbow flex <= 144°, elbows high & parallel)
    """
    CLEAN_GRIP = 0.255

    # 4. Full Clean (clean_bb)
    kfs_cl = [
        # Floor setup: feet back (z=-0.12), vertical shins, bar cleanly ahead of knees & shins (>=11 cm!)
        (0.00, {"hy": 0.58, "hz": -0.32, "pitch": 55.0, "sw": 0.15, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.62, "epy": -0.05, "epz": -0.65}),
        (0.08, {"hy": 0.58, "hz": -0.32, "pitch": 55.0, "sw": 0.15, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.62, "epy": -0.05, "epz": -0.65}),
        # First pull: knees sweep back cleanly past vertical shins
        (0.20, {"hy": 0.78, "hz": -0.24, "pitch": 40.0, "sw": 0.15, "fl_z": -0.07, "fr_z": -0.07, "heel_lift": 0.00, "shrug":  0.0, "by": 0.60, "bz": 0.22, "epx": 0.68, "epy": -0.05, "epz": -0.60}),
        # Triple extension + high pull: elbows stay strongly lateral (+X) so plane never crosses arm axis
        (0.31, {"hy": 0.98, "hz": -0.04, "pitch": -2.0, "sw": 0.15, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.050,"shrug": 14.0, "by": 1.00, "bz": 0.16, "epx": 0.96, "epy":  0.18, "epz": -0.08}),
        # Mid-turnover waypoint: elbows sweep smoothly outside-down-forward
        (0.38, {"hy": 0.78, "hz": -0.07, "pitch":  6.0, "sw": 0.18, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  8.0, "by": 1.20, "bz": 0.16, "epx": 0.92, "epy": -0.28, "epz":  0.42}),
        # Deep front-squat catch [TEACHING_FRAME]: bar seated on anterior delts, high forward elbows
        (0.48, {"hy": 0.49, "hz": -0.09, "pitch": 12.0, "sw": 0.20, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  4.0, "by": 1.06, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.56, {"hy": 0.49, "hz": -0.09, "pitch": 12.0, "sw": 0.20, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  4.0, "by": 1.06, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        # Stand tall in high-elbow front rack
        (0.68, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.17, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  3.0, "by": 1.52, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.74, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.17, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  3.0, "by": 1.52, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        # Controlled un-rack: drop elbows strongly DOWN-OUTWARD before lowering bar so pole never crosses arm ray!
        (0.80, {"hy": 0.93, "hz": -0.03, "pitch":  4.0, "sw": 0.16, "fl_z": -0.01, "fr_z": -0.01, "heel_lift": 0.00, "shrug":  1.0, "by": 1.32, "bz": 0.19, "epx": 0.84, "epy": -0.58, "epz":  0.22}),
        (0.86, {"hy": 0.88, "hz": -0.10, "pitch": 16.0, "sw": 0.15, "fl_z": -0.04, "fr_z": -0.04, "heel_lift": 0.00, "shrug":  0.0, "by": 0.96, "bz": 0.20, "epx": 0.80, "epy": -0.30, "epz": -0.42}),
        (0.93, {"hy": 0.74, "hz": -0.25, "pitch": 42.0, "sw": 0.15, "fl_z": -0.09, "fr_z": -0.09, "heel_lift": 0.00, "shrug":  0.0, "by": 0.56, "bz": 0.23, "epx": 0.66, "epy": -0.08, "epz": -0.60}),
        (1.00, {"hy": 0.58, "hz": -0.32, "pitch": 55.0, "sw": 0.15, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.62, "epy": -0.05, "epz": -0.65}),
    ]
    phases_cl = [
        {"startT": 0.0, "endT": 0.11, "phaseKey": "SET", "inspectT": 0.05, "cueIndex": 0},
        {"startT": 0.11, "endT": 0.39, "phaseKey": "PULL", "inspectT": 0.31, "cueIndex": 1},
        {"startT": 0.39, "endT": 0.58, "phaseKey": "BOTTOM", "inspectT": 0.48, "cueIndex": 2},
        {"startT": 0.58, "endT": 0.76, "phaseKey": "LOCKOUT", "inspectT": 0.71, "cueIndex": 2},
        {"startT": 0.76, "endT": 1.0, "phaseKey": "LOWER", "inspectT": 0.88, "cueIndex": 0},
    ]
    bake_authored_clip(
        "clean_bb", "olympic", 3.6, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_cl, t, ease_cos), s, CLEAN_GRIP),
        ["Prop_Barbell"], phases_cl, teaching_frame_t=0.48, default_yaw_deg=30.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 5. Power Clean (pwr_clean)
    kfs_pcl = [
        (0.00, {"hy": 0.58, "hz": -0.32, "pitch": 55.0, "sw": 0.15, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.62, "epy": -0.05, "epz": -0.65}),
        (0.08, {"hy": 0.58, "hz": -0.32, "pitch": 55.0, "sw": 0.15, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.62, "epy": -0.05, "epz": -0.65}),
        (0.20, {"hy": 0.78, "hz": -0.24, "pitch": 40.0, "sw": 0.15, "fl_z": -0.07, "fr_z": -0.07, "heel_lift": 0.00, "shrug":  0.0, "by": 0.60, "bz": 0.22, "epx": 0.68, "epy": -0.05, "epz": -0.60}),
        (0.31, {"hy": 0.98, "hz": -0.04, "pitch": -2.0, "sw": 0.15, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.050,"shrug": 14.0, "by": 1.02, "bz": 0.16, "epx": 0.96, "epy":  0.18, "epz": -0.08}),
        (0.39, {"hy": 0.84, "hz": -0.07, "pitch":  6.0, "sw": 0.18, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  8.0, "by": 1.28, "bz": 0.16, "epx": 0.92, "epy": -0.28, "epz":  0.42}),
        (0.48, {"hy": 0.74, "hz": -0.09, "pitch": 10.0, "sw": 0.20, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  4.0, "by": 1.31, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.56, {"hy": 0.74, "hz": -0.09, "pitch": 10.0, "sw": 0.20, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  4.0, "by": 1.31, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.68, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.17, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  3.0, "by": 1.52, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.74, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.17, "fl_z":  0.00, "fr_z":  0.00, "heel_lift": 0.00, "shrug":  3.0, "by": 1.52, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.80, {"hy": 0.93, "hz": -0.03, "pitch":  4.0, "sw": 0.16, "fl_z": -0.01, "fr_z": -0.01, "heel_lift": 0.00, "shrug":  1.0, "by": 1.32, "bz": 0.19, "epx": 0.84, "epy": -0.58, "epz":  0.22}),
        (0.86, {"hy": 0.88, "hz": -0.10, "pitch": 16.0, "sw": 0.15, "fl_z": -0.04, "fr_z": -0.04, "heel_lift": 0.00, "shrug":  0.0, "by": 0.96, "bz": 0.20, "epx": 0.80, "epy": -0.30, "epz": -0.42}),
        (0.93, {"hy": 0.74, "hz": -0.25, "pitch": 42.0, "sw": 0.15, "fl_z": -0.09, "fr_z": -0.09, "heel_lift": 0.00, "shrug":  0.0, "by": 0.56, "bz": 0.23, "epx": 0.66, "epy": -0.08, "epz": -0.60}),
        (1.00, {"hy": 0.58, "hz": -0.32, "pitch": 55.0, "sw": 0.15, "fl_z": -0.12, "fr_z": -0.12, "heel_lift": 0.00, "shrug":  0.0, "by": 0.28, "bz": 0.25, "epx": 0.62, "epy": -0.05, "epz": -0.65}),
    ]
    bake_authored_clip(
        "pwr_clean", "olympic", 3.3, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_pcl, t, ease_cos), s, CLEAN_GRIP),
        ["Prop_Barbell"], phases_cl, teaching_frame_t=0.48, default_yaw_deg=30.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 6. Hang Power Clean (hang_pwr_clean)
    kfs_hpcl = [
        (0.00, {"hy": 0.93, "hz": -0.04, "pitch":  6.0, "sw": 0.15, "heel_lift": 0.00, "shrug":  0.0, "by": 0.82, "bz": 0.16, "epx": 0.62, "epy": -0.10, "epz": -0.62}),
        (0.18, {"hy": 0.82, "hz": -0.19, "pitch": 36.0, "sw": 0.15, "heel_lift": 0.00, "shrug":  0.0, "by": 0.58, "bz": 0.19, "epx": 0.68, "epy": -0.05, "epz": -0.60}),
        (0.32, {"hy": 0.98, "hz": -0.04, "pitch": -2.0, "sw": 0.15, "heel_lift": 0.050,"shrug": 14.0, "by": 1.02, "bz": 0.16, "epx": 0.96, "epy":  0.18, "epz": -0.08}),
        (0.41, {"hy": 0.84, "hz": -0.07, "pitch":  6.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  8.0, "by": 1.28, "bz": 0.16, "epx": 0.92, "epy": -0.28, "epz":  0.42}),
        (0.50, {"hy": 0.74, "hz": -0.09, "pitch": 10.0, "sw": 0.20, "heel_lift": 0.00, "shrug":  4.0, "by": 1.31, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.58, {"hy": 0.74, "hz": -0.09, "pitch": 10.0, "sw": 0.20, "heel_lift": 0.00, "shrug":  4.0, "by": 1.31, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.70, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.17, "heel_lift": 0.00, "shrug":  3.0, "by": 1.52, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.76, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.17, "heel_lift": 0.00, "shrug":  3.0, "by": 1.52, "bz": 0.145,"epx": 0.36, "epy": -0.30, "epz":  0.90}),
        (0.83, {"hy": 0.93, "hz": -0.03, "pitch":  4.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  1.0, "by": 1.32, "bz": 0.19, "epx": 0.84, "epy": -0.58, "epz":  0.22}),
        (0.91, {"hy": 0.91, "hz": -0.05, "pitch":  8.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  0.0, "by": 1.00, "bz": 0.18, "epx": 0.78, "epy": -0.28, "epz": -0.44}),
        (1.00, {"hy": 0.93, "hz": -0.04, "pitch":  6.0, "sw": 0.15, "heel_lift": 0.00, "shrug":  0.0, "by": 0.82, "bz": 0.16, "epx": 0.62, "epy": -0.10, "epz": -0.62}),
    ]
    phases_hc = [
        {"startT": 0.0, "endT": 0.22, "phaseKey": "SET", "inspectT": 0.18, "cueIndex": 0},
        {"startT": 0.22, "endT": 0.43, "phaseKey": "PULL", "inspectT": 0.32, "cueIndex": 1},
        {"startT": 0.43, "endT": 0.60, "phaseKey": "BOTTOM", "inspectT": 0.50, "cueIndex": 2},
        {"startT": 0.60, "endT": 0.78, "phaseKey": "LOCKOUT", "inspectT": 0.72, "cueIndex": 2},
        {"startT": 0.78, "endT": 1.0, "phaseKey": "LOWER", "inspectT": 0.89, "cueIndex": 0},
    ]
    bake_authored_clip(
        "hang_pwr_clean", "olympic", 3.0, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_hpcl, t, ease_cos), s, CLEAN_GRIP),
        ["Prop_Barbell"], phases_hc, teaching_frame_t=0.50, default_yaw_deg=30.0,
        form_guide="NONE", motion_path_target="NONE",
    )


def author_jerk_and_thruster() -> None:
    """
    Authors split_jerk_bb, push_jerk_bb, and thruster_bb with:
      - Anatomical front-rack elbow flexion (<=144°) and smooth lateral-forward elbow pole transitions
      - Explicit chin-retraction face-clearance waypoints (bar clears head by >=13 cm on ascent & descent)
      - Full straight-arm overhead lockout with natural scapular elevation
    """
    GRIP = 0.26

    # 7. Split Jerk (split_jerk_bb)
    kfs_sj = [
        (0.00, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
        (0.10, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
        # Vertical dip
        (0.23, {"hy": 0.79, "hz": -0.02, "pitch":  3.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  2.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.36, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
        # Explosive drive + chin tucked back as bar clears nose/forehead (bz=0.145 vs head z=-0.04)
        (0.34, {"hy": 0.98, "hz": -0.03, "pitch": -3.0, "sw": 0.16, "heel_lift": 0.050,"shrug": 10.0, "head_tilt": -10.0,"fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.72, "bz": 0.145, "epx": 0.72, "epy": -0.22, "epz":  0.55}),
        # Crown-clear waypoint before punching head through
        (0.41, {"hy": 0.86, "hz": -0.03, "pitch": -1.0, "sw": 0.17, "heel_lift": 0.00, "shrug": 10.0, "head_tilt": -6.0, "fl_z": 0.22, "fr_z": -0.24, "back_heel_lift": 0.040,"by": 1.88, "bz": 0.09,  "epx": 0.78, "epy": -0.20, "epz":  0.05}),
        # Split catch [TEACHING_FRAME]
        (0.50, {"hy": 0.75, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "fl_z": 0.40, "fr_z": -0.44, "back_heel_lift": 0.070,"by": 1.86, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.59, {"hy": 0.75, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "fl_z": 0.40, "fr_z": -0.44, "back_heel_lift": 0.070,"by": 1.86, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        # Stand to full overhead lockout
        (0.71, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 2.05, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.78, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 2.05, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        # Lower clearing face smoothly back to front rack
        (0.86, {"hy": 0.94, "hz": -0.03, "pitch": -2.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  6.0, "head_tilt": -10.0,"fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.78, "bz": 0.145, "epx": 0.78, "epy": -0.22, "epz":  0.25}),
        (0.93, {"hy": 0.91, "hz": -0.01, "pitch":  2.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.48, "bz": 0.145, "epx": 0.42, "epy": -0.25, "epz":  0.88}),
        (1.00, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "fl_z": 0.00, "fr_z":  0.00, "back_heel_lift": 0.00, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
    ]
    phases_jk = [
        {"startT": 0.0, "endT": 0.12, "phaseKey": "SET", "inspectT": 0.05, "cueIndex": 0},
        {"startT": 0.12, "endT": 0.36, "phaseKey": "LOAD", "inspectT": 0.23, "cueIndex": 0},
        {"startT": 0.36, "endT": 0.61, "phaseKey": "PUSH", "inspectT": 0.50, "cueIndex": 1},
        {"startT": 0.61, "endT": 0.80, "phaseKey": "LOCKOUT", "inspectT": 0.74, "cueIndex": 2},
        {"startT": 0.80, "endT": 1.0, "phaseKey": "LOWER", "inspectT": 0.92, "cueIndex": 0},
    ]
    bake_authored_clip(
        "split_jerk_bb", "push_inverted", 3.6, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_sj, t, ease_cos), s, GRIP),
        ["Prop_Barbell"], phases_jk, teaching_frame_t=0.50, default_yaw_deg=28.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 8. Push Jerk (push_jerk_bb)
    kfs_pj = [
        (0.00, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
        (0.10, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
        (0.23, {"hy": 0.79, "hz": -0.02, "pitch":  3.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  2.0, "head_tilt":  0.0, "by": 1.36, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
        (0.34, {"hy": 0.98, "hz": -0.03, "pitch": -3.0, "sw": 0.16, "heel_lift": 0.050,"shrug": 10.0, "head_tilt": -10.0,"by": 1.72, "bz": 0.145, "epx": 0.72, "epy": -0.22, "epz":  0.55}),
        (0.41, {"hy": 0.85, "hz": -0.05, "pitch":  3.0, "sw": 0.18, "heel_lift": 0.00, "shrug": 10.0, "head_tilt": -6.0, "by": 1.88, "bz": 0.09,  "epx": 0.78, "epy": -0.20, "epz":  0.05}),
        (0.49, {"hy": 0.74, "hz": -0.06, "pitch":  8.0, "sw": 0.20, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.85, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.57, {"hy": 0.74, "hz": -0.06, "pitch":  8.0, "sw": 0.20, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 1.85, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.70, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 2.05, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.77, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.18, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 2.05, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.86, {"hy": 0.94, "hz": -0.03, "pitch": -2.0, "sw": 0.17, "heel_lift": 0.00, "shrug":  6.0, "head_tilt": -10.0,"by": 1.78, "bz": 0.145, "epx": 0.78, "epy": -0.22, "epz":  0.25}),
        (0.93, {"hy": 0.91, "hz": -0.01, "pitch":  2.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.48, "bz": 0.145, "epx": 0.42, "epy": -0.25, "epz":  0.88}),
        (1.00, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.16, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.25, "epz":  0.90}),
    ]
    bake_authored_clip(
        "push_jerk_bb", "push_inverted", 3.3, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_pj, t, ease_cos), s, GRIP),
        ["Prop_Barbell"], phases_jk, teaching_frame_t=0.49, default_yaw_deg=28.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 9. Barbell Thruster (thruster_bb)
    kfs_th = [
        (0.00, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.26, "epz":  0.90}),
        (0.08, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.26, "epz":  0.90}),
        # Deep below-parallel front squat [TEACHING_FRAME]
        (0.34, {"hy": 0.49, "hz": -0.09, "pitch": 13.0, "sw": 0.20, "heel_lift": 0.00, "shrug":  4.0, "head_tilt":  0.0, "by": 1.06, "bz": 0.14,  "epx": 0.36, "epy": -0.26, "epz":  0.90}),
        (0.41, {"hy": 0.49, "hz": -0.09, "pitch": 13.0, "sw": 0.20, "heel_lift": 0.00, "shrug":  4.0, "head_tilt":  0.0, "by": 1.06, "bz": 0.14,  "epx": 0.36, "epy": -0.26, "epz":  0.90}),
        # Explosive drive out of squat + chin retracted as bar clears face cleanly
        (0.56, {"hy": 0.96, "hz": -0.03, "pitch": -2.0, "sw": 0.19, "heel_lift": 0.02, "shrug":  8.0, "head_tilt": -10.0,"by": 1.72, "bz": 0.145, "epx": 0.72, "epy": -0.22, "epz":  0.55}),
        (0.63, {"hy": 0.95, "hz": -0.02, "pitch": -1.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  9.0, "head_tilt": -5.0, "by": 1.92, "bz": 0.08,  "epx": 0.78, "epy": -0.20, "epz":  0.05}),
        # Overhead lockout (head through window)
        (0.71, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 2.05, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        (0.79, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  9.0, "head_tilt":  0.0, "by": 2.05, "bz": 0.00,  "epx": 0.65, "epy": -0.18, "epz": -0.42}),
        # Lower clearing face back to front rack
        (0.87, {"hy": 0.94, "hz": -0.03, "pitch": -2.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  6.0, "head_tilt": -10.0,"by": 1.78, "bz": 0.145, "epx": 0.78, "epy": -0.22, "epz":  0.25}),
        (0.93, {"hy": 0.92, "hz": -0.01, "pitch":  2.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.49, "bz": 0.145, "epx": 0.42, "epy": -0.26, "epz":  0.88}),
        (1.00, {"hy": 0.95, "hz":  0.00, "pitch":  0.0, "sw": 0.19, "heel_lift": 0.00, "shrug":  3.0, "head_tilt":  0.0, "by": 1.52, "bz": 0.145, "epx": 0.36, "epy": -0.26, "epz":  0.90}),
    ]
    phases_th = [
        {"startT": 0.0, "endT": 0.09, "phaseKey": "SET", "inspectT": 0.04, "cueIndex": 0},
        {"startT": 0.09, "endT": 0.32, "phaseKey": "DESCEND", "inspectT": 0.22, "cueIndex": 0},
        {"startT": 0.32, "endT": 0.44, "phaseKey": "BOTTOM", "inspectT": 0.36, "cueIndex": 0},
        {"startT": 0.44, "endT": 0.68, "phaseKey": "DRIVE_UP", "inspectT": 0.56, "cueIndex": 1},
        {"startT": 0.68, "endT": 0.82, "phaseKey": "LOCKOUT", "inspectT": 0.74, "cueIndex": 2},
        {"startT": 0.82, "endT": 1.0, "phaseKey": "LOWER", "inspectT": 0.92, "cueIndex": 0},
    ]
    bake_authored_clip(
        "thruster_bb", "press_push", 3.6, 30,
        lambda t, s: _eval_barbell_lift_frame(eval_keyframes(kfs_th, t, ease_cos), s, GRIP),
        ["Prop_Barbell"], phases_th, teaching_frame_t=0.36, default_yaw_deg=30.0,
        form_guide="NONE", motion_path_target="NONE",
    )


# ==============================================================================
# PHASE 5: HANDSTANDS (`hspu`, `hswalk`) & INCLINE BENCH (`incline_db_press`)
# ==============================================================================

def author_handstands() -> None:
    """
    Authors anatomically clean inverted `hspu` (wall-supported handstand push-up) and
    `hswalk` (freestanding handstand walk) with ZERO 180° spine/chest/neck/clavicle twists.
    `Hips` holds the inverted world orientation while `Spine`, `Chest`, `Neck`, `Head`, and
    `Shoulder_L/R` apply only natural small anatomical angles.
    """
    # 1. Wall-Supported Handstand Push-Up (hspu) — wall face at z = -0.235
    kfs_hspu = [
        # Stacked lockout: hands flat at y=0.04, head at y~0.38, heels resting gently on wall z=-0.20
        (0.00, {"hy": 1.11, "hz": -0.06, "pitch": 176.0, "arch": -3.0, "shrug": 12.0, "hx": 0.27, "hz_hand": 0.04, "fz": -0.19, "fy": 1.96}),
        (0.14, {"hy": 1.11, "hz": -0.06, "pitch": 176.0, "arch": -3.0, "shrug": 12.0, "hx": 0.27, "hz_hand": 0.04, "fz": -0.19, "fy": 1.96}),
        # Controlled tripod descent: elbows bend smoothly forward-outward, crown stays safely above y=0.02
        (0.45, {"hy": 0.87, "hz": -0.08, "pitch": 175.0, "arch": -2.0, "shrug":  4.0, "hx": 0.27, "hz_hand": 0.04, "fz": -0.20, "fy": 1.72}),
        (0.56, {"hy": 0.87, "hz": -0.08, "pitch": 175.0, "arch": -2.0, "shrug":  4.0, "hx": 0.27, "hz_hand": 0.04, "fz": -0.20, "fy": 1.72}),
        # Powerful press back to stacked lockout
        (0.86, {"hy": 1.11, "hz": -0.06, "pitch": 176.0, "arch": -3.0, "shrug": 12.0, "hx": 0.27, "hz_hand": 0.04, "fz": -0.19, "fy": 1.96}),
        (1.00, {"hy": 1.11, "hz": -0.06, "pitch": 176.0, "arch": -3.0, "shrug": 12.0, "hx": 0.27, "hz_hand": 0.04, "fz": -0.19, "fy": 1.96}),
    ]

    def eval_hspu(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs_hspu, t, ease_cos)
        arch = p["arch"]
        shrug = p["shrug"]
        # Hips inverted cleanly via single X-axis pitch (~176°); spine/chest/neck stay near identity (0°..8°)!
        s.set_torso(
            hips_pos=(0.0, p["hy"], p["hz"]),
            hips_rot=q_euler_yxz(0.0, p["pitch"], 0.0),
            spine_rot=q_euler_yxz(0.0, arch * 0.5, 0.0),
            chest_rot=q_euler_yxz(0.0, arch * 0.5, 0.0),
            neck_rot=q_euler_yxz(0.0, -6.0, 0.0),
            head_rot=q_euler_yxz(0.0, -10.0, 0.0),
            sh_l_rot=q_euler_yxz(0.0, 0.0, shrug),
            sh_r_rot=q_euler_yxz(0.0, 0.0, -shrug),
        )
        # Straight stacked legs pointing UP (+Y) toward ceiling, heels lightly contacting wall
        # Note: inverted knee pole points toward -Z (natural front of inverted thigh faces -Z!)
        s.solve_leg("L", ( 0.11, p["fy"], p["fz"]), ( 0.05, 0.0, -1.0), (0.0, 0.72, -0.69), (0.0, 0.69, 0.72))
        s.solve_leg("R", (-0.11, p["fy"], p["fz"]), (-0.05, 0.0, -1.0), (0.0, 0.72, -0.69), (0.0, 0.69, 0.72))
        # Tripod arm press: elbows point outward & slightly toward +Z (wall-facing chest side)
        hx = p["hx"]
        hz_h = p["hz_hand"]
        s.solve_arm("L", ( hx, 0.045, hz_h), ( 0.70, 0.18, 0.68), pronation_deg=0.0)
        s.solve_arm("R", (-hx, 0.045, hz_h), (-0.70, 0.18, 0.68), pronation_deg=0.0)

    phases_hspu = [
        {"startT": 0.0, "endT": 0.14, "phaseKey": "SET", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.14, "endT": 0.44, "phaseKey": "DESCEND", "inspectT": 0.28, "cueIndex": 1},
        {"startT": 0.44, "endT": 0.57, "phaseKey": "BOTTOM", "inspectT": 0.50, "cueIndex": 1},
        {"startT": 0.57, "endT": 0.86, "phaseKey": "PUSH", "inspectT": 0.72, "cueIndex": 2},
        {"startT": 0.86, "endT": 1.0, "phaseKey": "LOCKOUT", "inspectT": 0.93, "cueIndex": 2},
    ]
    bake_authored_clip(
        "hspu", "push_inverted", 3.0, 30, eval_hspu, [], phases_hspu,
        teaching_frame_t=0.50, default_yaw_deg=32.0,
        form_guide="NONE", motion_path_target="NONE",
    )

    # 2. Freestanding Handstand Walk (hswalk) — smooth 2-step athletic balance cycle
    def eval_hswalk(t: float, s: RigPoseSolver) -> None:
        cyc = 2.0 * math.pi * t
        sway_x = 0.048 * math.sin(cyc)
        roll_deg = -4.5 * math.sin(cyc)
        bob_y = 0.014 * abs(math.sin(cyc))
        # Subtle alternating hand lift & stride in Z (in-place treadmill stride)
        l_phase = max(0.0, math.sin(cyc))
        r_phase = max(0.0, -math.sin(cyc))
        hl_y = 0.045 + 0.055 * (l_phase ** 1.4)
        hr_y = 0.045 + 0.055 * (r_phase ** 1.4)
        hl_z = 0.03 + 0.085 * math.cos(cyc)
        hr_z = 0.03 - 0.085 * math.cos(cyc)

        # Gentle athletic scissor counterbalance in legs (natural freestanding handstand look)
        leg_scissor = 0.14 * math.sin(cyc)

        s.set_torso(
            hips_pos=(sway_x, 1.11 + bob_y, 0.03),
            hips_rot=q_euler_yxz(0.0, 176.5, roll_deg),
            spine_rot=q_euler_yxz(0.0, -3.5, -roll_deg * 0.35),
            chest_rot=q_euler_yxz(0.0, -3.5, -roll_deg * 0.35),
            neck_rot=q_euler_yxz(0.0, -8.0, 0.0),
            head_rot=q_euler_yxz(0.0, -14.0, 0.0),
            sh_l_rot=q_euler_yxz(0.0, 0.0, 12.0),
            sh_r_rot=q_euler_yxz(0.0, 0.0, -12.0),
        )
        s.solve_leg("L", (sway_x * 1.15 + 0.11, 1.94, 0.01 + leg_scissor), ( 0.06, 0.0, -1.0), (0.0, 0.72, -0.69), (0.0, 0.69, 0.72))
        s.solve_leg("R", (sway_x * 1.15 - 0.11, 1.94, 0.01 - leg_scissor), (-0.06, 0.0, -1.0), (0.0, 0.72, -0.69), (0.0, 0.69, 0.72))
        s.solve_arm("L", ( 0.23, hl_y, hl_z), ( 0.68, 0.20, 0.68), pronation_deg=0.0)
        s.solve_arm("R", (-0.23, hr_y, hr_z), (-0.68, 0.20, 0.68), pronation_deg=0.0)

    phases_hsw = [
        {"startT": 0.0, "endT": 0.18, "phaseKey": "SET", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.18, "endT": 0.52, "phaseKey": "PUSH", "inspectT": 0.25, "cueIndex": 1},
        {"startT": 0.52, "endT": 1.0, "phaseKey": "LOCKOUT", "inspectT": 0.75, "cueIndex": 2},
    ]
    bake_authored_clip(
        "hswalk", "push_inverted", 2.0, 30, eval_hswalk, [], phases_hsw,
        teaching_frame_t=0.25, default_yaw_deg=32.0,
        form_guide="NONE", motion_path_target="NONE",
    )


def author_incline_db_press() -> None:
    """
    Authors `incline_db_press` seated cleanly on the dedicated 52° `incline_bench.glb`:
      - Pelvis anchored on angled seat cushion, spine/chest/head resting flush on 52° backrest
      - Feet planted flat on the studio floor (`y = 0.000` sole)
      - Scapular-plane 45° dumbbell press arc with locked `< 1 cm` perpendicular palm grips
    """
    kfs_inc = [
        # Top lockout: dumbbells stacked over upper chest/shoulders, slightly converged
        (0.00, {"hx": 0.21, "hy": 1.48, "hz": -0.09, "shrug": 4.0, "epx": 0.58, "epy": -0.68, "epz": 0.42}),
        (0.12, {"hx": 0.21, "hy": 1.48, "hz": -0.09, "shrug": 4.0, "epx": 0.58, "epy": -0.68, "epz": 0.42}),
        # Controlled eccentric to outer upper chest (45° scapular plane)
        (0.45, {"hx": 0.34, "hy": 1.06, "hz":  0.02, "shrug": 0.0, "epx": 0.65, "epy": -0.72, "epz": 0.20}),
        (0.55, {"hx": 0.34, "hy": 1.06, "hz":  0.02, "shrug": 0.0, "epx": 0.65, "epy": -0.72, "epz": 0.20}),
        # Strong press back to upper-chest lockout
        (0.86, {"hx": 0.21, "hy": 1.48, "hz": -0.09, "shrug": 4.0, "epx": 0.58, "epy": -0.68, "epz": 0.42}),
        (1.00, {"hx": 0.21, "hy": 1.48, "hz": -0.09, "shrug": 4.0, "epx": 0.58, "epy": -0.68, "epz": 0.42}),
    ]

    def eval_incline(t: float, s: RigPoseSolver) -> None:
        p = eval_keyframes(kfs_inc, t, ease_cos)
        shrug = p["shrug"]
        # Seated on incline bench: Hips at (0, 0.54, 0.16), reclined -38° (52° above horizontal)
        s.set_torso(
            hips_pos=(0.0, 0.54, 0.16),
            hips_rot=q_euler_yxz(0.0, -38.0, 0.0),
            spine_rot=q_euler_yxz(0.0, 0.0, 0.0),
            chest_rot=q_euler_yxz(0.0, 0.0, 0.0),
            neck_rot=q_euler_yxz(0.0, 8.0, 0.0),
            head_rot=q_euler_yxz(0.0, 10.0, 0.0),
            sh_l_rot=q_euler_yxz(0.0, 0.0, shrug),
            sh_r_rot=q_euler_yxz(0.0, 0.0, -shrug),
        )
        # Feet planted firmly flat on studio floor (ankles at y=0.08 -> soles at y=0.000)
        s.solve_leg("L", ( 0.23, 0.08, 0.62), ( 0.26, 0.55, 0.85), (0.0, 0.0, 1.0), (0.0, 1.0, 0.0))
        s.solve_leg("R", (-0.23, 0.08, 0.62), (-0.26, 0.55, 0.85), (0.0, 0.0, 1.0), (0.0, 1.0, 0.0))

        # Bilateral dumbbell press arms
        hx, hy, hz = p["hx"], p["hy"], p["hz"]
        s.solve_arm("L", ( hx, hy, hz), ( p["epx"], p["epy"], p["epz"]), pronation_deg=60.0)
        s.solve_arm("R", (-hx, hy, hz), (-p["epx"], p["epy"], p["epz"]), pronation_deg=60.0)

        # Lock Prop_Hand_L/R strictly inside sculpted palms (bar shaft horizontal along X, slight ergonomic angle)
        q_db_l = q_euler_yxz(-12.0, 0.0, 0.0)
        q_db_r = q_euler_yxz( 12.0, 0.0, 0.0)
        for side, pnode, qdb in (("L", "Prop_Hand_L", q_db_l), ("R", "Prop_Hand_R", q_db_r)):
            hp = s.wp[f"Hand_{side}"]
            fdir = gltf_lib.v_norm(gltf_lib.v_sub(hp, s.wp[f"LowerArm_{side}"]), (0.0, 1.0, 0.0))
            palm = gltf_lib.v_add(hp, gltf_lib.v_scale(fdir, 0.025))
            s.set_prop(pnode, palm, qdb)

    phases_inc = [
        {"startT": 0.0, "endT": 0.14, "phaseKey": "SET", "inspectT": 0.06, "cueIndex": 0},
        {"startT": 0.14, "endT": 0.42, "phaseKey": "DESCEND", "inspectT": 0.28, "cueIndex": 1},
        {"startT": 0.42, "endT": 0.56, "phaseKey": "BOTTOM", "inspectT": 0.49, "cueIndex": 1},
        {"startT": 0.56, "endT": 0.84, "phaseKey": "PUSH", "inspectT": 0.70, "cueIndex": 2},
        {"startT": 0.84, "endT": 1.0, "phaseKey": "LOCKOUT", "inspectT": 0.92, "cueIndex": 2},
    ]
    bake_authored_clip(
        "incline_db_press", "strength_gym", 3.0, 30, eval_incline, ["Prop_Hand_L", "Prop_Hand_R"], phases_inc,
        teaching_frame_t=0.49, default_yaw_deg=34.0,
        form_guide="NONE", motion_path_target="NONE",
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--group", choices=["core", "olympic", "hardened", "all"], default="core")
    args = parser.parse_args()

    if args.group in ("core", "all"):
        author_arnold_press()
        author_bb_shrug()
        author_russian_twist()
        author_tgu()
        author_side_plank()
        author_bear_crawl()
        author_box_overs()

    if args.group in ("olympic", "all"):
        author_snatch_family()
        author_clean_family()
        author_jerk_and_thruster()

    if args.group in ("hardened", "all"):
        author_handstands()
        author_incline_db_press()


if __name__ == "__main__":
    main()
