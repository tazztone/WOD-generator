"""
Shared glTF 2.0 binary utilities, canonical 21-bone rig contract, quaternion/FK math,
and deterministic GLB canonicalizer matching `docs/ANIMATION_RIG_CONTRACT.md` and
`GltfAssetIntegrityTest.kt`.
"""

import json
import math
import struct
from typing import Any, Dict, List, Optional, Sequence, Tuple

GLB_MAGIC = 0x46546C67
GLB_VERSION = 2
CHUNK_JSON = 0x4E4F534A
CHUNK_BIN = 0x004E4942

RIG_ROOT = "RigRoot"
MANNEQUIN_MESH = "MannequinMesh"

DEFORMING_BONES: List[str] = [
    "Hips", "Spine", "Chest", "Neck", "Head",
    "UpperLeg_L", "LowerLeg_L", "Foot_L", "Toes_L",
    "UpperLeg_R", "LowerLeg_R", "Foot_R", "Toes_R",
    "Shoulder_L", "UpperArm_L", "LowerArm_L", "Hand_L",
    "Shoulder_R", "UpperArm_R", "LowerArm_R", "Hand_R",
]

BONE_PARENTS: Dict[str, str] = {
    "Hips": RIG_ROOT,
    "Spine": "Hips",
    "Chest": "Spine",
    "Neck": "Chest",
    "Head": "Neck",
    "UpperLeg_L": "Hips",
    "LowerLeg_L": "UpperLeg_L",
    "Foot_L": "LowerLeg_L",
    "Toes_L": "Foot_L",
    "UpperLeg_R": "Hips",
    "LowerLeg_R": "UpperLeg_R",
    "Foot_R": "LowerLeg_R",
    "Toes_R": "Foot_R",
    "Shoulder_L": "Chest",
    "UpperArm_L": "Shoulder_L",
    "LowerArm_L": "UpperArm_L",
    "Hand_L": "LowerArm_L",
    "Shoulder_R": "Chest",
    "UpperArm_R": "Shoulder_R",
    "LowerArm_R": "UpperArm_R",
    "Hand_R": "LowerArm_R",
}

REST_LOCAL_OFFSETS: Dict[str, Tuple[float, float, float]] = {
    "Hips": (0.0, 0.950, 0.0),
    "Spine": (0.0, 0.250, 0.0),
    "Chest": (0.0, 0.270, 0.0),
    "Neck": (0.0, 0.100, 0.0),
    "Head": (0.0, 0.110, 0.0),
    "UpperLeg_L": (0.105, 0.0, 0.0),
    "LowerLeg_L": (0.0, -0.440, 0.0),
    "Foot_L": (0.0, -0.430, 0.0),
    "Toes_L": (0.0, -0.080, 0.170),
    "UpperLeg_R": (-0.105, 0.0, 0.0),
    "LowerLeg_R": (0.0, -0.440, 0.0),
    "Foot_R": (0.0, -0.430, 0.0),
    "Toes_R": (0.0, -0.080, 0.170),
    "Shoulder_L": (0.055, 0.0, 0.0),
    "UpperArm_L": (0.130, 0.0, 0.0),
    "LowerArm_L": (0.245746, -0.172073, 0.0),
    "Hand_L": (0.229363, -0.160601, 0.0),
    "Shoulder_R": (-0.055, 0.0, 0.0),
    "UpperArm_R": (-0.130, 0.0, 0.0),
    "LowerArm_R": (-0.245746, -0.172073, 0.0),
    "Hand_R": (-0.229363, -0.160601, 0.0),
}

PROP_NODES: List[str] = [
    "Prop_Barbell",
    "Prop_Hand_R",
    "Prop_Hand_L",
    "Prop_Free",
    "Prop_Ring_R",
    "Prop_Ring_L",
]

TRANSLATION_ALLOWED_NODES = {"Hips"} | set(PROP_NODES)

CANONICAL_NODE_ORDER: List[str] = [RIG_ROOT] + DEFORMING_BONES + PROP_NODES + [MANNEQUIN_MESH]
CANONICAL_INDEX: Dict[str, int] = {name: i for i, name in enumerate(CANONICAL_NODE_ORDER)}

# Shared active-region camera framing constants (single source of truth for reframe_cameras.py & render_thumbnails.py)
REFERENCE_STAGE_ASPECT: float = 1.40
UPPER_BODY_CROP_IDS: Dict[str, float] = {
    "arnold_press": 0.78,
    "strict_press_bb": 0.78,
    "kb_press": 0.78,
    "push_press_bb": 0.68,
    "push_press_db": 0.68,
    "bb_bicep_curl": 0.76,
    "db_bicep_curl": 0.76,
    "db_hammer_curl": 0.76,
    "db_lateral_raise": 0.78,
    "db_tricep_ext": 0.78,
    "db_rear_delt_fly": 0.64,
    "bb_shrug": 0.76,
    "upright_row": 0.74,
    "side_bend_db": 0.68,
}
LOWER_BODY_CROP_MAX_Y: Dict[str, float] = {
    "standing_calf_raise": 1.08,
}

# Compute canonical world rest positions & frozen Inverse Bind Matrices (column-major 4x4)
def compute_canonical_rest_world() -> Dict[str, Tuple[float, float, float]]:
    world: Dict[str, Tuple[float, float, float]] = {RIG_ROOT: (0.0, 0.0, 0.0)}
    for b in DEFORMING_BONES:
        px, py, pz = world[BONE_PARENTS[b]]
        dx, dy, dz = REST_LOCAL_OFFSETS[b]
        world[b] = (px + dx, py + dy, pz + dz)
    return world


CANONICAL_REST_WORLD = compute_canonical_rest_world()


def canonical_ibms_flat() -> List[float]:
    out: List[float] = []
    for b in DEFORMING_BONES:
        wx, wy, wz = CANONICAL_REST_WORLD[b]
        # Pure translation inverse (identity rest rotation) in column-major glTF MAT4
        out.extend([
            1.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, 1.0, 0.0,
            -wx, -wy, -wz, 1.0,
        ])
    return out


# ---------------- Vector & Quaternion Math (glTF [x, y, z, w]) ----------------

def v_add(a, b):
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])

def v_sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])

def v_scale(a, s: float):
    return (a[0] * s, a[1] * s, a[2] * s)

def v_dot(a, b) -> float:
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

def v_cross(a, b):
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )

def v_len(a) -> float:
    return math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])

def v_norm(a, fallback=(0.0, 1.0, 0.0)):
    l = v_len(a)
    if l < 1e-8:
        return fallback
    return (a[0] / l, a[1] / l, a[2] / l)

def q_norm(q):
    l = math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
    if l < 1e-8:
        return (0.0, 0.0, 0.0, 1.0)
    return (q[0] / l, q[1] / l, q[2] / l, q[3] / l)

def q_mul(a, b):
    ax, ay, az, aw = a
    bx, by, bz, bw = b
    return q_norm((
        aw * bx + ax * bw + ay * bz - az * by,
        aw * by - ax * bz + ay * bw + az * bx,
        aw * bz + ax * by - ay * bx + az * bw,
        aw * bw - ax * bx - ay * by - az * bz,
    ))

def q_conj(q):
    return (-q[0], -q[1], -q[2], q[3])

def q_rot(q, v):
    qx, qy, qz, qw = q
    vx, vy, vz = v
    tx = 2.0 * (qy * vz - qz * vy)
    ty = 2.0 * (qz * vx - qx * vz)
    tz = 2.0 * (qx * vy - qy * vx)
    return (
        vx + qw * tx + (qy * tz - qz * ty),
        vy + qw * ty + (qz * tx - qx * tz),
        vz + qw * tz + (qx * ty - qy * tx),
    )

def q_from_axis_angle(axis, angle_rad: float):
    ax, ay, az = v_norm(axis, (0.0, 1.0, 0.0))
    s = math.sin(angle_rad * 0.5)
    c = math.cos(angle_rad * 0.5)
    return q_norm((ax * s, ay * s, az * s, c))

def q_from_two_vectors(u, v):
    u = v_norm(u)
    v = v_norm(v)
    d = v_dot(u, v)
    if d >= 0.999999:
        return (0.0, 0.0, 0.0, 1.0)
    if d <= -0.999999:
        ortho = v_cross((1.0, 0.0, 0.0), u)
        if v_len(ortho) < 1e-4:
            ortho = v_cross((0.0, 1.0, 0.0), u)
        return q_from_axis_angle(ortho, math.pi)
    c = v_cross(u, v)
    return q_norm((c[0], c[1], c[2], 1.0 + d))

def q_from_basis(bx, by, bz):
    """Converts orthonormal right-handed basis columns (bx, by, bz) to unit quaternion [x,y,z,w]."""
    m00, m10, m20 = bx
    m01, m11, m21 = by
    m02, m12, m22 = bz
    tr = m00 + m11 + m22
    if tr > 0.0:
        s = math.sqrt(tr + 1.0) * 2.0
        w = 0.25 * s
        x = (m21 - m12) / s
        y = (m02 - m20) / s
        z = (m10 - m01) / s
    elif m00 > m11 and m00 > m22:
        s = math.sqrt(1.0 + m00 - m11 - m22) * 2.0
        w = (m21 - m12) / s
        x = 0.25 * s
        y = (m01 + m10) / s
        z = (m02 + m20) / s
    elif m11 > m22:
        s = math.sqrt(1.0 + m11 - m00 - m22) * 2.0
        w = (m02 - m20) / s
        x = (m01 + m10) / s
        y = 0.25 * s
        z = (m12 + m21) / s
    else:
        s = math.sqrt(1.0 + m22 - m00 - m11) * 2.0
        w = (m10 - m01) / s
        x = (m02 + m20) / s
        y = (m12 + m21) / s
        z = 0.25 * s
    return q_norm((x, y, z, w))


def ensure_hemisphere(quats: List[Tuple[float, float, float, float]]) -> List[Tuple[float, float, float, float]]:
    out: List[Tuple[float, float, float, float]] = []
    for q in quats:
        qn = q_norm(q)
        if out:
            p = out[-1]
            if p[0] * qn[0] + p[1] * qn[1] + p[2] * qn[2] + p[3] * qn[3] < 0.0:
                qn = (-qn[0], -qn[1], -qn[2], -qn[3])
        out.append(qn)
    return out


def gltf_euler_deg_to_quat(rx_deg: float, ry_deg: float, rz_deg: float) -> Tuple[float, float, float, float]:
    """Converts staticRotationDeg matching Filament's exact Rz * Ry * Rx order into glTF [x, y, z, w]."""
    qx = q_from_axis_angle((1.0, 0.0, 0.0), math.radians(rx_deg))
    qy = q_from_axis_angle((0.0, 1.0, 0.0), math.radians(ry_deg))
    qz = q_from_axis_angle((0.0, 0.0, 1.0), math.radians(rz_deg))
    return q_mul(q_mul(qz, qy), qx)


def gltf_euler_deg_to_blender_wxyz(rx_deg: float, ry_deg: float, rz_deg: float) -> Tuple[float, float, float, float]:
    """
    Converts a glTF Y-up Rz*Ry*Rx rotation directly into a Blender Z-up quaternion (w, x, y, z),
    avoiding multi-axis Euler permutation drift between Filament runtime and Cycles thumbnails.
    """
    qx, qy, qz, qw = gltf_euler_deg_to_quat(rx_deg, ry_deg, rz_deg)
    # Basis change (gx, gy, gz) -> (gx, -gz, gy) maps rotation axis identically
    return (qw, qx, -qz, qy)


# ---------------- GLB Binary Read / Write ----------------

COMP_TYPE_INFO = {
    5120: ("b", 1),
    5121: ("B", 1),
    5122: ("h", 2),
    5123: ("H", 2),
    5125: ("I", 4),
    5126: ("f", 4),
}

TYPE_NUM_COMPS = {
    "SCALAR": 1,
    "VEC2": 2,
    "VEC3": 3,
    "VEC4": 4,
    "MAT4": 16,
}


def load_glb(path: str) -> Tuple[Dict[str, Any], bytes]:
    with open(path, "rb") as f:
        data = f.read()
    magic, version, total_len = struct.unpack_from("<III", data, 0)
    if magic != GLB_MAGIC or version != GLB_VERSION:
        raise ValueError(f"Invalid GLB header in {path}")
    jlen, jtype = struct.unpack_from("<II", data, 12)
    if jtype != CHUNK_JSON:
        raise ValueError(f"Missing JSON chunk in {path}")
    root = json.loads(data[20 : 20 + jlen].decode("utf-8").rstrip(" \x00"))
    boff = 20 + jlen
    if boff + 8 <= len(data):
        blen, btype = struct.unpack_from("<II", data, boff)
        if btype != CHUNK_BIN:
            raise ValueError(f"Expected BIN chunk in {path}")
        bin_chunk = data[boff + 8 : boff + 8 + blen]
    else:
        bin_chunk = b""
    return root, bin_chunk


def save_glb(path: str, root: Dict[str, Any], bin_data: bytes) -> None:
    json_bytes = json.dumps(root, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    while len(json_bytes) % 4 != 0:
        json_bytes += b" "
    bin_bytes = bytearray(bin_data)
    while len(bin_bytes) % 4 != 0:
        bin_bytes.append(0)
    total_len = 12 + 8 + len(json_bytes) + (8 + len(bin_bytes) if bin_bytes else 0)
    with open(path, "wb") as f:
        f.write(struct.pack("<III", GLB_MAGIC, GLB_VERSION, total_len))
        f.write(struct.pack("<II", len(json_bytes), CHUNK_JSON))
        f.write(json_bytes)
        if bin_bytes:
            f.write(struct.pack("<II", len(bin_bytes), CHUNK_BIN))
            f.write(bin_bytes)


def read_accessor(root: Dict[str, Any], bin_data: bytes, acc_idx: int) -> Tuple[Tuple[Any, ...], int, int, str]:
    acc = root["accessors"][acc_idx]
    bv = root["bufferViews"][acc["bufferView"]]
    comp_type = acc["componentType"]
    fmt_char, comp_size = COMP_TYPE_INFO[comp_type]
    acc_type = acc["type"]
    n_comps = TYPE_NUM_COMPS[acc_type]
    count = acc["count"]
    byte_offset = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    stride = bv.get("byteStride")
    elem_bytes = n_comps * comp_size
    if not stride or stride == elem_bytes:
        vals = struct.unpack_from(f"<{count * n_comps}{fmt_char}", bin_data, byte_offset)
    else:
        vals_list = []
        for i in range(count):
            vals_list.extend(struct.unpack_from(f"<{n_comps}{fmt_char}", bin_data, byte_offset + i * stride))
        vals = tuple(vals_list)
    return vals, n_comps, comp_type, acc_type


class BinBuilder:
    """Packs tightly aligned glTF bufferViews + accessors into a single BIN buffer."""

    def __init__(self) -> None:
        self.buf = bytearray()
        self.buffer_views: List[Dict[str, Any]] = []
        self.accessors: List[Dict[str, Any]] = []

    def _align4(self) -> None:
        while len(self.buf) % 4 != 0:
            self.buf.append(0)

    def add_raw(
        self,
        raw_bytes: bytes,
        count: int,
        comp_type: int,
        acc_type: str,
        target: Optional[int] = None,
        min_vals: Optional[List[float]] = None,
        max_vals: Optional[List[float]] = None,
        normalized: bool = False,
    ) -> int:
        self._align4()
        offset = len(self.buf)
        self.buf.extend(raw_bytes)
        bv: Dict[str, Any] = {
            "buffer": 0,
            "byteOffset": offset,
            "byteLength": len(raw_bytes),
        }
        if target is not None:
            bv["target"] = target
        bv_idx = len(self.buffer_views)
        self.buffer_views.append(bv)

        acc: Dict[str, Any] = {
            "bufferView": bv_idx,
            "componentType": comp_type,
            "count": count,
            "type": acc_type,
        }
        if normalized:
            acc["normalized"] = True
        if min_vals is not None:
            acc["min"] = min_vals
        if max_vals is not None:
            acc["max"] = max_vals
        acc_idx = len(self.accessors)
        self.accessors.append(acc)
        return acc_idx

    def add_floats(
        self,
        vals: Sequence[float],
        acc_type: str,
        target: Optional[int] = None,
        include_minmax: bool = False,
    ) -> int:
        n_comps = TYPE_NUM_COMPS[acc_type]
        count = len(vals) // n_comps
        raw = struct.pack(f"<{len(vals)}f", *vals)
        min_v = max_v = None
        if include_minmax and count > 0:
            min_v = [min(vals[i::n_comps]) for i in range(n_comps)]
            max_v = [max(vals[i::n_comps]) for i in range(n_comps)]
        return self.add_raw(raw, count, 5126, acc_type, target=target, min_vals=min_v, max_vals=max_v)


# ---------------- Canonical Node Hierarchy & FK Evaluation ----------------

def build_canonical_nodes(mesh_idx: int = 0, skin_idx: int = 0) -> List[Dict[str, Any]]:
    children_map: Dict[str, List[int]] = {n: [] for n in CANONICAL_NODE_ORDER}
    for b in DEFORMING_BONES:
        children_map[BONE_PARENTS[b]].append(CANONICAL_INDEX[b])
    for p in PROP_NODES:
        children_map[RIG_ROOT].append(CANONICAL_INDEX[p])
    children_map[RIG_ROOT].append(CANONICAL_INDEX[MANNEQUIN_MESH])

    nodes: List[Dict[str, Any]] = []
    for name in CANONICAL_NODE_ORDER:
        node: Dict[str, Any] = {"name": name}
        if name in REST_LOCAL_OFFSETS:
            ox, oy, oz = REST_LOCAL_OFFSETS[name]
            if abs(ox) > 1e-7 or abs(oy) > 1e-7 or abs(oz) > 1e-7:
                node["translation"] = [round(ox, 6), round(oy, 6), round(oz, 6)]
        if name == MANNEQUIN_MESH:
            node["mesh"] = mesh_idx
            node["skin"] = skin_idx
        ch = children_map[name]
        if ch:
            node["children"] = ch
        nodes.append(node)
    return nodes


def eval_clip_fk_frame(
    local_t: Dict[str, Tuple[float, float, float]],
    local_r: Dict[str, Tuple[float, float, float, float]],
) -> Tuple[Dict[str, Tuple[float, float, float]], Dict[str, Tuple[float, float, float, float]]]:
    """Evaluates world positions and world rotations for all canonical bones + prop nodes."""
    wp: Dict[str, Tuple[float, float, float]] = {RIG_ROOT: (0.0, 0.0, 0.0)}
    wr: Dict[str, Tuple[float, float, float, float]] = {RIG_ROOT: (0.0, 0.0, 0.0, 1.0)}
    for b in DEFORMING_BONES:
        p = BONE_PARENTS[b]
        lt = local_t.get(b, REST_LOCAL_OFFSETS[b])
        lr = local_r.get(b, (0.0, 0.0, 0.0, 1.0))
        rt = q_rot(wr[p], lt)
        wp[b] = v_add(wp[p], rt)
        wr[b] = q_mul(wr[p], lr)
    for prop in PROP_NODES:
        wp[prop] = local_t.get(prop, (0.0, 0.0, 0.0))
        wr[prop] = local_r.get(prop, (0.0, 0.0, 0.0, 1.0))
    return wp, wr


def measure_clip_loop_gap(channels_data: List[Dict[str, Any]]) -> float:
    """Measures max world-space bone gap (meters) between t=start and t=end."""
    def eval_end(use_end: bool) -> Dict[str, Tuple[float, float, float]]:
        lt: Dict[str, Tuple[float, float, float]] = {}
        lr: Dict[str, Tuple[float, float, float, float]] = {}
        for ch in channels_data:
            n = ch["node_name"]
            vals = ch["values"]
            if ch["path"] == "translation":
                v = vals[-3:] if use_end else vals[:3]
                lt[n] = (v[0], v[1], v[2])
            elif ch["path"] == "rotation":
                v = vals[-4:] if use_end else vals[:4]
                lr[n] = (v[0], v[1], v[2], v[3])
        wp, _ = eval_clip_fk_frame(lt, lr)
        return wp

    p0 = eval_end(False)
    p1 = eval_end(True)
    animated_props = {ch["node_name"] for ch in channels_data if ch["node_name"] in PROP_NODES}
    checked_nodes = list(DEFORMING_BONES) + sorted(animated_props)
    return max(v_len(v_sub(p0[b], p1[b])) for b in checked_nodes)


def extract_canonical_clips_from_glb(glb_path: str) -> List[Dict[str, Any]]:
    """
    Extracts normalized animation clip dictionaries from any glTF 2.0 `.glb`
    (bootstrap or Blender-exported), stripping illegal distal translation/scale channels
    and enforcing unit-quaternion hemisphere continuity.
    """
    root, bin_data = load_glb(glb_path)
    nodes = root.get("nodes", [])
    node_names = [n.get("name", "") for n in nodes]
    clips: List[Dict[str, Any]] = []

    for anim in root.get("animations", []):
        clip_name = anim.get("name", "")
        samplers = anim.get("samplers", [])
        channels_out: List[Dict[str, Any]] = []
        seen_targets = set()

        for ch in anim.get("channels", []):
            target = ch.get("target", {})
            if "node" not in target:
                continue
            node_name = node_names[target["node"]]
            path = target.get("path")
            if node_name not in CANONICAL_INDEX:
                continue
            if path == "scale" or path == "weights":
                continue
            if path == "translation" and node_name not in TRANSLATION_ALLOWED_NODES:
                continue
            if path not in ("translation", "rotation"):
                continue
            key = (node_name, path)
            if key in seen_targets:
                continue
            seen_targets.add(key)

            samp = samplers[ch["sampler"]]
            times_t, _, _, _ = read_accessor(root, bin_data, samp["input"])
            vals_t, n_comps, _, _ = read_accessor(root, bin_data, samp["output"])
            times = [float(t) for t in times_t]
            if not times:
                continue
            # Re-zero start time if slightly offset
            t0 = times[0]
            if abs(t0) > 1e-6:
                times = [t - t0 for t in times]

            if path == "rotation":
                quats = [
                    (float(vals_t[i]), float(vals_t[i + 1]), float(vals_t[i + 2]), float(vals_t[i + 3]))
                    for i in range(0, len(vals_t), 4)
                ]
                quats = ensure_hemisphere(quats)
                flat_vals = [c for q in quats for c in q]
            else:
                flat_vals = [float(v) for v in vals_t]

            channels_out.append({
                "node_name": node_name,
                "path": path,
                "times": times,
                "values": flat_vals,
                "interpolation": samp.get("interpolation", "LINEAR"),
            })

        clips.append({
            "name": clip_name,
            "channels": channels_out,
            "extras": anim.get("extras") or {},
        })
    return clips


def build_canonical_pack_glb(
    mannequin_glb_path: str,
    clips: List[Dict[str, Any]],
    out_glb_path: str,
    verify_loop_tol: float = 0.005,
) -> Dict[str, Any]:
    """
    Combines the skinned mesh & materials from `mannequin_glb_path` onto the exact canonical
    29-node hierarchy (`RigRoot`, 21 `DEFORMING_BONES`, 6 `PROP_NODES`, `MannequinMesh`) with
    frozen IBMs and packs all `clips` cleanly into `out_glb_path`.
    """
    m_root, m_bin = load_glb(mannequin_glb_path)
    m_nodes = m_root["nodes"]
    m_node_names = [n.get("name", "") for n in m_nodes]

    # Map mannequin skin joint indices -> canonical 0..20 indices
    if not m_root.get("skins"):
        raise ValueError(f"Mannequin {mannequin_glb_path} has no skin")
    m_skin = m_root["skins"][0]
    m_joint_names = [m_node_names[ni] for ni in m_skin["joints"]]
    if set(m_joint_names) != set(DEFORMING_BONES) or len(m_joint_names) != 21:
        raise ValueError(f"Mannequin skin joint mismatch: {m_joint_names}")
    joint_remap = [DEFORMING_BONES.index(name) for name in m_joint_names]

    # Verify mannequin IBMs match canonical frozen A-pose IBMs within 1e-4
    m_ibms, _, _, _ = read_accessor(m_root, m_bin, m_skin["inverseBindMatrices"])
    canon_ibms = canonical_ibms_flat()
    max_ibm_diff = 0.0
    for old_j, jname in enumerate(m_joint_names):
        new_j = DEFORMING_BONES.index(jname)
        for k in range(16):
            diff = abs(float(m_ibms[old_j * 16 + k]) - canon_ibms[new_j * 16 + k])
            if diff > max_ibm_diff:
                max_ibm_diff = diff
    if max_ibm_diff > 1e-4:
        raise ValueError(f"Mannequin IBM drift {max_ibm_diff:.6f} exceeds 1e-4 contract")

    bb = BinBuilder()

    # Copy & sanitize materials (enforce metallicFactor == 0.0)
    materials_out: List[Dict[str, Any]] = []
    for mat in m_root.get("materials", []):
        m_copy = json.loads(json.dumps(mat))
        pbr = m_copy.setdefault("pbrMetallicRoughness", {})
        pbr["metallicFactor"] = 0.0
        materials_out.append(m_copy)

    # Copy skinned mesh primitives with remapped JOINTS_0 indices
    if not m_root.get("meshes"):
        raise ValueError(f"Mannequin {mannequin_glb_path} has no mesh")
    # Pick the skinned mesh (ignore Blender helper meshes like Icosphere if present)
    mesh_src = None
    for n in m_nodes:
        if "mesh" in n and "skin" in n:
            mesh_src = m_root["meshes"][n["mesh"]]
            break
    if mesh_src is None:
        mesh_src = m_root["meshes"][0]

    prims_out: List[Dict[str, Any]] = []
    for prim in mesh_src["primitives"]:
        attrs_out: Dict[str, int] = {}
        for attr_name, acc_idx in prim["attributes"].items():
            vals, n_comps, comp_type, acc_type = read_accessor(m_root, m_bin, acc_idx)
            if attr_name == "JOINTS_0":
                remapped = [joint_remap[int(j)] for j in vals]
                raw = struct.pack(f"<{len(remapped)}B", *remapped)
                attrs_out[attr_name] = bb.add_raw(raw, len(remapped) // 4, 5121, "VEC4", target=34962)
            elif attr_name == "WEIGHTS_0":
                # Normalize 4-weights to float32 summing to 1.0
                acc_meta = m_root["accessors"][acc_idx]
                scale = 1.0
                if acc_meta.get("normalized"):
                    if comp_type == 5121:
                        scale = 1.0 / 255.0
                    elif comp_type == 5123:
                        scale = 1.0 / 65535.0
                w_floats: List[float] = []
                for i in range(0, len(vals), 4):
                    w0, w1, w2, w3 = (float(vals[i + k]) * scale for k in range(4))
                    s = w0 + w1 + w2 + w3
                    if s > 1e-6:
                        w_floats.extend((w0 / s, w1 / s, w2 / s, w3 / s))
                    else:
                        w_floats.extend((1.0, 0.0, 0.0, 0.0))
                attrs_out[attr_name] = bb.add_floats(w_floats, "VEC4", target=34962)
            elif attr_name == "POSITION":
                attrs_out[attr_name] = bb.add_floats([float(v) for v in vals], "VEC3", target=34962, include_minmax=True)
            elif attr_name == "NORMAL":
                attrs_out[attr_name] = bb.add_floats([float(v) for v in vals], "VEC3", target=34962)
            elif attr_name.startswith("TEXCOORD_"):
                attrs_out[attr_name] = bb.add_floats([float(v) for v in vals], acc_type, target=34962)

        prim_dict: Dict[str, Any] = {"attributes": attrs_out}
        if "indices" in prim:
            idx_vals, _, _, _ = read_accessor(m_root, m_bin, prim["indices"])
            max_idx = max(idx_vals) if idx_vals else 0
            if max_idx <= 65535:
                raw_i = struct.pack(f"<{len(idx_vals)}H", *idx_vals)
                prim_dict["indices"] = bb.add_raw(raw_i, len(idx_vals), 5123, "SCALAR", target=34963)
            else:
                raw_i = struct.pack(f"<{len(idx_vals)}I", *idx_vals)
                prim_dict["indices"] = bb.add_raw(raw_i, len(idx_vals), 5125, "SCALAR", target=34963)
        if "material" in prim:
            prim_dict["material"] = prim["material"]
        if "mode" in prim:
            prim_dict["mode"] = prim["mode"]
        prims_out.append(prim_dict)

    ibm_acc_idx = bb.add_floats(canon_ibms, "MAT4")

    # Pack animations
    anims_out: List[Dict[str, Any]] = []
    max_loop_gap = 0.0
    for clip in clips:
        gap = measure_clip_loop_gap(clip["channels"])
        if gap > max_loop_gap:
            max_loop_gap = gap
        if verify_loop_tol > 0 and gap > verify_loop_tol:
            raise ValueError(f"Clip '{clip['name']}' loop gap {gap*1000:.2f}mm exceeds {verify_loop_tol*1000:.1f}mm")

        time_cache: Dict[Tuple[float, ...], int] = {}
        samplers_out: List[Dict[str, Any]] = []
        channels_out: List[Dict[str, Any]] = []

        for ch in clip["channels"]:
            t_key = tuple(round(t, 5) for t in ch["times"])
            if t_key not in time_cache:
                time_cache[t_key] = bb.add_floats(ch["times"], "SCALAR", include_minmax=True)
            in_acc = time_cache[t_key]
            out_type = "VEC3" if ch["path"] == "translation" else "VEC4"
            out_acc = bb.add_floats(ch["values"], out_type)
            samp_idx = len(samplers_out)
            samplers_out.append({
                "input": in_acc,
                "interpolation": ch.get("interpolation", "LINEAR"),
                "output": out_acc,
            })
            channels_out.append({
                "sampler": samp_idx,
                "target": {
                    "node": CANONICAL_INDEX[ch["node_name"]],
                    "path": ch["path"],
                },
            })

        anim_entry: Dict[str, Any] = {
            "name": clip["name"],
            "channels": channels_out,
            "samplers": samplers_out,
        }
        if clip.get("extras"):
            anim_entry["extras"] = clip["extras"]
        anims_out.append(anim_entry)

    out_root: Dict[str, Any] = {
        "asset": {"version": "2.0", "generator": "WODGen Canonical glTF Packer"},
        "scene": 0,
        "scenes": [{"name": "Scene", "nodes": [0]}],
        "nodes": build_canonical_nodes(mesh_idx=0, skin_idx=0),
        "meshes": [{"name": "Mannequin", "primitives": prims_out}],
        "skins": [{
            "name": "MannequinSkin",
            "inverseBindMatrices": ibm_acc_idx,
            "joints": [CANONICAL_INDEX[b] for b in DEFORMING_BONES],
            "skeleton": CANONICAL_INDEX["Hips"],
        }],
        "materials": materials_out,
        "accessors": bb.accessors,
        "bufferViews": bb.buffer_views,
        "buffers": [{"byteLength": len(bb.buf)}],
    }
    if anims_out:
        out_root["animations"] = anims_out

    save_glb(out_glb_path, out_root, bytes(bb.buf))
    return {
        "clips": len(anims_out),
        "max_ibm_diff": max_ibm_diff,
        "max_loop_gap_mm": max_loop_gap * 1000.0,
        "bytes": len(bb.buf),
    }
