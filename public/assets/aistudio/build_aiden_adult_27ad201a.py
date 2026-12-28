"""Adult Aiden as a binary glTF (GLB) file.
Skeleton: 23 core bones + 30 finger bones (53 joints).
Anatomy layer: pectorals, deltoids, biceps, triceps, forearm muscles, six-pack abdominals,
obliques, lats, erector spinae, glutes, quadriceps, hamstrings, calves, tibialis.
Clothing layer (names start with 'Clothing_'): fitted t-shirt, short sleeves, trousers, shoes.
Automatic weights: each vertex follows up to 4 nearby bones, so muscles bend with the joints.
Animations: Breathe, Wave, Flex, Blink, Smile.
Run:  python build_aiden_adult.py      (needs Python 3 and numpy)
It writes aiden_adult_muscular.glb next to this script."""
import math, json, os, struct
import numpy as np

def v3(x, y, z): return np.array([x, y, z], float)
def nz(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else np.array([0.0, 1.0, 0.0])

class PartBuilder:
    def __init__(self):
        self.pos, self.nrm, self.idx = [], [], []
    def _vertex(self, p, n):
        self.pos.append(p); self.nrm.append(n)
    def tube(self, a, b, ra, rb, segments=12):
        axis = nz(b - a)
        helper = v3(0, 1, 0) if abs(axis[1]) < 0.9 else v3(1, 0, 0)
        u = nz(np.cross(axis, helper)); w = np.cross(axis, u)
        base = len(self.pos)
        for end in (0, 1):
            center = a if end == 0 else b
            r = ra if end == 0 else rb
            for s in range(segments):
                t = 2 * math.pi * s / segments
                d = u * math.cos(t) + w * math.sin(t)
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
                th = 2 * math.pi * j / segments
                nx = math.sin(phi) * math.cos(th); ny = math.cos(phi); nzz = math.sin(phi) * math.sin(th)
                self._vertex(c + v3(rx * nx, ry * ny, rz * nzz), nz(v3(nx / rx, ny / ry, nzz / rz)))
        for i in range(rings):
            for j in range(segments):
                n = (j + 1) % segments
                a = base + i * segments + j; b = base + i * segments + n
                c2 = base + (i + 1) * segments + j; d = base + (i + 1) * segments + n
                self.idx += [(a, c2, b), (b, c2, d)]

# ---------------- skeleton: 23 core bones + 30 finger bones ----------------
bones = []   # (name, parent_name, rest position)
def B(name, parent, rest): bones.append((name, parent, v3(*rest)))
B("Hips", None, (0, 0.98, 0))
B("Spine1", "Hips", (0, 1.06, 0)); B("Spine2", "Spine1", (0, 1.16, 0))
B("Spine3", "Spine2", (0, 1.26, 0)); B("Spine4", "Spine3", (0, 1.34, 0))
B("Neck", "Spine4", (0, 1.40, 0)); B("Head", "Neck", (0, 1.50, 0))
FINGERS = ["Thumb", "Index", "Middle", "Ring", "Pinky"]
BASE_Z = {"Thumb": 0.036, "Index": 0.018, "Middle": 0.0, "Ring": -0.016, "Pinky": -0.030}
SEG_LEN = {"Thumb": [0.030, 0.026, 0.022]}
finger_chain = {}
for s, side in ((1, "Left"), (-1, "Right")):
    B(f"{side}Clavicle", "Spine4", (0.06 * s, 1.36, 0))
    B(f"{side}Arm", f"{side}Clavicle", (0.20 * s, 1.34, 0))
    B(f"{side}ForeArm", f"{side}Arm", (0.31 * s, 1.10, 0))
    B(f"{side}Hand", f"{side}ForeArm", (0.35 * s, 0.90, 0))
    hand = v3(0.35 * s, 0.90, 0)
    for fg in FINGERS:
        d = nz(v3(0.9 * s, -0.4, 0.3)) if fg == "Thumb" else nz(v3(0.5 * s, -1.0, 0.0))
        L = SEG_LEN.get(fg, [0.034, 0.030, 0.026])
        p0 = hand + v3(0.014 * s, -0.005, BASE_Z[fg])
        p1 = p0 + d * L[0]; p2 = p1 + d * L[1]; p3 = p2 + d * L[2]
        finger_chain[(side, fg)] = [p0, p1, p2, p3]
        B(f"{side}{fg}1", f"{side}Hand", p0)
        B(f"{side}{fg}2", f"{side}{fg}1", p1)
        B(f"{side}{fg}3", f"{side}{fg}2", p2)
    B(f"{side}UpLeg", "Hips", (0.10 * s, 0.95, 0))
    B(f"{side}Leg", f"{side}UpLeg", (0.10 * s, 0.52, 0))
    B(f"{side}Foot", f"{side}Leg", (0.10 * s, 0.10, 0))
    B(f"{side}Toe", f"{side}Foot", (0.10 * s, 0.02, 0.10))
names = [b[0] for b in bones]
J = {n: i for i, n in enumerate(names)}
parents = [(-1 if b[1] is None else J[b[1]]) for b in bones]
rests = [b[2] for b in bones]
assert len(names) == 53, len(names)

# Bone segments used for automatic weights: each joint owns the bone from itself to its first child,
# or from its parent to itself when it has no children.
children = {j: [k for k, p in enumerate(parents) if p == j] for j in range(len(names))}
segments = []
for j in range(len(names)):
    if children[j]:
        segments.append((j, rests[j], rests[children[j][0]]))
    elif parents[j] >= 0:
        segments.append((j, rests[parents[j]], rests[j]))

def auto_weights(points, top=4):
    P = np.asarray(points, float)
    d2 = np.empty((len(P), len(segments)))
    for k, (_, a, b) in enumerate(segments):
        ab = b - a; L2 = max(float(ab @ ab), 1e-12)
        t = np.clip(((P - a) @ ab) / L2, 0.0, 1.0)
        proj = a + t[:, None] * ab
        d2[:, k] = np.sum((P - proj) ** 2, axis=1)
    w = 1.0 / (d2 + 1e-4)
    order = np.argsort(-w, axis=1)[:, :top]
    wt = np.take_along_axis(w, order, axis=1)
    wt = wt / wt.sum(axis=1, keepdims=True)
    joints = np.array([[segments[k][0] for k in row] for row in order], np.uint16)
    return joints, wt.astype(np.float32)

# ---------------- body geometry (world coordinates) ----------------
parts = []   # (material, group, PartBuilder); group: 'anatomy' | 'clothing' | 'face'
def add(mat, group, fn):
    pb = PartBuilder(); fn(pb); parts.append((mat, group, pb))

# torso and core anatomy
add("muscle", "anatomy", lambda b: b.ellipsoid(v3(0, 1.26, 0.02), 0.17, 0.14, 0.12))         # rib cage
add("muscle", "anatomy", lambda b: b.ellipsoid(v3(0, 1.08, 0.02), 0.15, 0.10, 0.11))         # abdomen base
add("muscle", "anatomy", lambda b: b.ellipsoid(v3(0, 0.96, 0.0), 0.165, 0.10, 0.13))         # pelvis
for s in (1, -1):
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.09 * s, 1.27, 0.09), 0.10, 0.08, 0.05))   # pectoralis major
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.12 * s, 1.08, 0.04), 0.035, 0.07, 0.06))  # external oblique
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.13 * s, 1.18, -0.02), 0.05, 0.10, 0.06))  # latissimus
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.085 * s, 0.92, -0.10), 0.10, 0.10, 0.11)) # gluteus
    add("muscle", "anatomy", lambda b, s=s: b.tube(v3(0.05 * s, 1.00, -0.09), v3(0.05 * s, 1.36, -0.09), 0.035, 0.03))  # erector spinae
for col in (-0.035, 0.035):                                                                   # six-pack: 2 columns x 3 rows
    for y in (1.03, 1.09, 1.15):
        add("muscle", "anatomy", lambda b, c=col, yy=y: b.ellipsoid(v3(c, yy, 0.13), 0.03, 0.028, 0.02, rings=6, segments=10))
add("muscle", "anatomy", lambda b: b.ellipsoid(v3(0, 1.36, -0.02), 0.16, 0.05, 0.08))        # trapezius
add("skin", "anatomy", lambda b: b.ellipsoid(v3(0, 1.22, 0.02), 0.01, 0.01, 0.01))           # placeholder point (tiny)
parts.pop()

for s in (1, -1):
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.21 * s, 1.33, 0.0), 0.075, 0.085, 0.07))   # deltoid
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.25 * s, 1.22, 0.035), 0.05, 0.085, 0.05))  # biceps
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.26 * s, 1.20, -0.035), 0.045, 0.09, 0.045))  # triceps
    add("skin", "anatomy", lambda b, s=s: b.tube(v3(0.20 * s, 1.34, 0), v3(0.31 * s, 1.10, 0), 0.05, 0.04))  # upper arm skin
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.33 * s, 1.00, 0.02), 0.04, 0.09, 0.04))  # forearm flexors
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.33 * s, 1.00, -0.03), 0.035, 0.085, 0.035))  # forearm extensors
    add("skin", "anatomy", lambda b, s=s: b.tube(v3(0.31 * s, 1.10, 0), v3(0.35 * s, 0.90, 0), 0.04, 0.03))  # forearm skin
    add("skin", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.36 * s, 0.88, 0), 0.045, 0.045, 0.028))           # palm
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.76, 0.05), 0.07, 0.15, 0.07))    # quadriceps
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.78, -0.05), 0.065, 0.14, 0.065)) # hamstrings
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.36, -0.03), 0.05, 0.10, 0.05))   # calf
    add("muscle", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.36, 0.04), 0.03, 0.09, 0.03))    # tibialis
    add("skin", "anatomy", lambda b, s=s: b.tube(v3(0.10 * s, 0.95, 0), v3(0.10 * s, 0.52, 0), 0.085, 0.06))  # thigh skin
    add("skin", "anatomy", lambda b, s=s: b.tube(v3(0.10 * s, 0.52, 0), v3(0.10 * s, 0.10, 0), 0.06, 0.045))  # shin skin
    add("skin", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.05, 0.05), 0.06, 0.045, 0.09))         # foot skin
    add("skin", "anatomy", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.03, 0.15), 0.03, 0.02, 0.03, rings=5, segments=8))  # toes

    # clothing: fitted short sleeves, trousers, shoes
    add("shirt", "clothing", lambda b, s=s: b.tube(v3(0.20 * s, 1.34, 0), v3(0.265 * s, 1.18, 0), 0.105, 0.10))
    add("pants", "clothing", lambda b, s=s: b.tube(v3(0.10 * s, 0.95, 0), v3(0.10 * s, 0.52, 0), 0.105, 0.085))
    add("pants", "clothing", lambda b, s=s: b.tube(v3(0.10 * s, 0.52, 0), v3(0.10 * s, 0.13, 0), 0.085, 0.07))
    add("shoe", "clothing", lambda b, s=s: b.ellipsoid(v3(0.10 * s, 0.05, 0.04), 0.075, 0.06, 0.125))
add("shirt", "clothing", lambda b: b.ellipsoid(v3(0, 1.17, 0.02), 0.19, 0.22, 0.155))           # fitted t-shirt body
add("pants", "clothing", lambda b: b.ellipsoid(v3(0, 0.96, 0.0), 0.175, 0.10, 0.14))            # waistband

# hair: short red curls on the head
def curl(pb, c, n, steps=8, turns=1.15, radius=0.016, height=0.014, tube_r=0.0085):
    helper = v3(0, 1, 0) if abs(n[1]) < 0.9 else v3(1, 0, 0)
    u = nz(np.cross(n, helper)); w = np.cross(n, u)
    pts = [c + n * (height * t) + u * (radius * math.cos(2 * math.pi * turns * t)) + w * (radius * math.sin(2 * math.pi * turns * t))
           for t in [k / steps for k in range(steps + 1)]]
    for a, b in zip(pts[:-1], pts[1:]): pb.tube(a, b, tube_r, tube_r, segments=8)
def hair(pb, c, rx, ry, rz, n=40):
    golden = math.pi * (3 - math.sqrt(5)); made = 0
    for k in range(n * 3):
        t = (k + 0.5) / (n * 3); phi = math.acos(1 - t * 0.9); th = k * golden
        s, co = math.sin(phi), math.cos(phi)
        surf = c + v3(rx * s * math.cos(th), ry * co, rz * s * math.sin(th))
        nrm = nz(v3(s * math.cos(th) / rx, co / ry, s * math.sin(th) / rz))
        if nrm[2] > 0.45 and nrm[1] < 0.4: continue
        curl(pb, surf + nrm * 0.004, nrm); made += 1
        if made >= n: break
HEAD_LOCAL = v3(0, 0.11, 0)                                       # skull centre relative to the Head bone
HR = rests[J["Head"]]
add("skin", "face", lambda b: b.ellipsoid(HR + HEAD_LOCAL, 0.105, 0.115, 0.10, rings=12, segments=18))
add("skin", "face", lambda b: b.ellipsoid(HR + v3(0, 0.04, 0.105), 0.012, 0.02, 0.012, rings=6, segments=8))  # nose
for s in (1, -1):
    add("skin", "face", lambda b, s=s: b.ellipsoid(HR + v3(0.10 * s, 0.09, 0), 0.02, 0.03, 0.014))           # ears
hp = PartBuilder(); hair(hp, HR + HEAD_LOCAL + v3(0, 0.005, 0), 0.105, 0.115, 0.10)
parts.append(("hair", "face", hp))

# eyes and smile: rigid nodes under the Head bone (blink = eye scale, smile = mouth rotation)
EYE_LOCAL = {"EyeLeft": v3(0.04, 0.12, 0.09), "EyeRight": v3(-0.04, 0.12, 0.09)}
MOUTH_LOCAL = v3(0, 0.02, 0.10)
rigid = []   # (node name, local translation, [(material, PartBuilder relative to node)])
def eye_parts():
    sc = PartBuilder(); sc.ellipsoid(v3(0, 0, 0), 0.017, 0.017, 0.017, rings=8, segments=12)
    ir = PartBuilder(); ir.ellipsoid(v3(0, 0, 0.014), 0.011, 0.011, 0.004, rings=5, segments=10)
    pu = PartBuilder(); pu.ellipsoid(v3(0, 0, 0.017), 0.005, 0.005, 0.003, rings=4, segments=6)
    hl = PartBuilder(); hl.ellipsoid(v3(0.004, 0.004, 0.019), 0.002, 0.002, 0.002, rings=3, segments=5)
    return [("white", sc), ("iris", ir), ("pupil", pu), ("white", hl)]
for nm, t in EYE_LOCAL.items(): rigid.append((nm, t, eye_parts()))
for sgn, nm in ((1, "MouthPlusX"), (-1, "MouthMinusX")):
    pb = PartBuilder(); pts = [v3(sgn * 0.02 * k / 6, 0, 0) for k in range(7)]
    for a, c in zip(pts[:-1], pts[1:]): pb.tube(a, c, 0.0025, 0.0025, segments=6)
    rigid.append((nm, MOUTH_LOCAL, [("mouth", pb)]))

MAT = {"skin": [0.85, 0.66, 0.52, 1], "muscle": [0.66, 0.24, 0.22, 1], "shirt": [0.16, 0.22, 0.36, 1],
       "pants": [0.20, 0.20, 0.24, 1], "shoe": [0.08, 0.08, 0.09, 1], "hair": [0.62, 0.16, 0.12, 1],
       "white": [0.97, 0.96, 0.94, 1], "iris": [0.25, 0.42, 0.62, 1], "pupil": [0.05, 0.05, 0.06, 1],
       "mouth": [0.45, 0.12, 0.12, 1]}
MAT_NAMES = list(MAT)

# ---------------- export ----------------
def quat(axis, deg):
    h = math.radians(deg) / 2; s = math.sin(h)
    return {"x": [s, 0, 0, math.cos(h)], "y": [0, s, 0, math.cos(h)], "z": [0, 0, s, math.cos(h)]}[axis]

def build_nodes():
    nodes = []
    for i, n in enumerate(names):
        local = rests[i] - (rests[parents[i]] if parents[i] >= 0 else v3(0, 0, 0))
        nodes.append({"name": n, "translation": [float(x) for x in local], "children": []})
    for i, p in enumerate(parents):
        if p >= 0: nodes[p]["children"].append(i)
    rig_index = {}
    for nm, t, _ in rigid:
        nodes.append({"name": nm, "translation": [float(x) for x in t], "children": []})
        rig_index[nm] = len(nodes) - 1; nodes[J["Head"]]["children"].append(rig_index[nm])
    return nodes, rig_index

def export(path, anims, rig_index, nodes):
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
    def add_prim(pb, mat, weighted, name):
        pos = np.array(pb.pos, np.float32); nrm = np.array(pb.nrm, np.float32)
        tris = [(a, c, b) for (a, b, c) in pb.idx]              # reversed: faces point outward
        idx = np.array(tris, np.uint16).reshape(-1)
        attrs = {}
        pv = view(pos.tobytes(), 34962); nv = view(nrm.tobytes(), 34962); iv = view(idx.tobytes(), 34963)
        acc.extend([{"bufferView": pv, "componentType": 5126, "count": len(pos), "type": "VEC3",
                     "min": pos.min(axis=0).tolist(), "max": pos.max(axis=0).tolist()},
                    {"bufferView": nv, "componentType": 5126, "count": len(nrm), "type": "VEC3"}])
        attrs["POSITION"] = len(acc) - 2; attrs["NORMAL"] = len(acc) - 1
        if weighted:
            jo, wt = auto_weights(pos)
            jv = view(jo.tobytes(), 34962); wv = view(wt.tobytes(), 34962)
            acc.extend([{"bufferView": jv, "componentType": 5123, "count": len(pos), "type": "VEC4"},
                        {"bufferView": wv, "componentType": 5126, "count": len(pos), "type": "VEC4"}])
            attrs["JOINTS_0"] = len(acc) - 2; attrs["WEIGHTS_0"] = len(acc) - 1
        acc.append({"bufferView": iv, "componentType": 5123, "count": int(idx.size), "type": "SCALAR"})
        gmeshes.append({"name": name, "primitives": [{"attributes": attrs, "indices": len(acc) - 1,
                                                       "material": mat_index[mat]}]})
        return len(gmeshes) - 1
    counter = {"anatomy": 0, "clothing": 0, "face": 0}
    for mat, group, pb in parts:
        counter[group] += 1
        label = {"anatomy": "Anatomy", "clothing": "Clothing", "face": "Face"}[group]
        k = add_prim(pb, mat, True, f"{label}_{mat}_{counter[group]}")
        nodes.append({"name": f"{label}_{mat}_{counter[group]}", "mesh": k, "skin": 0, "children": []})
        root["children"].append(len(nodes) - 1)
    for nm, t, plist in rigid:
        for mat, pb in plist:
            k = add_prim(pb, mat, False, f"{nm}_{mat}")
            nodes.append({"name": f"{nm}_{mat}", "mesh": k, "children": []})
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
            channels.append({"sampler": len(samplers) - 1, "target": {"node": node, "path": path_name}})
        anims_out.append({"name": an["name"], "channels": channels, "samplers": samplers})
    gltf = {"asset": {"version": "2.0", "generator": "EchoTalk adult Aiden, muscular"}, "scene": 0,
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
    return len(out)

def make_anims(rig_index):
    breathe = {"name": "Breathe", "channels": [(J["Spine2"], "rotation", [0.0, 1.0, 2.0],
               [quat("x", 0), quat("x", 2), quat("x", 0)])]}
    wave = {"name": "Wave", "channels": [(J["RightForeArm"] if "RightForeArm" in J else J["RightArm"], "rotation",
            [0.0, 0.4, 0.8, 1.2, 1.6], [quat("z", a) for a in (0, 20, -20, 20, 0)])]}
    flex = {"name": "Flex", "channels": []}
    for side in ("Left", "Right"):
        flex["channels"].append((J[f"{side}ForeArm"], "rotation", [0.0, 1.0, 2.5], [quat("z", 0), quat("z", 55), quat("z", 55)]))
    blink = {"name": "Blink", "channels": []}
    for nm in ("EyeLeft", "EyeRight"):
        blink["channels"].append((rig_index[nm], "scale", [0.0, 0.08, 0.16, 3.0],
                                  [[1, 1, 1], [1, 0.12, 1], [1, 1, 1], [1, 1, 1]]))
    smile = {"name": "Smile", "channels": []}
    for nm, sg in (("MouthPlusX", 1), ("MouthMinusX", -1)):
        smile["channels"].append((rig_index[nm], "rotation", [0.0, 0.45, 1.8, 2.4],
                                  [quat("z", 0), quat("z", sg * 25), quat("z", sg * 25), quat("z", 0)]))
    return [breathe, wave, flex, blink, smile]

if __name__ == "__main__":
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "aiden_adult_muscular.glb")
    nodes, rig_index = build_nodes()
    size = export(out, make_anims(rig_index), rig_index, nodes)
    print("joints:", len(names), "| muscle/skin parts:", sum(1 for p in parts if p[1] == "anatomy"),
          "| clothing parts:", sum(1 for p in parts if p[1] == "clothing"), "| face parts:", sum(1 for p in parts if p[1] == "face"))
    print("wrote", out, size, "bytes")
