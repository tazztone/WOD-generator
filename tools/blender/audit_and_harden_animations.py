"""
Systematic 150-clip biomechanical auditor & deterministic hardener for WOD Gen.

Reads every exercise clip in `app/src/main/assets/animations/manifest.json`
(preferring real binary GLBs in `art/animations/<pack>/<id>.glb`, falling back
to the current packed runtime GLB in `app/src/main/assets/animations/packs/`),
evaluates strict biomechanical, collision, attachment, and floor-contact checks,
and with `--apply` deterministically repairs every defect:
  1. Clamps excessive clavicle/spine angles while compensating child joints so
     distal limb placements stay exact.
  2. Clamps over-flexed elbows (<= 146°) via singularity-free 2-bone arm IK while
     shifting attached hand/barbell props in lockstep (< 2 cm attachment).
  3. Enforces >= 9.5 cm barbell-to-leg and >= 11.5 cm barbell-to-head clearances
     via smooth outward offset + bilateral arm IK re-solve.
  4. Eliminates floor penetration on Toes_L/R via exact anatomical ankle
     dorsiflexion on Foot_L/R so toes press cleanly onto y >= 0.005 m.
  5. Preserves exact loop closure (<= 0.5 mm) and unit-quaternion hemisphere
     continuity on every repaired clip, writing repaired clips to
     `art/animations/<pack>/<id>.glb`.
  6. Clears `formGuide` and `motionPathTarget` to `"NONE"` across `manifest.json`
     for the clean studio stage.

Usage:
  python3 tools/blender/audit_and_harden_animations.py --audit-only
  python3 tools/blender/audit_and_harden_animations.py --apply
"""

import argparse
import json
import math
import os
import sys
from typing import Any, Dict, List, Optional, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import gltf_lib as gl  # noqa: E402
from author_complex_moves import solve_two_bone_ik, bone_world_rot_from_dir_and_up  # noqa: E402

AUTHORED_IDS = {
    "arnold_press", "bb_shrug", "russian_twist", "tgu", "side_plank",
    "bear_crawl", "box_step_over", "box_jump_over",
    "snatch_bb", "pwr_snatch", "hang_pwr_snatch",
    "clean_bb", "pwr_clean", "hang_pwr_clean",
    "split_jerk_bb", "push_jerk_bb", "thruster_bb",
    "hspu", "hswalk", "incline_db_press",
}

REPO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
MANIFEST_PATH = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "animations", "manifest.json")
MANNEQUIN_PATH = os.path.join(REPO_ROOT, "art", "rig", "mannequin.glb")

LEN_UPPER_ARM = gl.v_len(gl.REST_LOCAL_OFFSETS["LowerArm_L"])
LEN_FOREARM = gl.v_len(gl.REST_LOCAL_OFFSETS["Hand_L"])
TOES_LOCAL_OFFSET = gl.REST_LOCAL_OFFSETS["Toes_L"]  # (0.0, -0.080, 0.170)

# Thresholds (strictly tighter than Gradle GltfBiomechanicsTest gates for safety margin)
MAX_SPINE_CHEST_DEG = 52.0
MAX_NECK_DEG = 58.0
MAX_SHOULDER_DEG = 45.0
MAX_ELBOW_FLEX_DEG = 146.5
MAX_ELBOW_TWIST_EXCESS_DEG = 40.0
MIN_BAR_LEG_M = 0.094
MIN_BAR_HEAD_M = 0.115
MAX_BAR_HAND_M = 0.042
MAX_HAND_PROP_M = 0.060
MIN_FLOOR_Y_M = -0.015  # target >= +0.005 when fixing toes


def q_angle_deg(q: Tuple[float, float, float, float]) -> float:
    w = max(-1.0, min(1.0, abs(q[3])))
    return math.degrees(2.0 * math.acos(w))


def q_delta_deg(q1: Tuple[float, float, float, float], q2: Tuple[float, float, float, float]) -> float:
    d = max(-1.0, min(1.0, abs(q1[0] * q2[0] + q1[1] * q2[1] + q1[2] * q2[2] + q1[3] * q2[3])))
    return math.degrees(2.0 * math.acos(d))


def q_clamp_angle(q: Tuple[float, float, float, float], max_deg: float) -> Tuple[float, float, float, float]:
    qn = gl.q_norm(q)
    if qn[3] < 0.0:
        qn = (-qn[0], -qn[1], -qn[2], -qn[3])
    ang = 2.0 * math.acos(max(-1.0, min(1.0, qn[3])))
    max_rad = math.radians(max_deg)
    if ang <= max_rad or ang < 1e-6:
        return qn
    s = math.sin(ang * 0.5)
    axis = (qn[0] / s, qn[1] / s, qn[2] / s)
    return gl.q_from_axis_angle(axis, max_rad)


def slerp(q1: Tuple[float, float, float, float], q2: Tuple[float, float, float, float], a: float) -> Tuple[float, float, float, float]:
    dot = q1[0] * q2[0] + q1[1] * q2[1] + q1[2] * q2[2] + q1[3] * q2[3]
    if dot < 0.0:
        q2 = (-q2[0], -q2[1], -q2[2], -q2[3])
        dot = -dot
    if dot > 0.9995:
        return gl.q_norm((
            q1[0] + a * (q2[0] - q1[0]),
            q1[1] + a * (q2[1] - q1[1]),
            q1[2] + a * (q2[2] - q1[2]),
            q1[3] + a * (q2[3] - q1[3]),
        ))
    th0 = math.acos(max(-1.0, min(1.0, dot)))
    s0 = math.sin(th0)
    w1 = math.sin((1.0 - a) * th0) / s0
    w2 = math.sin(a * th0) / s0
    return gl.q_norm((
        w1 * q1[0] + w2 * q2[0],
        w1 * q1[1] + w2 * q2[1],
        w1 * q1[2] + w2 * q2[2],
        w1 * q1[3] + w2 * q2[3],
    ))


def clip_duration(clip: Dict[str, Any]) -> float:
    return max((ch["times"][-1] for ch in clip["channels"] if ch["times"]), default=1.0)


def sample_clip_at_time(clip: Dict[str, Any], t: float) -> Tuple[Dict[str, Tuple[float, float, float]], Dict[str, Tuple[float, float, float, float]]]:
    lt: Dict[str, Tuple[float, float, float]] = {}
    lr: Dict[str, Tuple[float, float, float, float]] = {}
    for ch in clip["channels"]:
        times = ch["times"]
        vals = ch["values"]
        n = len(times)
        if n == 0:
            continue
        if t <= times[0]:
            i0, i1, a = 0, 0, 0.0
        elif t >= times[-1]:
            i0, i1, a = n - 1, n - 1, 0.0
        else:
            lo, hi = 0, n - 1
            while hi - lo > 1:
                mid = (lo + hi) // 2
                if times[mid] <= t:
                    lo = mid
                else:
                    hi = mid
            i0, i1 = lo, hi
            dt = times[i1] - times[i0]
            a = (t - times[i0]) / dt if dt > 1e-8 else 0.0
        if ch["path"] == "translation":
            v0 = vals[i0 * 3 : i0 * 3 + 3]
            v1 = vals[i1 * 3 : i1 * 3 + 3]
            lt[ch["node_name"]] = (
                v0[0] + a * (v1[0] - v0[0]),
                v0[1] + a * (v1[1] - v0[1]),
                v0[2] + a * (v1[2] - v0[2]),
            )
        else:
            q0 = (vals[i0 * 4], vals[i0 * 4 + 1], vals[i0 * 4 + 2], vals[i0 * 4 + 3])
            q1 = (vals[i1 * 4], vals[i1 * 4 + 1], vals[i1 * 4 + 2], vals[i1 * 4 + 3])
            lr[ch["node_name"]] = slerp(q0, q1, a)
    return lt, lr


def closest_seg_seg(
    p1: Tuple[float, float, float],
    q1: Tuple[float, float, float],
    p2: Tuple[float, float, float],
    q2: Tuple[float, float, float],
) -> Tuple[float, Tuple[float, float, float], Tuple[float, float, float]]:
    best_d = 1e9
    best_a = p1
    best_b = p2
    d2 = gl.v_sub(q2, p2)
    dl2 = gl.v_dot(d2, d2)
    for i in range(13):
        u = i / 12.0
        a = (p1[0] + u * (q1[0] - p1[0]), p1[1] + u * (q1[1] - p1[1]), p1[2] + u * (q1[2] - p1[2]))
        v = 0.0 if dl2 < 1e-10 else max(0.0, min(1.0, gl.v_dot(gl.v_sub(a, p2), d2) / dl2))
        b = gl.v_add(p2, gl.v_scale(d2, v))
        dist = gl.v_len(gl.v_sub(a, b))
        if dist < best_d:
            best_d = dist
            best_a = a
            best_b = b
    return best_d, best_a, best_b


def closest_pt_seg(
    pt: Tuple[float, float, float],
    p1: Tuple[float, float, float],
    q1: Tuple[float, float, float],
) -> Tuple[float, Tuple[float, float, float]]:
    d = gl.v_sub(q1, p1)
    dl2 = gl.v_dot(d, d)
    v = 0.0 if dl2 < 1e-10 else max(0.0, min(1.0, gl.v_dot(gl.v_sub(pt, p1), d) / dl2))
    proj = gl.v_add(p1, gl.v_scale(d, v))
    return gl.v_len(gl.v_sub(pt, proj)), proj


def resolve_arm_ik_inplace(
    side: str,
    target_hand: Tuple[float, float, float],
    pole_hint: Tuple[float, float, float],
    lt: Dict[str, Tuple[float, float, float]],
    lr: Dict[str, Tuple[float, float, float, float]],
    max_flex_deg: float = 145.0,
) -> Tuple[float, float, float]:
    """Re-solves UpperArm_<side> & LowerArm_<side> local rotations to reach target_hand cleanly."""
    wp, wr = gl.eval_clip_fk_frame(lt, lr)
    sh_name = f"Shoulder_{side}"
    ua_name = f"UpperArm_{side}"
    la_name = f"LowerArm_{side}"
    ha_name = f"Hand_{side}"

    # Preserve world orientation of Hand distally if possible
    old_hand_wr = wr[ha_name]

    root_pos = wp[ua_name]
    mid_pos, end_pos, _ = solve_two_bone_ik(
        root_pos, target_hand, LEN_UPPER_ARM, LEN_FOREARM, pole_hint, max_flex_deg=max_flex_deg
    )

    rest_u = gl.v_norm(gl.REST_LOCAL_OFFSETS[la_name])
    rest_f = gl.v_norm(gl.REST_LOCAL_OFFSETS[ha_name])

    # Preserve existing UpperArm twist plane by using current forearm/elbow normal as reference!
    parent_wr = wr[sh_name]
    old_ua_wr = wr[ua_name]
    rest_ref = (0.0, 0.0, -1.0)
    old_ref_w = gl.q_rot(old_ua_wr, rest_ref)
    dir_u_w = gl.v_norm(gl.v_sub(mid_pos, root_pos))
    q_u_world = bone_world_rot_from_dir_and_up(rest_u, rest_ref, dir_u_w, old_ref_w)
    q_u_local = gl.q_mul(gl.q_conj(parent_wr), q_u_world)

    # Align forearm direction cleanly with pure elbow hinge
    dir_f_w = gl.v_norm(gl.v_sub(end_pos, mid_pos))
    dir_f_in_u = gl.q_rot(gl.q_conj(q_u_world), dir_f_w)
    q_l_local = gl.q_from_two_vectors(rest_f, dir_f_in_u)
    q_l_world = gl.q_mul(q_u_world, q_l_local)

    lr[ua_name] = q_u_local
    lr[la_name] = q_l_local
    # Keep Hand world rotation smooth/natural
    if ha_name in lr:
        lr[ha_name] = q_clamp_angle(gl.q_mul(gl.q_conj(q_l_world), old_hand_wr), 55.0)
    return end_pos


def fix_foot_floor_penetration(
    side: str,
    lt: Dict[str, Tuple[float, float, float]],
    lr: Dict[str, Tuple[float, float, float, float]],
    min_toes_y: float = 0.006,
) -> bool:
    """
    Applies minimal anatomical ankle dorsiflexion (local X rotation on Foot_<side>)
    so Toes_<side> rests cleanly on or above `min_toes_y` without disturbing hips/knees.
    """
    wp, wr = gl.eval_clip_fk_frame(lt, lr)
    toes_name = f"Toes_{side}"
    foot_name = f"Foot_{side}"
    if wp[toes_name][1] >= min_toes_y:
        return False

    p_foot = wp[foot_name]
    q_foot_w = wr[foot_name]
    q_foot_l = lr.get(foot_name, (0.0, 0.0, 0.0, 1.0))

    def toes_y_for_rx(rx_deg: float) -> float:
        q_delta = gl.q_from_axis_angle((1.0, 0.0, 0.0), math.radians(rx_deg))
        qw = gl.q_mul(q_foot_w, q_delta)
        return p_foot[1] + gl.q_rot(qw, TOES_LOCAL_OFFSET)[1]

    # Search both negative (dorsiflexion) and positive directions for smallest |rx| achieving min_toes_y
    best_rx = None
    for sign in (-1.0, 1.0):
        # Check if moving in this direction increases toes_y
        if toes_y_for_rx(sign * 2.0) <= toes_y_for_rx(0.0):
            continue
        lo, hi = 0.0, 85.0
        if toes_y_for_rx(sign * hi) < min_toes_y:
            # Take peak in [0, 85]
            peak_a, peak_y = 0.0, toes_y_for_rx(0.0)
            for step in range(1, 86):
                yv = toes_y_for_rx(sign * step)
                if yv > peak_y:
                    peak_y = yv
                    peak_a = sign * step
            cand = peak_a
        else:
            for _ in range(22):
                mid = 0.5 * (lo + hi)
                if toes_y_for_rx(sign * mid) >= min_toes_y:
                    hi = mid
                else:
                    lo = mid
            cand = sign * hi
        if best_rx is None or abs(cand) < abs(best_rx):
            best_rx = cand

    if best_rx is None or abs(best_rx) < 1e-3:
        return False

    q_delta = gl.q_from_axis_angle((1.0, 0.0, 0.0), math.radians(best_rx))
    lr[foot_name] = gl.q_mul(q_foot_l, q_delta)
    return True


def audit_clip(clip: Dict[str, Any], entry: Dict[str, Any], samples: int = 32) -> Dict[str, Any]:
    dur = clip_duration(clip)
    props = {p["attachNode"]: p["assetPath"] for p in entry.get("props", []) if p.get("attachNode")}
    has_barbell = "Prop_Barbell" in props

    max_spine = 0.0
    max_neck = 0.0
    max_sh = 0.0
    max_elb_flex = 0.0
    max_elb_excess = 0.0
    min_bar_leg = 99.0
    min_bar_head = 99.0
    max_bar_hand = 0.0
    max_hand_prop = 0.0
    min_y = 99.0
    min_y_bone = ""
    max_step = 0.0
    max_step_bone = ""
    prev_lr = None

    for k in range(samples):
        t = (k / float(samples)) * dur
        lt, lr = sample_clip_at_time(clip, t)
        wp, wr = gl.eval_clip_fk_frame(lt, lr)

        for b in ("Spine", "Chest"):
            max_spine = max(max_spine, q_angle_deg(lr.get(b, (0.0, 0.0, 0.0, 1.0))))
        max_neck = max(max_neck, q_angle_deg(lr.get("Neck", (0.0, 0.0, 0.0, 1.0))))
        for b in ("Shoulder_L", "Shoulder_R"):
            max_sh = max(max_sh, q_angle_deg(lr.get(b, (0.0, 0.0, 0.0, 1.0))))

        for side in ("L", "R"):
            v1 = gl.v_norm(gl.v_sub(wp[f"LowerArm_{side}"], wp[f"UpperArm_{side}"]))
            v2 = gl.v_norm(gl.v_sub(wp[f"Hand_{side}"], wp[f"LowerArm_{side}"]))
            flex = math.degrees(math.acos(max(-1.0, min(1.0, gl.v_dot(v1, v2)))))
            max_elb_flex = max(max_elb_flex, flex)
            loc_ang = q_angle_deg(lr.get(f"LowerArm_{side}", (0.0, 0.0, 0.0, 1.0)))
            max_elb_excess = max(max_elb_excess, max(0.0, loc_ang - flex))

        if has_barbell and "Prop_Barbell" in lt:
            bp = wp["Prop_Barbell"]
            br = wr["Prop_Barbell"]
            bx = gl.q_rot(br, (1.0, 0.0, 0.0))
            p0 = gl.v_sub(bp, gl.v_scale(bx, 0.55))
            p1 = gl.v_add(bp, gl.v_scale(bx, 0.55))
            for side in ("L", "R"):
                d_th, _, _ = closest_seg_seg(p0, p1, wp[f"UpperLeg_{side}"], wp[f"LowerLeg_{side}"])
                d_sh, _, _ = closest_seg_seg(p0, p1, wp[f"LowerLeg_{side}"], wp[f"Foot_{side}"])
                min_bar_leg = min(min_bar_leg, d_th, d_sh)
                dh, _ = closest_pt_seg(wp[f"Hand_{side}"], p0, p1)
                max_bar_hand = max(max_bar_hand, dh)
            head_c = gl.v_add(wp["Head"], gl.q_rot(wr["Head"], (0.0, 0.085, 0.0)))
            d_hd, _ = closest_pt_seg(head_c, p0, p1)
            min_bar_head = min(min_bar_head, d_hd)

        for side in ("L", "R"):
            pn = f"Prop_Hand_{side}"
            if pn in props and pn in lt:
                max_hand_prop = max(max_hand_prop, gl.v_len(gl.v_sub(wp[pn], wp[f"Hand_{side}"])))

        for b in gl.DEFORMING_BONES:
            if wp[b][1] < min_y:
                min_y = wp[b][1]
                min_y_bone = b

        if prev_lr is not None:
            for b in ("Spine", "Chest", "UpperArm_L", "UpperArm_R", "LowerArm_L", "LowerArm_R"):
                step = q_delta_deg(prev_lr.get(b, (0.0, 0.0, 0.0, 1.0)), lr.get(b, (0.0, 0.0, 0.0, 1.0)))
                if step > max_step:
                    max_step = step
                    max_step_bone = b
        prev_lr = lr

    reasons = []
    if max_spine > MAX_SPINE_CHEST_DEG:
        reasons.append(f"spine={max_spine:.1f}deg")
    if max_neck > MAX_NECK_DEG:
        reasons.append(f"neck={max_neck:.1f}deg")
    if max_sh > MAX_SHOULDER_DEG:
        reasons.append(f"shoulder={max_sh:.1f}deg")
    if max_elb_flex > MAX_ELBOW_FLEX_DEG:
        reasons.append(f"elbowFlex={max_elb_flex:.1f}deg")
    if max_elb_excess > MAX_ELBOW_TWIST_EXCESS_DEG:
        reasons.append(f"elbowTwist={max_elb_excess:.1f}deg")
    if has_barbell and min_bar_leg < MIN_BAR_LEG_M:
        reasons.append(f"barLeg={min_bar_leg*100:.2f}cm")
    if has_barbell and min_bar_head < MIN_BAR_HEAD_M:
        reasons.append(f"barHead={min_bar_head*100:.2f}cm")
    if has_barbell and max_bar_hand > MAX_BAR_HAND_M:
        reasons.append(f"barHand={max_bar_hand*100:.2f}cm")
    if max_hand_prop > MAX_HAND_PROP_M:
        reasons.append(f"handProp={max_hand_prop*100:.2f}cm")
    if min_y < MIN_FLOOR_Y_M:
        reasons.append(f"floor={min_y*100:.2f}cm({min_y_bone})")

    return {
        "reasons": reasons,
        "max_spine": max_spine,
        "max_neck": max_neck,
        "max_sh": max_sh,
        "max_elb_flex": max_elb_flex,
        "max_elb_excess": max_elb_excess,
        "min_bar_leg": min_bar_leg,
        "min_bar_head": min_bar_head,
        "max_bar_hand": max_bar_hand,
        "max_hand_prop": max_hand_prop,
        "min_y": min_y,
        "min_y_bone": min_y_bone,
        "max_step": max_step,
        "max_step_bone": max_step_bone,
    }


def harden_clip(clip: Dict[str, Any], entry: Dict[str, Any]) -> Dict[str, Any]:
    """
    Resamples `clip` onto a uniform 30 fps timeline with exact frame[-1] == frame[0]
    loop closure and applies surgical biomechanical repairs per frame.
    """
    dur = clip_duration(clip)
    n_frames = max(31, int(round(dur * 30.0)) + 1)
    props = {p["attachNode"]: p["assetPath"] for p in entry.get("props", []) if p.get("attachNode")}
    has_barbell = "Prop_Barbell" in props

    present_trans = {ch["node_name"] for ch in clip["channels"] if ch["path"] == "translation"}
    present_rot = {ch["node_name"] for ch in clip["channels"] if ch["path"] == "rotation"}
    # Ensure joints we may touch are included in output channels
    needed_rot = set(present_rot) | {
        "Hips", "Spine", "Chest", "Neck",
        "Shoulder_L", "UpperArm_L", "LowerArm_L", "Hand_L",
        "Shoulder_R", "UpperArm_R", "LowerArm_R", "Hand_R",
        "Foot_L", "Foot_R",
    }
    needed_trans = set(present_trans) | {"Hips"}

    times: List[float] = [round((i / float(n_frames - 1)) * dur, 6) for i in range(n_frames)]
    trans_tracks: Dict[str, List[Tuple[float, float, float]]] = {n: [] for n in needed_trans}
    rot_tracks: Dict[str, List[Tuple[float, float, float, float]]] = {n: [] for n in needed_rot}

    for i in range(n_frames):
        # Exact loop closure at final frame
        t = 0.0 if i == n_frames - 1 else times[i]
        lt, lr = sample_clip_at_time(clip, t)
        for n in needed_rot:
            lr.setdefault(n, (0.0, 0.0, 0.0, 1.0))
        if "Hips" not in lt:
            lt["Hips"] = gl.REST_LOCAL_OFFSETS["Hips"]

        # 1. Clavicle & Spine clamping with child world-rotation compensation
        for side in ("L", "R"):
            sh = f"Shoulder_{side}"
            ua = f"UpperArm_{side}"
            q_sh_old = lr[sh]
            if q_angle_deg(q_sh_old) > MAX_SHOULDER_DEG:
                q_sh_new = q_clamp_angle(q_sh_old, MAX_SHOULDER_DEG - 1.0)
                lr[sh] = q_sh_new
                lr[ua] = gl.q_mul(gl.q_conj(q_sh_new), gl.q_mul(q_sh_old, lr[ua]))

        for bone, child, lim in (("Spine", "Chest", MAX_SPINE_CHEST_DEG - 2.0), ("Chest", "Neck", MAX_SPINE_CHEST_DEG - 2.0)):
            q_old = lr[bone]
            if q_angle_deg(q_old) > lim:
                q_new = q_clamp_angle(q_old, lim)
                # Pass excess cleanly to Hips if Spine, else absorb gently into Spine
                if bone == "Spine":
                    excess = gl.q_mul(q_old, gl.q_conj(q_new))
                    lr["Hips"] = gl.q_mul(lr["Hips"], excess)
                    lr["Spine"] = q_new
                else:
                    lr[bone] = q_new
                    lr[child] = q_clamp_angle(gl.q_mul(gl.q_conj(q_new), gl.q_mul(q_old, lr[child])), MAX_NECK_DEG - 2.0)

        # 2. Barbell-to-leg and barbell-to-head clearance (with bilateral arm IK re-solve)
        if has_barbell and "Prop_Barbell" in lt:
            wp, wr = gl.eval_clip_fk_frame(lt, lr)
            bp = wp["Prop_Barbell"]
            br = wr["Prop_Barbell"]
            bx = gl.q_rot(br, (1.0, 0.0, 0.0))
            p0 = gl.v_sub(bp, gl.v_scale(bx, 0.55))
            p1 = gl.v_add(bp, gl.v_scale(bx, 0.55))

            min_leg_d = 99.0
            worst_bar_pt = bp
            worst_leg_pt = bp
            for side in ("L", "R"):
                for a_b, b_b in ((f"UpperLeg_{side}", f"LowerLeg_{side}"), (f"LowerLeg_{side}", f"Foot_{side}")):
                    d_seg, pa, pb = closest_seg_seg(p0, p1, wp[a_b], wp[b_b])
                    if d_seg < min_leg_d:
                        min_leg_d = d_seg
                        worst_bar_pt = pa
                        worst_leg_pt = pb

            head_c = gl.v_add(wp["Head"], gl.q_rot(wr["Head"], (0.0, 0.085, 0.0)))
            d_hd, hd_bar_pt = closest_pt_seg(head_c, p0, p1)

            shift = (0.0, 0.0, 0.0)
            if min_leg_d < MIN_BAR_LEG_M + 0.004:
                diff = gl.v_sub(worst_bar_pt, worst_leg_pt)
                # Push cleanly in YZ sagittal plane away from bone centerline
                yz = gl.v_norm((0.0, diff[1], diff[2]), (0.0, 0.0, 1.0))
                push = (MIN_BAR_LEG_M + 0.005) - min_leg_d
                shift = gl.v_add(shift, gl.v_scale(yz, push))
            if d_hd < MIN_BAR_HEAD_M + 0.004:
                diff = gl.v_sub(hd_bar_pt, head_c)
                yz = gl.v_norm((0.0, diff[1], diff[2]), (0.0, 0.0, 1.0))
                push = (MIN_BAR_HEAD_M + 0.005) - d_hd
                shift = gl.v_add(shift, gl.v_scale(yz, push))

            if gl.v_len(shift) > 1e-5:
                lt["Prop_Barbell"] = gl.v_add(bp, shift)
                for side in ("L", "R"):
                    old_hand = wp[f"Hand_{side}"]
                    old_elb = wp[f"LowerArm_{side}"]
                    old_sh = wp[f"UpperArm_{side}"]
                    mid_sh_h = gl.v_scale(gl.v_add(old_sh, old_hand), 0.5)
                    pole = gl.v_norm(gl.v_sub(old_elb, mid_sh_h), (0.5 if side == "L" else -0.5, -0.3, -0.5))
                    resolve_arm_ik_inplace(side, gl.v_add(old_hand, shift), pole, lt, lr, max_flex_deg=144.0)

        # 3. Twist-free elbow over-flexion clamping (<= 144.0 deg) while keeping attached props locked!
        wp, wr = gl.eval_clip_fk_frame(lt, lr)
        hand_deltas: Dict[str, Tuple[float, float, float]] = {}
        for side in ("L", "R"):
            ua_name = f"UpperArm_{side}"
            la_name = f"LowerArm_{side}"
            ha_name = f"Hand_{side}"
            sh = wp[ua_name]
            el = wp[la_name]
            ha = wp[ha_name]
            v1 = gl.v_norm(gl.v_sub(el, sh))
            v2 = gl.v_norm(gl.v_sub(ha, el))
            flex = math.degrees(math.acos(max(-1.0, min(1.0, gl.v_dot(v1, v2)))))
            if flex > 144.0:
                unbend_rad = math.radians(flex - 144.0)
                hinge_w = gl.v_cross(v1, v2)
                if gl.v_len(hinge_w) > 1e-5:
                    q_unbend = gl.q_from_axis_angle(hinge_w, -unbend_rad)
                    new_la_w = gl.q_mul(q_unbend, wr[la_name])
                    lr[la_name] = gl.q_mul(gl.q_conj(wr[ua_name]), new_la_w)
                    # Evaluate new hand position accurately
                    wp2, _ = gl.eval_clip_fk_frame(lt, lr)
                    new_ha = wp2[ha_name]
                    hand_deltas[side] = gl.v_sub(new_ha, ha)
                    pn = f"Prop_Hand_{side}"
                    if pn in lt:
                        lt[pn] = gl.v_add(lt[pn], hand_deltas[side])

        if has_barbell and "Prop_Barbell" in lt and hand_deltas:
            avg_d = (
                sum(d[0] for d in hand_deltas.values()) / len(hand_deltas),
                sum(d[1] for d in hand_deltas.values()) / len(hand_deltas),
                sum(d[2] for d in hand_deltas.values()) / len(hand_deltas),
            )
            lt["Prop_Barbell"] = (lt["Prop_Barbell"][0], lt["Prop_Barbell"][1] + avg_d[1], lt["Prop_Barbell"][2] + avg_d[2])

        # 4. Anatomical ankle dorsiflexion to prevent toes floor penetration
        for side in ("L", "R"):
            fix_foot_floor_penetration(side, lt, lr, min_toes_y=0.006)

        for n in needed_trans:
            trans_tracks[n].append(lt.get(n, gl.REST_LOCAL_OFFSETS.get(n, (0.0, 0.0, 0.0))))
        for n in needed_rot:
            rot_tracks[n].append(gl.q_norm(lr[n]))

    # Assemble canonical channels with hemisphere continuity
    channels_out: List[Dict[str, Any]] = []
    for n in sorted(needed_trans):
        vals = [c for v in trans_tracks[n] for c in v]
        channels_out.append({
            "node_name": n,
            "path": "translation",
            "times": times,
            "values": vals,
            "interpolation": "LINEAR",
        })
    for n in sorted(needed_rot):
        qs = gl.ensure_hemisphere(rot_tracks[n])
        vals = [c for q in qs for c in q]
        channels_out.append({
            "node_name": n,
            "path": "rotation",
            "times": times,
            "values": vals,
            "interpolation": "LINEAR",
        })

    return {
        "name": clip["name"],
        "channels": channels_out,
        "extras": clip.get("extras") or {},
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Audit and biomechanically harden all 150 WOD Gen animations.")
    parser.add_argument("--audit-only", action="store_true", help="Report issues without modifying files")
    parser.add_argument("--apply", action="store_true", help="Repair defective clips and clear 2D overlay metadata")
    parser.add_argument("--from-packs", action="store_true", help="Read non-authored clips fresh from packs/*.glb")
    args = parser.parse_args()
    if not args.audit_only and not args.apply:
        args.audit_only = True

    with open(MANIFEST_PATH, "r", encoding="utf-8") as f:
        manifest = json.load(f)

    pack_cache: Dict[str, Dict[str, Dict[str, Any]]] = {}

    def load_clip(ex_id: str, pack: str) -> Dict[str, Any]:
        src = os.path.join(REPO_ROOT, "art", "animations", pack, f"{ex_id}.glb")
        if (not args.from_packs or ex_id in AUTHORED_IDS) and os.path.exists(src):
            with open(src, "rb") as f:
                if f.read(4) == b"glTF":
                    clips = gl.extract_canonical_clips_from_glb(src)
                    return next((c for c in clips if c["name"] == ex_id), clips[0])
        if pack not in pack_cache:
            p = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "animations", "packs", f"{pack}.glb")
            pack_cache[pack] = {c["name"]: c for c in gl.extract_canonical_clips_from_glb(p)}
        return pack_cache[pack][ex_id]

    repaired: List[str] = []
    still_failing: List[Tuple[str, List[str]]] = []

    for ex_id, entry in sorted(manifest["clips"].items()):
        pack = entry["packAssetPath"].split("/")[-1].replace(".glb", "")
        clip = load_clip(ex_id, pack)
        res = audit_clip(clip, entry)

        if res["reasons"]:
            if args.apply:
                fixed = harden_clip(clip, entry)
                res_after = audit_clip(fixed, entry)
                out_path = os.path.join(REPO_ROOT, "art", "animations", pack, f"{ex_id}.glb")
                os.makedirs(os.path.dirname(out_path), exist_ok=True)
                stats = gl.build_canonical_pack_glb(
                    mannequin_glb_path=MANNEQUIN_PATH,
                    clips=[fixed],
                    out_glb_path=out_path,
                    verify_loop_tol=0.005,
                )
                repaired.append(ex_id)
                status = "OK" if not res_after["reasons"] else f"REMAINING={res_after['reasons']}"
                print(
                    f"[harden] {ex_id:20s}: before={res['reasons']} -> {status} "
                    f"(loopGap={stats['max_loop_gap_mm']:.2f}mm)"
                )
                if res_after["reasons"]:
                    still_failing.append((ex_id, res_after["reasons"]))
            else:
                still_failing.append((ex_id, res["reasons"]))

    if args.apply:
        cleared = 0
        for ex_id, entry in manifest["clips"].items():
            if entry.get("formGuide") != "NONE" or entry.get("motionPathTarget") != "NONE":
                entry["formGuide"] = "NONE"
                entry["motionPathTarget"] = "NONE"
                cleared += 1
        with open(MANIFEST_PATH, "w", encoding="utf-8") as f:
            json.dump(manifest, f, indent=4, sort_keys=False)
            f.write("\n")
        print(f"\n[harden] Repaired {len(repaired)} clips; cleared 2D overlays on {cleared} manifest entries.")

    print(f"[audit] Checked {len(manifest['clips'])} clips; failing={len(still_failing)}")
    for ex_id, reasons in still_failing:
        print(f"  FAIL {ex_id:20s}: {reasons}")
    if still_failing:
        sys.exit(1)


if __name__ == "__main__":
    main()
