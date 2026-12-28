"""Builds the stylised kid Aiden as a binary glTF (GLB) file with a 50-joint skeleton, five fingers per hand, skinned mesh, blink, smile, wave and finger animations.
Run:  python build_aiden_kid.py      (needs Python 3 and numpy)
It writes aiden_kid_stylized_body_head.glb next to this script."""
# Line-by-line port of HeadlessBody.kt (same bones, same parts, same triangle order).
import math
import numpy as np

def v3(x, y, z): return np.array([x, y, z], dtype=np.float64)

def normalized(v):
    l = np.linalg.norm(v)
    return np.array([0.0, 1.0, 0.0]) if l < 1e-6 else v / l

class PartBuilder:
    def __init__(self):
        self.pos, self.nrm, self.idx = [], [], []
    def _vertex(self, p, n):
        self.pos.append(p); self.nrm.append(n)
    def tube(self, a, b, ra, rb, segments=12):
        axis = normalized(b - a)
        helper = v3(0, 1, 0) if abs(axis[1]) < 0.9 else v3(1, 0, 0)
        u = normalized(np.cross(axis, helper))
        v = np.cross(axis, u)
        base = len(self.pos)
        for end in (0, 1):
            center = a if end == 0 else b
            r = ra if end == 0 else rb
            for s in range(segments):
                t = 2 * math.pi * s / segments
                d = u * math.cos(t) + v * math.sin(t)
                self._vertex(center + d * r, d)
        for s in range(segments):
            n = (s + 1) % segments
            a0, a1 = base + s, base + n
            b0, b1 = base + segments + s, base + segments + n
            self.idx += [(a0, b0, a1), (a1, b0, b1)]
    def ellipsoid(self, c, rx, ry, rz, rings=8, segments=12):
        base = len(self.pos)
        for i in range(rings + 1):
            phi = math.pi * i / rings
            for j in range(segments):
                theta = 2 * math.pi * j / segments
                nx = math.sin(phi) * math.cos(theta)
                ny = math.cos(phi)
                nz = math.sin(phi) * math.sin(theta)
                self._vertex(c + v3(rx * nx, ry * ny, rz * nz),
                             normalized(v3(nx / rx, ny / ry, nz / rz)))
        for i in range(rings):
            for j in range(segments):
                n = (j + 1) % segments
                a = base + i * segments + j
                b = base + i * segments + n
                c2 = base + (i + 1) * segments + j
                d = base + (i + 1) * segments + n
                self.idx += [(a, c2, b), (b, c2, d)]

def build():
    names, parents, rests = [], [], []
    def bone(name, parent, rest):
        names.append(name)
        parents.append(-1 if parent is None else names.index(parent))
        rests.append(rest)
    bone("Hips", None, v3(0, 1.00, 0))
    bone("Spine", "Hips", v3(0, 1.15, 0))
    bone("Spine1", "Spine", v3(0, 1.30, 0))
    bone("Spine2", "Spine1", v3(0, 1.42, 0))
    bone("Neck", "Spine2", v3(0, 1.55, 0))
    bone("Head", "Neck", v3(0, 1.68, 0))
    for sign in (1.0, -1.0):
        side = "Left" if sign > 0 else "Right"
        bone(side + "Shoulder", "Spine2", v3(0.18 * sign, 1.45, 0))
        bone(side + "Arm", side + "Shoulder", v3(0.22 * sign, 1.45, 0))
        bone(side + "ForeArm", side + "Arm", v3(0.40 * sign, 1.20, 0))
        bone(side + "Hand", side + "ForeArm", v3(0.46 * sign, 0.92, 0))
        bone(side + "UpLeg", "Hips", v3(0.10 * sign, 1.00, 0))
        bone(side + "Leg", side + "UpLeg", v3(0.10 * sign, 0.55, 0))
        bone(side + "Foot", side + "Leg", v3(0.10 * sign, 0.08, 0))

    parts = []  # (bone_name, PartBuilder)
    def part(bone_name, fn):
        pb = PartBuilder(); fn(pb); parts.append((bone_name, pb))

    part("Hips", lambda b: b.ellipsoid(v3(0, 1.00, 0), 0.17, 0.13, 0.12))
    part("Spine", lambda b: b.tube(v3(0, 1.00, 0), v3(0, 1.36, 0), 0.16, 0.15))
    part("Spine2", lambda b: b.ellipsoid(v3(0, 1.36, 0), 0.18, 0.16, 0.13))
    part("Neck", lambda b: b.tube(v3(0, 1.42, 0), v3(0, 1.56, 0), 0.07, 0.06))
    for sign in (1.0, -1.0):
        side = "Left" if sign > 0 else "Right"
        s = sign
        part(side + "Shoulder", lambda b, s=s: b.ellipsoid(v3(0.18 * s, 1.45, 0), 0.07, 0.07, 0.07))
        def arm(b, s=s):
            b.ellipsoid(v3(0.22 * s, 1.45, 0), 0.06, 0.06, 0.06)
            b.tube(v3(0.22 * s, 1.45, 0), v3(0.40 * s, 1.20, 0), 0.06, 0.05)
        part(side + "Arm", arm)
        def fore(b, s=s):
            b.ellipsoid(v3(0.40 * s, 1.20, 0), 0.05, 0.05, 0.05)
            b.tube(v3(0.40 * s, 1.20, 0), v3(0.46 * s, 0.92, 0), 0.05, 0.035)
        part(side + "ForeArm", fore)
        part(side + "Hand", lambda b, s=s: b.ellipsoid(v3(0.47 * s, 0.88, 0), 0.05, 0.07, 0.035))
        def upleg(b, s=s):
            b.ellipsoid(v3(0.10 * s, 1.00, 0), 0.10, 0.10, 0.10)
            b.tube(v3(0.10 * s, 1.00, 0), v3(0.10 * s, 0.55, 0), 0.10, 0.07)
        part(side + "UpLeg", upleg)
        def leg(b, s=s):
            b.ellipsoid(v3(0.10 * s, 0.55, 0), 0.07, 0.07, 0.07)
            b.tube(v3(0.10 * s, 0.55, 0), v3(0.10 * s, 0.08, 0), 0.07, 0.045)
        part(side + "Leg", leg)
        part(side + "Foot", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.05, 0.05), 0.07, 0.05, 0.13))
    return names, parents, rests, parts


import math, json, struct
import numpy as np

def nz(v):
    n = np.linalg.norm(v); return v / n if n > 1e-9 else np.array([0.0, 1.0, 0.0])

# ---------------- skeleton: 20 core bones + 30 finger bones ----------------
bones = []   # (name, parent_name, rest)
def B(name, parent, rest): bones.append((name, parent, np.array(rest, float)))
B("Hips", None, (0, 0.40, 0)); B("Spine", "Hips", (0, 0.50, 0)); B("Spine1", "Spine", (0, 0.58, 0))
B("Spine2", "Spine1", (0, 0.66, 0)); B("Neck", "Spine2", (0, 0.74, 0)); B("Head", "Neck", (0, 0.80, 0))
FINGERS = ["Thumb", "Index", "Middle", "Ring", "Pinky"]
BASE_Z = {"Thumb": 0.034, "Index": 0.018, "Middle": 0.0, "Ring": -0.016, "Pinky": -0.030}
SEG = {"Thumb": [0.026, 0.022, 0.018]}
finger_chain = {}   # (side, finger) -> [p0, p1, p2, p3]
for s, side in ((1, "Left"), (-1, "Right")):
    B(f"{side}Shoulder", "Spine2", (0.08 * s, 0.68, 0)); B(f"{side}Arm", f"{side}Shoulder", (0.14 * s, 0.66, 0))
    B(f"{side}ForeArm", f"{side}Arm", (0.22 * s, 0.55, 0)); B(f"{side}Hand", f"{side}ForeArm", (0.27 * s, 0.46, 0))
    hand = np.array([0.27 * s, 0.46, 0.0])
    for fg in FINGERS:
        d = nz(np.array([0.9 * s, -0.4, 0.3])) if fg == "Thumb" else nz(np.array([0.5 * s, -1.0, 0.0]))
        L = SEG.get(fg, [0.030, 0.026, 0.022])
        p0 = hand + np.array([0.012 * s, -0.005, BASE_Z[fg]])
        p1 = p0 + d * L[0]; p2 = p1 + d * L[1]; p3 = p2 + d * L[2]
        finger_chain[(side, fg)] = [p0, p1, p2, p3]
        B(f"{side}{fg}1", f"{side}Hand", p0)
        B(f"{side}{fg}2", f"{side}{fg}1", p1)
        B(f"{side}{fg}3", f"{side}{fg}2", p2)
    B(f"{side}UpLeg", "Hips", (0.07 * s, 0.40, 0)); B(f"{side}Leg", f"{side}UpLeg", (0.07 * s, 0.24, 0))
    B(f"{side}Foot", f"{side}Leg", (0.07 * s, 0.07, 0))
names = [b[0] for b in bones]
parents = [(-1 if b[1] is None else names.index(b[1])) for b in bones]
rests = [b[2] for b in bones]
J = {n: i for i, n in enumerate(names)}
assert len(names) == 50, len(names)

# ---------------- skinned body (world coordinates, weight 1 to one joint) ----------------
skinned = []   # (joint_index, material, PartBuilder)
def part(joint, mat, fn):
    pb = PartBuilder(); fn(pb); skinned.append((J[joint] if isinstance(joint, str) else joint, mat, pb))

part("Hips", "pants", lambda b: b.ellipsoid(v3(0, 0.40, 0), 0.15, 0.10, 0.12))
part("Spine1", "shirt", lambda b: b.ellipsoid(v3(0, 0.56, 0), 0.15, 0.12, 0.11))
part("Spine2", "shirt", lambda b: b.ellipsoid(v3(0, 0.66, 0), 0.17, 0.14, 0.13))
part("Neck", "skin", lambda b: b.tube(v3(0, 0.74, 0), v3(0, 0.84, 0), 0.06, 0.055))
for s, side in ((1, "Left"), (-1, "Right")):
    part(f"{side}Shoulder", "shirt", lambda b, s=s: b.ellipsoid(v3(0.08 * s, 0.68, 0), 0.06, 0.06, 0.06))
    part(f"{side}Arm", "shirt", lambda b, s=s: b.tube(v3(0.14 * s, 0.66, 0), v3(0.22 * s, 0.55, 0), 0.05, 0.042))
    part(f"{side}ForeArm", "skin", lambda b, s=s: b.tube(v3(0.22 * s, 0.55, 0), v3(0.27 * s, 0.46, 0), 0.042, 0.034))
    part(f"{side}Hand", "skin", lambda b, s=s: b.ellipsoid(v3(0.28 * s, 0.455, 0), 0.045, 0.04, 0.03))
    for fg in FINGERS:
        p = finger_chain[(side, fg)]
        for k, (a, c) in enumerate(((p[0], p[1]), (p[1], p[2]), (p[2], p[3]))):
            part(f"{side}{fg}{k + 1}", "skin", lambda b, a=a, c=c: b.tube(a, c, 0.012 - 0.001 * k, 0.011 - 0.001 * k, segments=8))
        part(f"{side}{fg}3", "skin", lambda b, t=p[3]: b.ellipsoid(t, 0.0095, 0.0095, 0.0095, rings=5, segments=8))
    part(f"{side}UpLeg", "pants", lambda b, s=s: b.tube(v3(0.07 * s, 0.40, 0), v3(0.07 * s, 0.24, 0), 0.075, 0.06))
    part(f"{side}Leg", "pants", lambda b, s=s: b.tube(v3(0.07 * s, 0.24, 0), v3(0.07 * s, 0.09, 0), 0.06, 0.048))
    part(f"{side}Foot", "shoe", lambda b, s=s: b.ellipsoid(v3(0.07 * s, 0.05, 0.035), 0.06, 0.045, 0.095))

# Big Pixar-style head, skinned to the Head joint. Head-local origin = Head bone rest.
HR = rests[J["Head"]]
def H(x, y, z): return HR + np.array([x, y, z])
part("Head", "skin", lambda b: b.ellipsoid(H(0, 0.16, 0), 0.22, 0.20, 0.20, rings=12, segments=18))
part("Head", "skin", lambda b: b.ellipsoid(H(-0.12, 0.06, 0.12), 0.07, 0.07, 0.07))
part("Head", "skin", lambda b: b.ellipsoid(H(0.12, 0.06, 0.12), 0.07, 0.07, 0.07))
part("Head", "skin", lambda b: b.ellipsoid(H(0, 0.12, 0.205), 0.02, 0.028, 0.02, rings=6, segments=10))
part("Head", "skin", lambda b: b.ellipsoid(H(-0.22, 0.14, 0), 0.04, 0.05, 0.025))
part("Head", "skin", lambda b: b.ellipsoid(H(0.22, 0.14, 0), 0.04, 0.05, 0.025))

def curl(pb, c, n, steps=8, turns=1.15, radius=0.024, height=0.02, tube_r=0.012):
    helper = v3(0, 1, 0) if abs(n[1]) < 0.9 else v3(1, 0, 0)
    u = nz(np.cross(n, helper)); w = np.cross(n, u)
    pts = [c + n * (height * t) + u * (radius * math.cos(2 * math.pi * turns * t)) + w * (radius * math.sin(2 * math.pi * turns * t))
           for t in [s / steps for s in range(steps + 1)]]
    for a, b in zip(pts[:-1], pts[1:]): pb.tube(a, b, tube_r, tube_r, segments=8)

def hair(pb, c, rx, ry, rz, n=42):
    golden = math.pi * (3 - math.sqrt(5)); made = 0
    for k in range(n * 3):
        t = (k + 0.5) / (n * 3); phi = math.acos(1 - t * 0.9); th = k * golden
        s, co = math.sin(phi), math.cos(phi)
        surf = c + v3(rx * s * math.cos(th), ry * co, rz * s * math.sin(th))
        nrm = nz(v3(s * math.cos(th) / rx, co / ry, s * math.sin(th) / rz))
        if nrm[2] > 0.45 and nrm[1] < 0.4: continue
        curl(pb, surf + nrm * 0.005, nrm); made += 1
        if made >= n: break
hb = PartBuilder(); hair(hb, H(0, 0.16, 0), 0.22, 0.20, 0.20)
skinned.append((J["Head"], "hair", hb))

# ---------------- rigid eyes and smile (children of Head; blink = eye scale, smile = mouth rotation) ----------------
EYE_LOCAL = {"EyeLeft": (0.085, 0.16, 0.17), "EyeRight": (-0.085, 0.16, 0.17)}
MOUTH_LOCAL = {"MouthPlusX": (0.0, 0.06, 0.20), "MouthMinusX": (0.0, 0.06, 0.20)}
rigid = []   # (name, parent_joint, translation_local, [(mat, PartBuilder relative to node)])
def eye_parts():
    sc = PartBuilder(); sc.ellipsoid(v3(0, 0, 0), 0.055, 0.055, 0.055, rings=10, segments=14)
    ir = PartBuilder(); ir.ellipsoid(v3(0, 0, 0.050), 0.034, 0.034, 0.010, rings=6, segments=12)
    pu = PartBuilder(); pu.ellipsoid(v3(0, 0, 0.058), 0.015, 0.015, 0.007, rings=4, segments=8)
    hl = PartBuilder(); hl.ellipsoid(v3(0.013, 0.013, 0.062), 0.007, 0.007, 0.006, rings=4, segments=6)
    return [("white", sc), ("iris", ir), ("pupil", pu), ("white", hl)]
for nm, t in EYE_LOCAL.items(): rigid.append((nm, J["Head"], np.array(t), eye_parts()))
for nm, t in MOUTH_LOCAL.items():
    pb = PartBuilder(); sgn = 1 if nm.endswith("PlusX") else -1
    pts = [v3(sgn * 0.05 * s / 6, 0, 0) for s in range(7)]
    for a, c in zip(pts[:-1], pts[1:]): pb.tube(a, c, 0.005, 0.005, segments=8)
    rigid.append((nm, J["Head"], np.array(t), [("mouth", pb)]))

MAT = {"shirt": [0.30, 0.56, 0.95, 1], "pants": [0.25, 0.45, 0.80, 1], "shoe": [0.20, 0.20, 0.22, 1],
       "skin": [0.97, 0.80, 0.66, 1], "hair": [0.72, 0.20, 0.16, 1], "white": [0.98, 0.97, 0.95, 1],
       "iris": [0.28, 0.45, 0.70, 1], "pupil": [0.05, 0.05, 0.06, 1], "mouth": [0.55, 0.14, 0.14, 1]}
MAT_NAMES = list(MAT)

# ---------------- export ----------------
def quat_z(deg):
    h = math.radians(deg) / 2; return [0.0, 0.0, math.sin(h), math.cos(h)]

def build_nodes():
    nodes = []
    for i, n in enumerate(names):
        local = rests[i] - (rests[parents[i]] if parents[i] >= 0 else np.zeros(3))
        nodes.append({"name": n, "translation": [float(x) for x in local], "children": []})
    for i, p in enumerate(parents):
        if p >= 0: nodes[p]["children"].append(i)
    rig_index = {}
    for nm, parent, t, _ in rigid:
        nodes.append({"name": nm, "translation": [float(x) for x in t], "children": []})
        rig_index[nm] = len(nodes) - 1; nodes[parent]["children"].append(rig_index[nm])
    return nodes, rig_index

def export(path, anims):
    nodes, rig_index = build_nodes()
    root = {"name": "Figure", "children": [J["Hips"]]}
    nodes.append(root); R = len(nodes) - 1
    buf = bytearray(); views, acc, gmeshes = [], [], []
    def view(data, target=None):
        while len(buf) % 4: buf.append(0)
        off = len(buf); buf.extend(data)
        d = {"buffer": 0, "byteOffset": off, "byteLength": len(data)}
        if target: d["target"] = target
        views.append(d); return len(views) - 1
    mat_index = {m: i for i, m in enumerate(MAT_NAMES)}
    ibm = []
    for r in rests:
        ibm += [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, -float(r[0]), -float(r[1]), -float(r[2]), 1]
    acc.append({"bufferView": view(np.array(ibm, np.float32).tobytes()), "componentType": 5126,
                "count": len(rests), "type": "MAT4"})
    skin = {"joints": list(range(len(names))), "skeleton": J["Hips"], "inverseBindMatrices": len(acc) - 1}
    def add_mesh_prim(pb, mat, joint=None):
        pos = np.array([np.array(p) for p in pb.pos], np.float32)
        nrm = np.array(pb.nrm, np.float32)
        tris = [(a, c, b) for (a, b, c) in pb.idx]
        idx = np.array(tris, np.uint16).reshape(-1)
        pv = view(pos.tobytes(), 34962); nv = view(nrm.tobytes(), 34962); iv = view(idx.tobytes(), 34963)
        acc.extend([{"bufferView": pv, "componentType": 5126, "count": len(pos), "type": "VEC3",
                     "min": pos.min(axis=0).tolist(), "max": pos.max(axis=0).tolist()},
                    {"bufferView": nv, "componentType": 5126, "count": len(nrm), "type": "VEC3"}])
        attrs = {"POSITION": len(acc) - 2, "NORMAL": len(acc) - 1}
        if joint is not None:
            jo = np.zeros((len(pos), 4), np.uint16); jo[:, 0] = joint
            wt = np.zeros((len(pos), 4), np.float32); wt[:, 0] = 1.0
            jv = view(jo.tobytes(), 34962); wv = view(wt.tobytes(), 34962)
            acc.extend([{"bufferView": jv, "componentType": 5123, "count": len(pos), "type": "VEC4"},
                        {"bufferView": wv, "componentType": 5126, "count": len(pos), "type": "VEC4"}])
            attrs["JOINTS_0"] = len(acc) - 2; attrs["WEIGHTS_0"] = len(acc) - 1
        acc.append({"bufferView": iv, "componentType": 5123, "count": int(idx.size), "type": "SCALAR"})
        gmeshes.append({"name": f"{mat}_{len(gmeshes)}", "primitives": [
            {"attributes": attrs, "indices": len(acc) - 1, "material": mat_index[mat]}]})
        return len(gmeshes) - 1
    for joint, mat, pb in skinned:
        k = add_mesh_prim(pb, mat, joint)
        nodes.append({"name": f"skin_{mat}_{k}", "mesh": k, "skin": 0, "children": []})
        root["children"].append(len(nodes) - 1)
    for nm, parent, t, plist in rigid:
        for mat, pb in plist:
            k = add_mesh_prim(pb, mat)
            nodes.append({"name": f"{nm}_{mat}_{k}", "mesh": k, "children": []})
            nodes[rig_index[nm]]["children"].append(len(nodes) - 1)
    anims_out = []
    for an in anims:
        samplers, channels = [], []
        for node, path_name, times, vals in an["channels"]:
            t = np.array(times, np.float32); v = np.array(vals, np.float32)
            acc.append({"bufferView": view(t.tobytes()), "componentType": 5126, "count": len(t), "type": "SCALAR",
                        "min": [float(t.min())], "max": [float(t.max())]})
            ti = len(acc) - 1
            acc.append({"bufferView": view(v.tobytes()), "componentType": 5126, "count": len(v),
                        "type": "VEC3" if v.shape[1] == 3 else "VEC4"})
            samplers.append({"input": ti, "output": len(acc) - 1, "interpolation": "LINEAR"})
            channels.append({"sampler": len(samplers) - 1,
                             "target": {"node": node if isinstance(node, int) else node, "path": path_name}})
        anims_out.append({"name": an["name"], "channels": channels, "samplers": samplers})
    gltf = {"asset": {"version": "2.0", "generator": "EchoTalk Aiden kid, stylised"}, "scene": 0,
            "scenes": [{"nodes": [R]}], "nodes": nodes, "meshes": gmeshes, "skins": [skin],
            "materials": [{"name": m, "pbrMetallicRoughness": {"baseColorFactor": MAT[m],
                           "metallicFactor": 0.0, "roughnessFactor": 0.7}} for m in MAT_NAMES],
            "accessors": acc, "bufferViews": views, "buffers": [{"byteLength": len(buf)}]}
    if anims_out: gltf["animations"] = anims_out
    js = json.dumps(gltf, separators=(",", ":")).encode()
    while len(js) % 4: js += b" "
    while len(buf) % 4: buf.append(0)
    out = (b"glTF" + struct.pack("<II", 2, 12 + 8 + len(js) + 8 + len(buf))
           + struct.pack("<I", len(js)) + b"JSON" + js + struct.pack("<I", len(buf)) + b"BIN\x00" + bytes(buf))
    open(path, "wb").write(out)
    return len(out), rig_index

def rig_anims(rig_index):
    blink_t = [0.0, 0.08, 0.16, 3.0]
    blink = {"name": "Blink", "channels": []}
    for nm in ("EyeLeft", "EyeRight"):
        blink["channels"].append((rig_index[nm], "scale", blink_t,
            [[1, 1, 1], [1, 0.12, 1], [1, 1, 1], [1, 1, 1]]))
    smile_t = [0.0, 0.45, 1.8, 2.4]
    smile = {"name": "Smile", "channels": []}
    for nm, sg in (("MouthPlusX", 1), ("MouthMinusX", -1)):
        smile["channels"].append((rig_index[nm], "rotation", smile_t,
            [quat_z(0), quat_z(sg * 25), quat_z(sg * 25), quat_z(0)]))
    wave_t = [0.0, 0.4, 0.8, 1.2, 1.6]
    wave = {"name": "Wave", "channels": [(J["RightForeArm"], "rotation", wave_t,
            [quat_z(a) for a in (0, 20, -20, 20, 0)])]}
    fingers_t = [0.0, 0.6, 1.2]
    fingers = {"name": "Fingers", "channels": []}
    for fg in FINGERS:
        for k in (1, 2, 3):
            fingers["channels"].append((J[f"Right{fg}{k}"], "rotation", fingers_t,
                [quat_z(0), quat_z(35), quat_z(0)]))
    return [blink, smile, wave, fingers]

if __name__ == "__main__":
    import os
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "aiden_kid_stylized_body_head.glb")
    _, rig_index = build_nodes()
    size, _ = export(out, rig_anims(rig_index))
    print("bones:", len(names), "| skinned parts:", len(skinned), "| rigid parts:", len(rigid))
    print("wrote", out, size, "bytes")
