#!/usr/bin/env python3
"""
export_ruby_glb.py — Zero-dependency glTF 2.0 / binary GLB generator for EchoTalk's
Ruby companion character (`app/src/main/assets/Ruby_Companion.glb`).

Generates:
  - Simplified 24-bone body skeleton (NO finger, toe, wrist, or UpperChest bones)
  - 7 facial control bones + 6 soft plush fawn/animal ear bones (NOT pointy elf ears)
  - 65 curly hair bones (Ruby_Hair_Root, Scalp_Base, 21 3-bone curl chains incl. 9 back groups)
  - Full sculpted chibi body, adult charcoal/grey tunic, white cuff on right arm, boots
  - Soft plush horizontal warm-brown fawn ears w/ golden-tan concave inner fur
  - 120 sculpted 360-degree crimson corkscrew curls (crown, front fringe, sides, full back)
  - 6 embedded PNG PBR textures & materials matching RubySpec.Palette
  - 8 facial morph targets (Blink, SmileOpen, BrowRaise, BrowFrown, Squint, MouthO, MouthTalk, Blush)
  - 29 named glTF skeletal animation clips covering all RubyAnimState & spec actions

Usage:
  python3 app/tools/ruby/export_ruby_glb.py --out app/src/main/assets/Ruby_Companion.glb
"""
import argparse
import base64
import json
import math
import os
import struct
import zlib

# ==============================================================================
# 1. CANONICAL SKELETON DEFINITION (Y-up right-handed glTF 2.0 meters, ~1.00m tall)
# ==============================================================================
BONES = [
    # Simplified body skeleton (zero finger, toe, wrist, or UpperChest bones)
    ("RUBY_ROOT", None, (0.0, 0.0, 0.0)),
    ("CHARACTER_ROOT", "RUBY_ROOT", (0.0, 0.04, 0.0)),
    ("PELVIS", "CHARACTER_ROOT", (0.0, 0.24, 0.0)),
    ("SPINE_01", "PELVIS", (0.0, 0.31, 0.0)),
    ("SPINE_02", "SPINE_01", (0.0, 0.39, 0.0)),
    ("CHEST", "SPINE_02", (0.0, 0.47, 0.0)),
    ("NECK", "CHEST", (0.0, 0.55, 0.01)),
    ("HEAD", "NECK", (0.0, 0.61, 0.02)),
    ("LEFT_LEG", "PELVIS", (-0.082, 0.22, 0.01)),
    ("LEFT_KNEE", "LEFT_LEG", (-0.082, 0.13, 0.01)),
    ("LEFT_FOOT", "LEFT_KNEE", (-0.082, 0.05, 0.02)),
    ("RIGHT_LEG", "PELVIS", (0.082, 0.22, 0.01)),
    ("RIGHT_KNEE", "RIGHT_LEG", (0.082, 0.13, 0.01)),
    ("RIGHT_FOOT", "RIGHT_KNEE", (0.082, 0.05, 0.02)),
    ("LEFT_SHOULDER", "CHARACTER_ROOT", (-0.10, 0.49, 0.01)),
    ("LEFT_UPPER_ARM", "LEFT_SHOULDER", (-0.16, 0.48, 0.02)),
    ("LEFT_ELBOW", "LEFT_UPPER_ARM", (-0.19, 0.41, 0.06)),
    ("LEFT_FOREARM", "LEFT_ELBOW", (-0.18, 0.36, 0.11)),
    ("LEFT_HAND", "LEFT_FOREARM", (-0.16, 0.34, 0.15)),
    ("RIGHT_SHOULDER", "CHARACTER_ROOT", (0.10, 0.49, 0.01)),
    ("RIGHT_UPPER_ARM", "RIGHT_SHOULDER", (0.16, 0.49, 0.02)),
    ("RIGHT_ELBOW", "RIGHT_UPPER_ARM", (0.20, 0.44, 0.08)),
    ("RIGHT_FOREARM", "RIGHT_ELBOW", (0.18, 0.41, 0.14)),
    ("RIGHT_HAND", "RIGHT_FOREARM", (0.15, 0.40, 0.19)),
    # Facial bones under HEAD
    ("Jaw", "HEAD", (0.0, 0.65, 0.15)),
    ("EyeLeft", "HEAD", (-0.086, 0.742, 0.175)),
    ("EyelidLeft", "EyeLeft", (-0.086, 0.772, 0.186)),
    ("EyeRight", "HEAD", (0.086, 0.742, 0.175)),
    ("EyelidRight", "EyeRight", (0.086, 0.772, 0.186)),
    ("EyebrowLeft", "HEAD", (-0.088, 0.815, 0.188)),
    ("EyebrowRight", "HEAD", (0.088, 0.815, 0.188)),
    # 3-segment soft plush horizontal fawn/animal ears (NOT pointy elf ears)
    ("LeftEarRoot", "HEAD", (-0.195, 0.805, 0.01)),
    ("LeftEarMiddle", "LeftEarRoot", (-0.285, 0.822, 0.01)),
    ("LeftEarTip", "LeftEarMiddle", (-0.375, 0.838, 0.015)),
    ("RightEarRoot", "HEAD", (0.195, 0.805, 0.01)),
    ("RightEarMiddle", "RightEarRoot", (0.285, 0.822, 0.01)),
    ("RightEarTip", "RightEarMiddle", (0.375, 0.838, 0.015)),
    # Hair rig root & scalp
    ("Ruby_Hair_Root", "HEAD", (0.0, 0.88, 0.01)),
    ("Scalp_Base", "Ruby_Hair_Root", (0.0, 0.90, 0.01)),
]

HAIR_GROUPS = [
    ("Crown_Left_Curls", (-0.15, 0.95, 0.02), 0.18),
    ("Crown_Center_Curls", (0.00, 0.97, 0.02), 0.16),
    ("Crown_Right_Curls", (0.15, 0.95, 0.02), 0.18),
    ("Fringe_Left", (-0.10, 0.90, 0.17), 0.15),
    ("Fringe_Center", (0.00, 0.91, 0.19), 0.15),
    ("Fringe_Right", (0.10, 0.90, 0.17), 0.15),
    ("Left_Front_Curls", (-0.23, 0.82, 0.09), 0.28),
    ("Left_Middle_Curls", (-0.26, 0.78, -0.02), 0.34),
    ("Left_Lower_Curls", (-0.25, 0.66, -0.06), 0.36),
    ("Right_Front_Curls", (0.23, 0.82, 0.09), 0.28),
    ("Right_Middle_Curls", (0.26, 0.78, -0.02), 0.34),
    ("Right_Lower_Curls", (0.25, 0.66, -0.06), 0.36),
    # Complete 9 back hair groups for full 360-degree sculpted rear curls
    ("Back_Upper_Left_Curls", (-0.17, 0.88, -0.16), 0.28),
    ("Back_Upper_Center_Curls", (0.00, 0.90, -0.19), 0.28),
    ("Back_Upper_Right_Curls", (0.17, 0.88, -0.16), 0.28),
    ("Back_Middle_Left_Curls", (-0.19, 0.69, -0.19), 0.30),
    ("Back_Middle_Center_Curls", (0.00, 0.70, -0.22), 0.30),
    ("Back_Middle_Right_Curls", (0.19, 0.69, -0.19), 0.30),
    ("Back_Lower_Left_Curls", (-0.18, 0.48, -0.18), 0.28),
    ("Back_Lower_Center_Curls", (0.00, 0.46, -0.20), 0.28),
    ("Back_Lower_Right_Curls", (0.18, 0.48, -0.18), 0.28),
]

for grp_name, (gx, gy, gz), glen in HAIR_GROUPS:
    seg = glen / 3.0
    BONES.append((f"{grp_name}_Root", "Ruby_Hair_Root", (gx, gy, gz)))
    BONES.append((f"{grp_name}_Mid", f"{grp_name}_Root", (gx, gy - seg, gz)))
    BONES.append((f"{grp_name}_Tip", f"{grp_name}_Mid", (gx, gy - 2.0 * seg, gz)))

BONE_INDEX = {name: idx for idx, (name, _, _) in enumerate(BONES)}
BONE_WORLD_POS = {name: pos for name, _, pos in BONES}

SHAPE_KEYS = ["Blink", "SmileOpen", "BrowRaise", "BrowFrown", "Squint", "MouthO", "MouthTalk", "Blush"]
FORBIDDEN_TOKENS = ("finger", "thumb", "index", "pinky", "toe", "wrist", "upperchest")


# ==============================================================================
# 2. PROCEDURAL PNG TEXTURE ENCODER (ZERO EXTERNAL LIBRARIES)
# ==============================================================================
def encode_png_rgba(width, height, pixel_fn):
    raw = bytearray()
    for y in range(height):
        raw.append(0)  # filter type 0
        v = y / max(1, height - 1)
        for x in range(width):
            u = x / max(1, width - 1)
            r, g, b, a = pixel_fn(u, v)
            raw.extend((
                max(0, min(255, int(r))),
                max(0, min(255, int(g))),
                max(0, min(255, int(b))),
                max(0, min(255, int(a))),
            ))

    def chunk(tag, data):
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=6)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def tex_hair(u, v):
    # Exact sampled reference palette: #C83737 primary, #E36A67 glossy crescent highlight, #581924 deep shadow
    strand = 0.5 + 0.5 * math.sin(u * math.pi * 16.0 + 0.6 * math.sin(v * math.pi * 4.0))
    micro = 0.5 + 0.5 * math.sin(u * math.pi * 42.0)
    # Iconic upper curved specular brush stroke seen across Ruby's reference curls
    sheen_arc = 0.25 + 0.05 * math.sin(u * math.pi * 4.0)
    sheen = math.exp(-((v - sheen_arc) ** 2) / 0.0055) * (0.45 + 0.55 * strand)
    sheen2 = math.exp(-((v - 0.56) ** 2) / 0.010) * (0.28 + 0.42 * strand)
    bottom_shade = min(1.0, max(0.0, (v - 0.52) / 0.48))
    crevice = (1.0 - strand) * 0.22 + (1.0 - micro) * 0.06
    r = 200 * (1.0 - 0.48 * bottom_shade - crevice * 0.45) + 46 * sheen + 20 * sheen2
    g = 55 * (1.0 - 0.54 * bottom_shade - crevice * 0.55) + 78 * sheen + 26 * sheen2
    b = 55 * (1.0 - 0.42 * bottom_shade - crevice * 0.40) + 72 * sheen + 24 * sheen2
    return (r, g, b, 255)


def tex_skin(u, v):
    # Exact sampled reference warm cream-peach #F2DFD9 with ultra-soft rosy blush bounce
    warmth = math.sin(v * math.pi) * 0.5
    lower = max(0.0, (v - 0.72) / 0.28)
    return (242 + warmth * 4 - lower * 10, 223 + warmth * 2 - lower * 14, 217 - lower * 12, 255)


def tex_fawn_ear(u, v):
    # Exact sampled reference plush fawn ear:
    # u < 0.48: concave inner golden-tan fur (#CA9970 -> #DCBC97 center -> #A8764B edge)
    # u >= 0.48: outer warm chestnut brown (#754E2F -> #966941 -> #4A2B18 rim)
    fuzz = 0.5 + 0.5 * math.sin(u * math.pi * 24.0 + v * 9.0)
    if u < 0.48:
        t = abs(v - 0.5) * 2.0
        r = 216 - 46 * t + 6 * fuzz
        g = 172 - 52 * t + 5 * fuzz
        b = 128 - 48 * t + 4 * fuzz
        return (r, g, b, 255)
    t = abs(v - 0.5) * 2.0
    rim = max(0.0, (t - 0.68) / 0.32)
    return (148 - 40 * t - 26 * rim + 4 * fuzz, 102 - 30 * t - 22 * rim + 3 * fuzz, 64 - 22 * t - 16 * rim + 2 * fuzz, 255)


def tex_eye(u, v):
    # Crisp 256x256 anime eye mirroring Ruby's exact reference sparkle & silver-grey iris layout
    dx = (u - 0.5) * 2.0
    dy = (v - 0.5) * 2.0
    d = math.hypot(dx, dy)
    # Clean pure sclera rim so zero skin/hair bleeds on 3D eye domes
    if d > 0.88:
        return (245, 243, 242, 255)
    # Thick outer iris ring (matches hand-inked dark ring in reference)
    if d > 0.78:
        return (18, 14, 16, 255)
    # Upper-left big oval catchlight
    if math.hypot((dx + 0.25) / 0.28, (dy + 0.30) / 0.22) < 1.0:
        return (255, 255, 255, 255)
    # Upper-right 4-point star sparkle
    sx, sy = dx - 0.30, dy + 0.28
    if (abs(sx) * 2.6 + abs(sy) * 0.75 < 0.20) or (abs(sy) * 2.6 + abs(sx) * 0.75 < 0.20):
        return (255, 255, 255, 255)
    # Lower-right luminous sparkle glint
    if math.hypot((dx - 0.32) / 0.16, (dy - 0.26) / 0.12) < 1.0:
        return (255, 255, 255, 255)
    # Tiny crisp pinpoints mid-left and mid-right
    if math.hypot(dx + 0.28, dy - 0.08) < 0.055 or math.hypot(dx - 0.34, dy - 0.04) < 0.048:
        return (255, 255, 255, 255)
    # Upper dark indigo-charcoal crescent & centered pupil
    if d < 0.30:
        return (18, 16, 18, 255)
    if dy < 0.06 and math.hypot(dx, dy - 0.28) > 0.42:
        return (22, 18, 20, 255)
    # Luminous soft silver-grey lower iris arc matching reference glow
    t = min(1.0, max(0.0, (dy - 0.02) / 0.72))
    val = 112 + t * 92
    return (val, val, val + 2, 255)


def load_reference_eye_png():
    """Renders Ruby's crisp symmetrical 256x256 reference-matched iris texture."""
    return encode_png_rgba(256, 256, tex_eye)


def tex_outfit(u, v):
    # Exact sampled reference outfit:
    # v < 0.35: Charcoal upper tunic #232426 with soft fold shading
    # 0.35 <= v < 0.65: Grey banded skirt #4E504F with 3 soft folds
    # 0.65 <= v < 0.82: Crisp white sleeve cuff #F8F6F5 -> #DCD8D6
    # v >= 0.82: Deep ink boots & bottoms #060404
    weave = 0.5 + 0.5 * math.sin(u * math.pi * 32.0) * math.sin(v * math.pi * 24.0)
    if v < 0.35:
        grad = v / 0.35
        return (40 - 10 * grad + weave * 3, 41 - 10 * grad + weave * 3, 44 - 10 * grad + weave * 3, 255)
    if v < 0.65:
        band = 0.5 + 0.5 * math.sin(((v - 0.35) / 0.30) * math.pi * 6.0)
        return (68 + band * 26 + weave * 3, 70 + band * 26 + weave * 3, 70 + band * 24 + weave * 3, 255)
    if v < 0.82:
        t = (v - 0.65) / 0.17
        return (250 - 24 * t, 248 - 26 * t, 246 - 26 * t, 255)
    return (8, 5, 5, 255)


def tex_face_accents(u, v):
    # u < 0.5: Feathered radial soft peach-coral cheek blush (#E68179 -> #F3D6CB halo)
    # u >= 0.5: Ink lashes/brows/nose (#080404) or mouth interior (#6E2A2A) + coral tongue (#E8837B)
    if u < 0.5:
        dx = (u - 0.25) / 0.22
        dy = (v - 0.50) / 0.44
        r2 = dx * dx + dy * dy
        alpha = max(0.0, math.exp(-r2 * 2.5) * 198.0 * (1.0 - min(1.0, r2 * 0.62)))
        return (234, 134, 126, int(alpha))
    if v < 0.30:
        return (8, 4, 4, 255)  # Crisp hand-inked lash / brow / nose dot #080404
    if v > 0.58:
        return (232, 131, 123, 255)  # Coral tongue #E8837B
    return (110, 42, 42, 255)  # Deep mouth interior


# ==============================================================================
# 3. SKINNED MESH & MORPH-TARGET BUILDER
# ==============================================================================
class SkinnedPrimitiveBuilder:
    def __init__(self, material_idx):
        self.material_idx = material_idx
        self.positions = []
        self.normals = []
        self.uvs = []
        self.joints = []
        self.weights = []
        self.indices = []
        self.morph_deltas = [[] for _ in SHAPE_KEYS]

    def add_vertex(self, pos, normal, uv, bone_weights, deltas=None):
        idx = len(self.positions)
        nx, ny, nz = normal
        nlen = math.hypot(nx, ny, nz) or 1.0
        self.positions.append((float(pos[0]), float(pos[1]), float(pos[2])))
        self.normals.append((nx / nlen, ny / nlen, nz / nlen))
        self.uvs.append((float(uv[0]), float(uv[1])))

        bw = [(BONE_INDEX[b], float(w)) for b, w in bone_weights if w > 1e-5]
        bw.sort(key=lambda item: -item[1])
        bw = bw[:4]
        while len(bw) < 4:
            bw.append((0, 0.0))
        total = sum(w for _, w in bw) or 1.0
        self.joints.append(tuple(j for j, _ in bw))
        self.weights.append(tuple(w / total for _, w in bw))

        for k_i, k_name in enumerate(SHAPE_KEYS):
            d = (0.0, 0.0, 0.0)
            if deltas and k_name in deltas:
                d = deltas[k_name]
            self.morph_deltas[k_i].append((float(d[0]), float(d[1]), float(d[2])))
        return idx

    def add_tri(self, a, b, c):
        self.indices.extend((a, b, c))

    def add_quad(self, a, b, c, d):
        self.indices.extend((a, b, c, a, c, d))


def add_ellipsoid(builder, center, radii, u_segs, v_segs, weight_fn, uv_fn=None, delta_fn=None, invert=False):
    cx, cy, cz = center
    rx, ry, rz = radii
    grid = []
    for iv in range(v_segs + 1):
        vf = iv / v_segs
        theta = vf * math.pi  # 0 (top +Y) -> pi (bottom -Y)
        st, ct = math.sin(theta), math.cos(theta)
        row = []
        for iu in range(u_segs + 1):
            uf = iu / u_segs
            phi = uf * 2.0 * math.pi
            sp, cp = math.sin(phi), math.cos(phi)
            nx = st * sp
            ny = ct
            nz = st * cp
            x = cx + rx * nx
            y = cy + ry * ny
            z = cz + rz * nz
            uv = uv_fn(uf, vf, nx, ny, nz) if uv_fn else (uf, vf)
            bw = weight_fn(x, y, z, uf, vf)
            deltas = delta_fn(x, y, z, uf, vf) if delta_fn else None
            n = (-nx / rx, -ny / ry, -nz / rz) if invert else (nx / rx, ny / ry, nz / rz)
            row.append(builder.add_vertex((x, y, z), n, uv, bw, deltas))
        grid.append(row)
    for iv in range(v_segs):
        for iu in range(u_segs):
            a = grid[iv][iu]
            b = grid[iv + 1][iu]
            c = grid[iv + 1][iu + 1]
            d = grid[iv][iu + 1]
            if invert:
                builder.add_quad(a, d, c, b)
            else:
                builder.add_quad(a, b, c, d)


def add_corkscrew_curl(builder, group_name, origin, length, coil_r, tube_r, turns=2.6, axial_segs=18, rad_segs=10, sweep=(0.0, 0.0)):
    """Builds one sculpted tapering corkscrew curl tube skinned smoothly across Group Root->Mid->Tip."""
    ox, oy, oz = origin
    sx, sz = sweep
    rb, mb, tb = f"{group_name}_Root", f"{group_name}_Mid", f"{group_name}_Tip"
    centers = []
    for ia in range(axial_segs + 1):
        t = ia / axial_segs
        ang = t * turns * 2.0 * math.pi
        r_spiral = coil_r * (1.0 - 0.35 * t)
        px = ox + sx * t + math.cos(ang) * r_spiral
        py = oy - t * length
        pz = oz + sz * t + math.sin(ang) * r_spiral
        centers.append((px, py, pz, t))

    rings = []
    for ia, (px, py, pz, t) in enumerate(centers):
        if ia < axial_segs:
            nx_p, ny_p, nz_p, _ = centers[ia + 1]
            tx, ty, tz = nx_p - px, ny_p - py, nz_p - pz
        else:
            px0, py0, pz0, _ = centers[ia - 1]
            tx, ty, tz = px - px0, py - py0, pz - pz0
        tlen = math.hypot(tx, ty, tz) or 1.0
        tx, ty, tz = tx / tlen, ty / tlen, tz / tlen
        ref = (0.0, 0.0, 1.0) if abs(tz) < 0.85 else (1.0, 0.0, 0.0)
        # bx = normalize(cross(T, ref))
        bx = ty * ref[2] - tz * ref[1]
        by = tz * ref[0] - tx * ref[2]
        bz = tx * ref[1] - ty * ref[0]
        blen = math.hypot(bx, by, bz) or 1.0
        bx, by, bz = bx / blen, by / blen, bz / blen
        ux = by * tz - bz * ty
        uy = bz * tx - bx * tz
        uz = bx * ty - by * tx

        local_r = tube_r * (0.45 + 0.72 * math.sin(min(1.0, t * 0.92 + 0.08) * math.pi))
        if t < 0.45:
            wt = t / 0.45
            bw = [(rb, 1.0 - wt), (mb, wt)]
        else:
            wt = (t - 0.45) / 0.55
            bw = [(mb, 1.0 - wt), (tb, wt)]

        ring = []
        for ir in range(rad_segs + 1):
            ang = (ir / rad_segs) * 2.0 * math.pi
            ca, sa = math.cos(ang), math.sin(ang)
            nx = bx * ca + ux * sa
            ny = by * ca + uy * sa
            nz = bz * ca + uz * sa
            vx = px + nx * local_r
            vy = py + ny * local_r
            vz = pz + nz * local_r
            ring.append(builder.add_vertex((vx, vy, vz), (nx, ny, nz), (ir / rad_segs, t), bw))
        rings.append(ring)

    for ia in range(axial_segs):
        for ir in range(rad_segs):
            a = rings[ia][ir]
            b = rings[ia + 1][ir]
            c = rings[ia + 1][ir + 1]
            d = rings[ia][ir + 1]
            builder.add_quad(a, b, c, d)

    # Smooth closed caps at start & tip so mesh is watertight
    cap_s = builder.add_vertex((centers[0][0], centers[0][1], centers[0][2]), (0, 1, 0), (0.5, 0.0), [(rb, 1.0)])
    cap_e = builder.add_vertex((centers[-1][0], centers[-1][1], centers[-1][2]), (0, -1, 0), (0.5, 1.0), [(tb, 1.0)])
    for ir in range(rad_segs):
        builder.add_tri(cap_s, rings[0][ir + 1], rings[0][ir])
        builder.add_tri(cap_e, rings[-1][ir], rings[-1][ir + 1])


def add_plush_fawn_ear(builder, is_right):
    """Builds Ruby's soft plush horizontal fawn/animal ear (rounded tip, concave inner golden-tan
    hollow, soft fluffy lower tuft — NEVER pointy elf ears) skinned to LeftEar* / RightEar*."""
    sign = 1.0 if is_right else -1.0
    side = "Right" if is_right else "Left"
    rb, mb, tb = f"{side}EarRoot", f"{side}EarMiddle", f"{side}EarTip"
    u_segs, v_segs = 32, 20
    grid = []
    for iv in range(v_segs + 1):
        vf = iv / v_segs
        phi = vf * 2.0 * math.pi  # wraps around ear cross-section: 0/2pi=front(+Z), pi=back(-Z)
        sp, cp = math.sin(phi), math.cos(phi)  # sp>0 = upper/lower edge; cp>0 = front inner (+Z)
        row = []
        for iu in range(u_segs + 1):
            t = iu / u_segs  # 0 at root near head -> 1 at rounded outer tip
            # Height & width envelope: broad rounded base + lower fluff tuft + blunt softly rounded tip
            tip_cap = math.sqrt(max(0.02, 1.0 - max(0.0, (t - 0.55) / 0.45) ** 2))
            half_h = (0.072 * (1.0 - 0.48 * t) + 0.016 * math.exp(-((t - 0.22) ** 2) / 0.02)) * tip_cap
            half_thick = 0.026 * (1.0 - 0.42 * t) * tip_cap
            hollow_z = -0.016 * math.exp(-((t - 0.46) ** 2) / 0.09) if cp > 0.0 and abs(sp) < 0.78 else 0.0

            x = sign * (0.185 + t * 0.225)
            y = 0.800 + t * 0.044 + sp * half_h - (0.014 * max(0.0, -sp) * (1.0 - t))
            z = 0.010 + cp * half_thick + hollow_z

            nx = sign * (t - 0.5) * 0.25
            ny = sp
            nz = cp
            # UV partitions front concave face (u<0.45 -> golden-tan) vs rim/back (u>=0.52 -> warm brown)
            in_inner = cp > 0.22 and 0.14 < t < 0.86 and abs(sp) < 0.72
            u_coord = 0.24 if in_inner else 0.75
            v_coord = max(0.05, min(0.95, 0.5 + sp * 0.42))

            if t < 0.45:
                w = t / 0.45
                bw = [(rb, 1.0 - w), (mb, w)]
            else:
                w = (t - 0.45) / 0.55
                bw = [(mb, 1.0 - w), (tb, w)]
            row.append(builder.add_vertex((x, y, z), (nx, ny, nz), (u_coord, v_coord), bw))
        grid.append(row)

    for iv in range(v_segs):
        for iu in range(u_segs):
            a = grid[iv][iu]
            b = grid[iv + 1][iu]
            c = grid[iv + 1][iu + 1]
            d = grid[iv][iu + 1]
            if is_right:
                builder.add_quad(a, b, c, d)
            else:
                builder.add_quad(a, d, c, b)


def build_ruby_geometry():
    # Materials:
    # 0: Hair (crimson #C23C3A + sheen), 1: Skin (#F3E0DA), 2: Fawn Ear (#966941/#D9B07F),
    # 3: Eyes (glossy iris/sclera/catchlights), 4: Outfit (#262728/#545251/white cuff/boots),
    # 5: FaceAccents (ink lashes/brows/nose, coral mouth + alpha feathered blush)
    b_hair = SkinnedPrimitiveBuilder(0)
    b_skin = SkinnedPrimitiveBuilder(1)
    b_ear = SkinnedPrimitiveBuilder(2)
    b_eye = SkinnedPrimitiveBuilder(3)
    b_outfit = SkinnedPrimitiveBuilder(4)
    b_accent = SkinnedPrimitiveBuilder(5)

    # ---- BODY, OUTFIT, CUFF, MITTEN HANDS & BOOTS ----
    # Stubby black boots
    add_ellipsoid(b_outfit, (-0.082, 0.055, 0.025), (0.058, 0.055, 0.072), 18, 12,
                  lambda x, y, z, u, v: [("LEFT_FOOT", 0.8), ("LEFT_KNEE", 0.2)],
                  lambda u, v, nx, ny, nz: (u, 0.90))
    add_ellipsoid(b_outfit, (0.082, 0.055, 0.025), (0.058, 0.055, 0.072), 18, 12,
                  lambda x, y, z, u, v: [("RIGHT_FOOT", 0.8), ("RIGHT_KNEE", 0.2)],
                  lambda u, v, nx, ny, nz: (u, 0.90))
    # Lower grey skirt tunic with tonal bands
    add_ellipsoid(b_outfit, (0.0, 0.22, 0.01), (0.165, 0.125, 0.145), 28, 18,
                  lambda x, y, z, u, v: [("PELVIS", 0.65), ("SPINE_01", 0.35)],
                  lambda u, v, nx, ny, nz: (u, 0.36 + v * 0.27))
    # Upper charcoal V-neck tunic
    add_ellipsoid(b_outfit, (0.0, 0.40, 0.01), (0.145, 0.135, 0.128), 28, 18,
                  lambda x, y, z, u, v: [("SPINE_01", 0.3), ("SPINE_02", 0.35), ("CHEST", 0.35)],
                  lambda u, v, nx, ny, nz: (u, 0.04 + v * 0.28))
    # Left arm sleeve & resting cream mitten hand (no fingers)
    add_ellipsoid(b_outfit, (-0.155, 0.425, 0.055), (0.042, 0.078, 0.044), 16, 12,
                  lambda x, y, z, u, v: [("LEFT_UPPER_ARM", 0.6), ("LEFT_ELBOW", 0.4)],
                  lambda u, v, nx, ny, nz: (u, 0.15))
    add_ellipsoid(b_skin, (-0.158, 0.345, 0.145), (0.052, 0.048, 0.052), 18, 12,
                  lambda x, y, z, u, v: [("LEFT_HAND", 0.85), ("LEFT_FOREARM", 0.15)])
    # Right waving arm, crisp white sleeve cuff (#FFFFFF -> #DCD8D6) & cream mitten hand
    add_ellipsoid(b_outfit, (0.175, 0.455, 0.065), (0.044, 0.075, 0.046), 16, 12,
                  lambda x, y, z, u, v: [("RIGHT_UPPER_ARM", 0.6), ("RIGHT_ELBOW", 0.4)],
                  lambda u, v, nx, ny, nz: (u, 0.15))
    add_ellipsoid(b_outfit, (0.175, 0.415, 0.135), (0.058, 0.056, 0.054), 20, 14,
                  lambda x, y, z, u, v: [("RIGHT_FOREARM", 0.75), ("RIGHT_ELBOW", 0.25)],
                  lambda u, v, nx, ny, nz: (u, 0.67 + v * 0.13))  # White cuff UV band!
    add_ellipsoid(b_skin, (0.148, 0.402, 0.195), (0.058, 0.055, 0.056), 20, 14,
                  lambda x, y, z, u, v: [("RIGHT_HAND", 0.85), ("RIGHT_FOREARM", 0.15)])

    # ---- NECK & CHIBI HEAD ----
    add_ellipsoid(b_skin, (0.0, 0.56, 0.015), (0.055, 0.065, 0.055), 18, 10,
                  lambda x, y, z, u, v: [("NECK", 0.65), ("CHEST", 0.35)])

    def head_deltas(x, y, z, u, v):
        # CheekLift on Squint morph
        if y < 0.74 and z > 0.10:
            return {"Squint": (0.0, 0.008, 0.005)}
        return None

    add_ellipsoid(b_skin, (0.0, 0.755, 0.020), (0.215, 0.176, 0.185), 48, 32,
                  lambda x, y, z, u, v: [("HEAD", 1.0)], delta_fn=head_deltas)

    # ---- SPARKLING EYES, WINGED LASHES, EYELIDS, BROWS, NOSE, MOUTH & BLUSH ----
    for side, ex, b_eye_bone, b_lid_bone, b_brow_bone in (
        (-1.0, -0.086, "EyeLeft", "EyelidLeft", "EyebrowLeft"),
        (1.0, 0.086, "EyeRight", "EyelidRight", "EyebrowRight"),
    ):
        # Eye dome mapped cleanly onto front face
        add_ellipsoid(b_eye, (ex, 0.742, 0.178), (0.052, 0.056, 0.028), 24, 18,
                      lambda x, y, z, u, v, eb=b_eye_bone: [(eb, 1.0)],
                      lambda u, v, nx, ny, nz: (max(0.01, min(0.99, 0.5 + nx * 0.48)), max(0.01, min(0.99, 0.5 - ny * 0.48))))
        # Upper eyelid & winged lash cap (Blink & Squint morph targets lower lid cleanly)
        add_ellipsoid(b_accent, (ex, 0.785, 0.188), (0.058, 0.015, 0.022), 18, 10,
                      lambda x, y, z, u, v, lb=b_lid_bone: [(lb, 1.0)],
                      lambda u, v, nx, ny, nz: (0.75, 0.12),
                      lambda x, y, z, u, v: {"Blink": (0.0, -0.064, 0.012), "Squint": (0.0, -0.024, 0.004)})
        # Cute brow arch (BrowRaise / BrowFrown morphs)
        add_ellipsoid(b_accent, (ex, 0.818, 0.188), (0.036, 0.007, 0.010), 14, 6,
                      lambda x, y, z, u, v, br=b_brow_bone: [(br, 1.0)],
                      lambda u, v, nx, ny, nz: (0.75, 0.12),
                      lambda x, y, z, u, v, s=side: {
                          "BrowRaise": (0.0, 0.020, 0.0),
                          "BrowFrown": (-s * 0.006, -0.016, 0.0),
                      })
        # Feathered cheek blush decal (hidden just inside cheek at Blush=0; blooms forward at Blush=1)
        add_ellipsoid(b_accent, (ex * 1.48, 0.682, 0.168), (0.052, 0.028, 0.012), 18, 10,
                      lambda x, y, z, u, v: [("HEAD", 1.0)],
                      lambda u, v, nx, ny, nz: (max(0.03, min(0.47, 0.25 + nx * 0.21)), max(0.04, min(0.96, 0.5 - ny * 0.44))),
                      lambda x, y, z, u, v: {"Blush": (0.0, 0.002, 0.014)})

    # Cute nose button
    add_ellipsoid(b_accent, (0.0, 0.704, 0.205), (0.009, 0.006, 0.008), 10, 8,
                  lambda x, y, z, u, v: [("HEAD", 1.0)],
                  lambda u, v, nx, ny, nz: (0.75, 0.12))

    # Expressive smile mouth + coral tongue (SmileOpen, MouthO, MouthTalk morphs)
    add_ellipsoid(b_accent, (0.0, 0.658, 0.196), (0.034, 0.019, 0.014), 18, 12,
                  lambda x, y, z, u, v: [("Jaw", 0.7), ("HEAD", 0.3)],
                  lambda u, v, nx, ny, nz: (0.75, 0.78 if ny < 0.0 else 0.42),
                  lambda x, y, z, u, v: {
                      "SmileOpen": (0.004 * math.copysign(1.0, x) if abs(x) > 0.01 else 0.0, -0.010 if y < 0.658 else 0.004, 0.002),
                      "MouthO": (-x * 0.42, -0.014 if y < 0.658 else 0.008, 0.005),
                      "MouthTalk": (0.0, -0.013 if y < 0.658 else 0.002, 0.003),
                  })

    # ---- SOFT PLUSH HORIZONTAL FAWN/ANIMAL EARS (EXACT REFERENCE MATCH, NOT ELF EARS) ----
    add_plush_fawn_ear(b_ear, is_right=False)
    add_plush_fawn_ear(b_ear, is_right=True)

    # ---- COMPLETE 360-DEGREE VOLUMINOUS CRIMSON CURLY HAIR ----
    # Fitted scalp cap covering full top & upper back skull with zero bald gaps
    add_ellipsoid(b_hair, (0.0, 0.795, -0.005), (0.236, 0.195, 0.212), 40, 20,
                  lambda x, y, z, u, v: [("Scalp_Base", 0.75), ("HEAD", 0.25)],
                  lambda u, v, nx, ny, nz: (u, v * 0.5))

    # Build 120 sculpted corkscrew curl tubes across ALL 21 HairGroups:
    # Crown (12) + Fringe + Temple Spirals (14) + Side Curls (30) + Back Curls (64 across 9 back groups)
    group_specs = {g[0]: g for g in HAIR_GROUPS}

    # Crown curls (center-parted billowing crown arches, 4 per group = 12)
    for gname in ("Crown_Left_Curls", "Crown_Center_Curls", "Crown_Right_Curls"):
        _, (ox, oy, oz), glen = group_specs[gname]
        for k, (dx, dy, dz, sx, sz) in enumerate([
            (-0.04, 0.01, 0.03, -0.04, 0.03),
            (0.04, 0.01, 0.03, 0.04, 0.03),
            (-0.03, 0.00, -0.04, -0.05, -0.04),
            (0.03, 0.00, -0.04, 0.05, -0.04),
        ]):
            add_corkscrew_curl(b_hair, gname, (ox + dx, oy + dy, oz + dz), glen, 0.034, 0.042, turns=1.8, sweep=(sx, sz))

    # Front fringe + iconic twin inward forehead temple spirals (4-5 per group = 14)
    for gname, count in (("Fringe_Left", 5), ("Fringe_Center", 4), ("Fringe_Right", 5)):
        _, (ox, oy, oz), glen = group_specs[gname]
        for k in range(count):
            t = (k / max(1, count - 1)) - 0.5
            is_temple_spiral = (gname != "Fringe_Center" and k in (0, count - 1))
            add_corkscrew_curl(
                b_hair,
                gname,
                (ox + t * 0.08, oy - abs(t) * 0.02, oz + 0.02),
                glen * (0.95 if not is_temple_spiral else 0.78),
                coil_r=0.028 if not is_temple_spiral else 0.036,
                tube_r=0.032,
                turns=2.2 if not is_temple_spiral else 3.2,
                sweep=(t * 0.03, 0.02),
            )

    # Cascading side corkscrew ringlets (5 per side group x 6 groups = 30 curls)
    for gname in ("Left_Front_Curls", "Left_Middle_Curls", "Left_Lower_Curls",
                  "Right_Front_Curls", "Right_Middle_Curls", "Right_Lower_Curls"):
        _, (ox, oy, oz), glen = group_specs[gname]
        sign = -1.0 if ox < 0 else 1.0
        for k in range(5):
            ang = (k / 4.0 - 0.5) * 1.15
            add_corkscrew_curl(
                b_hair,
                gname,
                (ox + sign * (0.015 * math.cos(ang)), oy + 0.02 * (k % 2), oz + 0.075 * math.sin(ang)),
                glen * (0.92 + 0.14 * (k % 2)),
                coil_r=0.042,
                tube_r=0.044,
                turns=3.0,
                sweep=(sign * 0.045, 0.015 * math.sin(ang)),
            )

    # Complete sculpted rear corkscrew curls (9 Back groups: 7-8 curls per group = 64 curls!)
    back_counts = {
        "Back_Upper_Left_Curls": 7,
        "Back_Upper_Center_Curls": 7,
        "Back_Upper_Right_Curls": 7,
        "Back_Middle_Left_Curls": 7,
        "Back_Middle_Center_Curls": 8,
        "Back_Middle_Right_Curls": 7,
        "Back_Lower_Left_Curls": 7,
        "Back_Lower_Center_Curls": 7,
        "Back_Lower_Right_Curls": 7,
    }
    for gname, cnt in back_counts.items():
        _, (ox, oy, oz), glen = group_specs[gname]
        for k in range(cnt):
            frac = (k / max(1, cnt - 1)) - 0.5
            dx = frac * 0.155
            dz = -0.028 * math.cos(frac * math.pi) - 0.015 * (k % 2)
            dy = 0.025 * math.sin(k * 1.7)
            add_corkscrew_curl(
                b_hair,
                gname,
                (ox + dx, oy + dy, oz + dz),
                glen * (0.90 + 0.18 * (k % 2)),
                coil_r=0.046,
                tube_r=0.048,
                turns=3.0,
                sweep=(dx * 0.25, -0.035),
            )

    return [b_hair, b_skin, b_ear, b_eye, b_outfit, b_accent]


# ==============================================================================
# 4. GLTF 2.0 ANIMATION KEYFRAME GENERATOR (QUATERNION + TRANSLATION)
# ==============================================================================
def euler_deg_to_quat(pitch_deg=0.0, yaw_deg=0.0, roll_deg=0.0):
    px = math.radians(pitch_deg) * 0.5
    py = math.radians(yaw_deg) * 0.5
    pz = math.radians(roll_deg) * 0.5
    cx, sx = math.cos(px), math.sin(px)
    cy, sy = math.cos(py), math.sin(py)
    cz, sz = math.cos(pz), math.sin(pz)
    # Y * X * Z intrinsic composition normalized
    w = cy * cx * cz + sy * sx * sz
    x = cy * sx * cz + sy * cx * sz
    y = sy * cx * cz - cy * sx * sz
    z = cy * cx * sz - sy * sx * cz
    n = math.sqrt(x * x + y * y + z * z + w * w) or 1.0
    return (x / n, y / n, z / n, w / n)


def build_animation_clips():
    def q_track(bone_poses):
        # bone_poses: dict[bone_name -> list[(t, pitch, yaw, roll)]]
        return bone_poses

    return {
        "Idle": q_track({
            "SPINE_01": [(0.0, 0, 0, 0), (1.0, 1.5, 0, 0), (2.0, 0, 0, 0)],
            "HEAD": [(0.0, 0, 0, 0), (1.0, 1.5, 0, 2.5), (2.0, 0, 0, -2.0), (3.0, 0, 0, 0)],
            "LeftEarRoot": [(0.0, 0, 0, 1.5), (1.5, 0, 0, -1.5), (3.0, 0, 0, 1.5)],
            "RightEarRoot": [(0.0, 0, 0, -1.5), (1.5, 0, 0, 1.5), (3.0, 0, 0, -1.5)],
        }),
        "Walking": q_track({
            "LEFT_LEG": [(0.0, 22, 0, 0), (0.35, -22, 0, 0), (0.7, 22, 0, 0)],
            "RIGHT_LEG": [(0.0, -22, 0, 0), (0.35, 22, 0, 0), (0.7, -22, 0, 0)],
            "LEFT_UPPER_ARM": [(0.0, -18, 0, 10), (0.35, 18, 0, 10), (0.7, -18, 0, 10)],
            "RIGHT_UPPER_ARM": [(0.0, 18, 0, -10), (0.35, -18, 0, -10), (0.7, 18, 0, -10)],
            "Back_Lower_Center_Curls_Mid": [(0.0, 5, 0, -4), (0.35, 10, 0, 4), (0.7, 5, 0, -4)],
        }),
        "Running": q_track({
            "SPINE_01": [(0.0, 10, 0, 0), (0.25, 12, 0, 0), (0.5, 10, 0, 0)],
            "LEFT_LEG": [(0.0, 40, 0, 0), (0.25, -40, 0, 0), (0.5, 40, 0, 0)],
            "RIGHT_LEG": [(0.0, -40, 0, 0), (0.25, 40, 0, 0), (0.5, -40, 0, 0)],
            "Back_Lower_Center_Curls_Mid": [(0.0, 16, 0, -6), (0.25, 22, 0, 6), (0.5, 16, 0, -6)],
        }),
        "Jumping": q_track({
            "SPINE_01": [(0.0, 4, 0, 0), (0.25, -8, 0, 0), (0.5, 0, 0, 0)],
            "LEFT_UPPER_ARM": [(0.0, 0, 0, 10), (0.25, -15, 0, 45), (0.5, 0, 0, 10)],
            "RIGHT_UPPER_ARM": [(0.0, 0, 0, -10), (0.25, -15, 0, -45), (0.5, 0, 0, -10)],
            "LeftEarRoot": [(0.0, 0, 0, 0), (0.25, 0, 0, 12), (0.5, 0, 0, 0)],
            "RightEarRoot": [(0.0, 0, 0, 0), (0.25, 0, 0, -12), (0.5, 0, 0, 0)],
        }),
        "Falling": q_track({
            "LEFT_UPPER_ARM": [(0.0, -25, 0, 58), (0.35, -35, 0, 68)],
            "RIGHT_UPPER_ARM": [(0.0, -25, 0, -58), (0.35, -35, 0, -68)],
            "Back_Lower_Center_Curls_Mid": [(0.0, 18, 0, 0), (0.35, 24, 0, 0)],
        }),
        "Landing": q_track({
            "SPINE_01": [(0.0, 10, 0, 0), (0.2, 12, 0, 0), (0.42, 0, 0, 0)],
            "LEFT_KNEE": [(0.0, 26, 0, 0), (0.2, 30, 0, 0), (0.42, 0, 0, 0)],
            "RIGHT_KNEE": [(0.0, 26, 0, 0), (0.2, 30, 0, 0), (0.42, 0, 0, 0)],
        }),
        "Sitting": q_track({
            "LEFT_LEG": [(0.0, -72, 0, 0), (1.0, -72, 0, 0)],
            "LEFT_KNEE": [(0.0, 72, 0, 0), (1.0, 72, 0, 0)],
            "RIGHT_LEG": [(0.0, -72, 0, 0), (1.0, -72, 0, 0)],
            "RIGHT_KNEE": [(0.0, 72, 0, 0), (1.0, 72, 0, 0)],
        }),
        "Sleeping": q_track({
            "SPINE_01": [(0.0, 8, 0, 0), (1.5, 10, 0, 0), (3.0, 8, 0, 0)],
            "HEAD": [(0.0, 12, 0, 6), (1.5, 14, 0, 8), (3.0, 12, 0, 6)],
            "LeftEarRoot": [(0.0, 0, 0, -8), (3.0, 0, 0, -8)],
            "RightEarRoot": [(0.0, 0, 0, 8), (3.0, 0, 0, 8)],
        }),
        "Waking": q_track({
            "LEFT_UPPER_ARM": [(0.0, 0, 0, 12), (0.8, 0, 0, 44), (1.6, 0, 0, 10)],
            "RIGHT_UPPER_ARM": [(0.0, 0, 0, -12), (0.8, 0, 0, -44), (1.6, 0, 0, -10)],
        }),
        "Talking": q_track({
            "HEAD": [(0.0, 0, 0, 0), (0.4, 3, 5, 2), (0.8, -2, -5, -2), (1.2, 0, 0, 0)],
            "Jaw": [(0.0, 0, 0, 0), (0.2, 10, 0, 0), (0.4, 2, 0, 0), (0.6, 12, 0, 0), (0.8, 0, 0, 0)],
        }),
        "Listening": q_track({
            "HEAD": [(0.0, 4, 4, 8), (1.0, 4, 4, 8)],
            "LeftEarRoot": [(0.0, 0, 0, 9), (1.0, 0, 0, 9)],
        }),
        "Happy": q_track({
            "PELVIS": [(0.0, 0, 0, -6), (0.4, 0, 0, 6), (0.8, 0, 0, -6)],
            "LEFT_UPPER_ARM": [(0.0, 0, 0, 26), (0.4, 0, 0, 44), (0.8, 0, 0, 26)],
            "RIGHT_UPPER_ARM": [(0.0, 0, 0, -26), (0.4, 0, 0, -44), (0.8, 0, 0, -26)],
        }),
        "Curious": q_track({
            "HEAD": [(0.0, -4, 6, 12), (1.0, -4, 6, 12)],
            "LeftEarRoot": [(0.0, 0, 0, 10), (1.0, 0, 0, 10)],
        }),
        "Surprised": q_track({
            "SPINE_01": [(0.0, -8, 0, 0), (0.7, -8, 0, 0), (1.4, 0, 0, 0)],
            "LeftEarRoot": [(0.0, 0, 0, 13), (1.4, 0, 0, 0)],
            "RightEarRoot": [(0.0, 0, 0, -13), (1.4, 0, 0, 0)],
        }),
        "Shy": q_track({
            "HEAD": [(0.0, 8, -10, -6), (1.4, 10, -12, -8), (2.8, 0, 0, 0)],
            "LeftEarRoot": [(0.0, 0, 0, -8), (2.8, 0, 0, 0)],
            "RightEarRoot": [(0.0, 0, 0, 8), (2.8, 0, 0, 0)],
        }),
        "Interacting": q_track({
            "RIGHT_UPPER_ARM": [(0.0, -18, 0, -75), (0.4, -18, 0, -100), (0.8, -18, 0, -75)],
            "RIGHT_ELBOW": [(0.0, 24, 0, 0), (0.4, 46, 0, 0), (0.8, 24, 0, 0)],
        }),
        "LookingAround": q_track({
            "HEAD": [(0.0, 0, 0, 0), (0.7, -4, 24, 4), (1.4, -2, -24, -4), (2.1, 0, 0, 0)],
            "EyeLeft": [(0.0, 0, 0, 0), (0.7, 0, 12, 0), (1.4, 0, -12, 0), (2.1, 0, 0, 0)],
            "EyeRight": [(0.0, 0, 0, 0), (0.7, 0, 12, 0), (1.4, 0, -12, 0), (2.1, 0, 0, 0)],
        }),
        "Blinking": q_track({
            "EyelidLeft": [(0.0, 0, 0, 0), (0.12, 22, 0, 0), (0.24, 0, 0, 0)],
            "EyelidRight": [(0.0, 0, 0, 0), (0.12, 22, 0, 0), (0.24, 0, 0, 0)],
        }),
        "Crawling": q_track({
            "SPINE_01": [(0.0, 42, 0, 0), (0.5, 44, 0, 0)],
            "LEFT_LEG": [(0.0, -52, 0, 0), (0.4, -24, 0, 0), (0.8, -52, 0, 0)],
            "LEFT_KNEE": [(0.0, 82, 0, 0), (0.8, 82, 0, 0)],
            "RIGHT_LEG": [(0.0, -24, 0, 0), (0.4, -52, 0, 0), (0.8, -24, 0, 0)],
            "RIGHT_KNEE": [(0.0, 82, 0, 0), (0.8, 82, 0, 0)],
        }),
        "Climbing": q_track({
            "SPINE_01": [(0.0, 14, 0, 0), (0.8, 14, 0, 0)],
            "LEFT_UPPER_ARM": [(0.0, -85, 0, 18), (0.4, -30, 0, 14), (0.8, -85, 0, 18)],
            "RIGHT_UPPER_ARM": [(0.0, -30, 0, -14), (0.4, -85, 0, -18), (0.8, -30, 0, -14)],
            "LEFT_LEG": [(0.0, -45, 0, 0), (0.4, -15, 0, 0), (0.8, -45, 0, 0)],
            "RIGHT_LEG": [(0.0, -15, 0, 0), (0.4, -45, 0, 0), (0.8, -15, 0, 0)],
        }),
        # Legacy RubySpec clip aliases
        "Wave": q_track({
            "RIGHT_UPPER_ARM": [(0.0, -18, 0, -75), (0.3, -18, 0, -100), (0.6, -18, 0, -75)],
            "RIGHT_ELBOW": [(0.0, 22, 0, 0), (0.3, 46, 0, 0), (0.6, 22, 0, 0)],
        }),
        "Hop": q_track({"SPINE_01": [(0.0, 0, 0, 0), (0.25, -8, 0, 0), (0.5, 0, 0, 0)]}),
        "Dance": q_track({"PELVIS": [(0.0, 0, 0, -8), (0.35, 0, 0, 8), (0.7, 0, 0, -8)]}),
        "Stretch": q_track({
            "LEFT_UPPER_ARM": [(0.0, 0, 0, 10), (0.6, 0, 0, 50), (1.2, 0, 0, 10)],
            "RIGHT_UPPER_ARM": [(0.0, 0, 0, -10), (0.6, 0, 0, -50), (1.2, 0, 0, -10)],
        }),
        "Read": q_track({"HEAD": [(0.0, 12, 0, 0), (1.0, 12, 0, 0)]}),
        "EarTwitch": q_track({"LeftEarMiddle": [(0.0, 0, 0, 0), (0.15, 0, 0, 11), (0.35, 0, 0, 0)]}),
        "EarPerk": q_track({
            "LeftEarRoot": [(0.0, 0, 0, 10), (0.8, 0, 0, 10)],
            "RightEarRoot": [(0.0, 0, 0, -10), (0.8, 0, 0, -10)],
        }),
        "EarDroop": q_track({
            "LeftEarRoot": [(0.0, 0, 0, -9), (0.8, 0, 0, -9)],
            "RightEarRoot": [(0.0, 0, 0, 9), (0.8, 0, 0, 9)],
        }),
        "EarFlutter": q_track({
            "LeftEarTip": [(0.0, 0, 0, -8), (0.2, 0, 0, 10), (0.4, 0, 0, -8)],
            "RightEarTip": [(0.0, 0, 0, 8), (0.2, 0, 0, -10), (0.4, 0, 0, 8)],
        }),
    }


# ==============================================================================
# 5. BINARY GLB PACKER
# ==============================================================================
def write_glb(out_path):
    # Verify simplified skeleton invariant before emitting binary
    forbidden = [n for n, _, _ in BONES if any(tok in n.lower() for tok in FORBIDDEN_TOKENS)]
    if forbidden:
        raise RuntimeError(f"Simplified skeleton violation: {forbidden}")

    builders = build_ruby_geometry()
    total_verts = sum(len(b.positions) for b in builders)
    total_tris = sum(len(b.indices) // 3 for b in builders)
    if not (40_000 <= total_tris <= 70_000):
        raise RuntimeError(f"Triangle count {total_tris} outside RubySpec range [40000, 70000]")

    bin_buf = bytearray()
    buffer_views = []
    accessors = []

    def append_bytes(data_bytes, target=None):
        while len(bin_buf) % 4 != 0:
            bin_buf.append(0)
        offset = len(bin_buf)
        bin_buf.extend(data_bytes)
        bv = {"buffer": 0, "byteOffset": offset, "byteLength": len(data_bytes)}
        if target is not None:
            bv["target"] = target
        bv_idx = len(buffer_views)
        buffer_views.append(bv)
        return bv_idx

    def add_accessor(bv_idx, component_type, count, acc_type, min_v=None, max_v=None, normalized=False):
        acc = {
            "bufferView": bv_idx,
            "byteOffset": 0,
            "componentType": component_type,
            "count": count,
            "type": acc_type,
        }
        if normalized:
            acc["normalized"] = True
        if min_v is not None:
            acc["min"] = min_v
        if max_v is not None:
            acc["max"] = max_v
        idx = len(accessors)
        accessors.append(acc)
        return idx

    # 1. Pack high-res reference-matched PNG textures into binary buffer
    pngs = [
        ("Ruby_Hair_Albedo", encode_png_rgba(256, 256, tex_hair)),
        ("Ruby_Skin_Albedo", encode_png_rgba(128, 128, tex_skin)),
        ("Ruby_FawnEar_Albedo", encode_png_rgba(256, 256, tex_fawn_ear)),
        ("Ruby_Eye_Albedo", load_reference_eye_png()),
        ("Ruby_Outfit_Albedo", encode_png_rgba(256, 256, tex_outfit)),
        ("Ruby_FaceAccent_Albedo", encode_png_rgba(256, 128, tex_face_accents)),
    ]
    images = []
    textures = []
    for i, (img_name, img_bytes) in enumerate(pngs):
        bv_idx = append_bytes(img_bytes)
        images.append({"name": img_name, "bufferView": bv_idx, "mimeType": "image/png"})
        textures.append({"sampler": 0, "source": i})

    materials = [
        {
            "name": "Ruby_Mat_Hair",
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.42},
            "emissiveFactor": [0.10, 0.025, 0.025],
        },
        {
            "name": "Ruby_Mat_Skin",
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 1}, "metallicFactor": 0.0, "roughnessFactor": 0.68},
            "emissiveFactor": [0.10, 0.085, 0.080],
        },
        {
            "name": "Ruby_Mat_FawnEar",
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 2}, "metallicFactor": 0.0, "roughnessFactor": 0.78},
            "emissiveFactor": [0.06, 0.042, 0.024],
        },
        {
            "name": "Ruby_Mat_Eyes",
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 3}, "metallicFactor": 0.0, "roughnessFactor": 0.12},
            "emissiveFactor": [0.14, 0.14, 0.14],
        },
        {
            "name": "Ruby_Mat_Outfit",
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 4}, "metallicFactor": 0.0, "roughnessFactor": 0.68},
            "emissiveFactor": [0.025, 0.025, 0.028],
        },
        {
            "name": "Ruby_Mat_FaceAccents",
            "alphaMode": "BLEND",
            "doubleSided": True,
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 5}, "metallicFactor": 0.0, "roughnessFactor": 0.62},
            "emissiveFactor": [0.07, 0.035, 0.032],
        },
    ]

    # 2. Pack Geometry & Morph Targets
    primitives = []
    for b in builders:
        n_v = len(b.positions)
        pos_bytes = bytearray()
        norm_bytes = bytearray()
        uv_bytes = bytearray()
        jnt_bytes = bytearray()
        wgt_bytes = bytearray()
        p_min = [1e9, 1e9, 1e9]
        p_max = [-1e9, -1e9, -1e9]
        for i in range(n_v):
            px, py, pz = b.positions[i]
            p_min[0] = min(p_min[0], px); p_min[1] = min(p_min[1], py); p_min[2] = min(p_min[2], pz)
            p_max[0] = max(p_max[0], px); p_max[1] = max(p_max[1], py); p_max[2] = max(p_max[2], pz)
            pos_bytes.extend(struct.pack("<3f", px, py, pz))
            norm_bytes.extend(struct.pack("<3f", *b.normals[i]))
            uv_bytes.extend(struct.pack("<2f", *b.uvs[i]))
            jnt_bytes.extend(struct.pack("<4H", *b.joints[i]))
            wgt_bytes.extend(struct.pack("<4f", *b.weights[i]))

        idx_bytes = struct.pack(f"<{len(b.indices)}I", *b.indices)
        acc_pos = add_accessor(append_bytes(pos_bytes, 34962), 5126, n_v, "VEC3", p_min, p_max)
        acc_nrm = add_accessor(append_bytes(norm_bytes, 34962), 5126, n_v, "VEC3")
        acc_uv = add_accessor(append_bytes(uv_bytes, 34962), 5126, n_v, "VEC2")
        acc_jnt = add_accessor(append_bytes(jnt_bytes, 34962), 5123, n_v, "VEC4")
        acc_wgt = add_accessor(append_bytes(wgt_bytes, 34962), 5126, n_v, "VEC4")
        acc_idx = add_accessor(append_bytes(idx_bytes, 34963), 5125, len(b.indices), "SCALAR")

        targets = []
        for k_i in range(len(SHAPE_KEYS)):
            d_bytes = bytearray()
            d_min = [1e9, 1e9, 1e9]
            d_max = [-1e9, -1e9, -1e9]
            for dx, dy, dz in b.morph_deltas[k_i]:
                d_min[0] = min(d_min[0], dx); d_min[1] = min(d_min[1], dy); d_min[2] = min(d_min[2], dz)
                d_max[0] = max(d_max[0], dx); d_max[1] = max(d_max[1], dy); d_max[2] = max(d_max[2], dz)
                d_bytes.extend(struct.pack("<3f", dx, dy, dz))
            acc_d = add_accessor(append_bytes(d_bytes, 34962), 5126, n_v, "VEC3", d_min, d_max)
            targets.append({"POSITION": acc_d})

        primitives.append({
            "attributes": {
                "POSITION": acc_pos,
                "NORMAL": acc_nrm,
                "TEXCOORD_0": acc_uv,
                "JOINTS_0": acc_jnt,
                "WEIGHTS_0": acc_wgt,
            },
            "indices": acc_idx,
            "material": b.material_idx,
            "targets": targets,
        })

    # 3. Nodes & Skeleton Skin + Inverse Bind Matrices
    nodes = []
    children_map = {i: [] for i in range(len(BONES))}
    for i, (name, parent, world_pos) in enumerate(BONES):
        if parent is not None:
            p_idx = BONE_INDEX[parent]
            p_pos = BONE_WORLD_POS[parent]
            local_t = [world_pos[0] - p_pos[0], world_pos[1] - p_pos[1], world_pos[2] - p_pos[2]]
            children_map[p_idx].append(i)
        else:
            local_t = [world_pos[0], world_pos[1], world_pos[2]]
        node = {"name": name, "translation": local_t}
        nodes.append(node)
    for i, ch in children_map.items():
        if ch:
            nodes[i]["children"] = ch

    mesh_node_idx = len(nodes)
    nodes.append({
        "name": "Ruby_Character_MeshNode",
        "mesh": 0,
        "skin": 0,
    })

    # Column-major inverseBindMatrices for each joint (rest translation only -> inverse = -world_pos)
    ibm_bytes = bytearray()
    for _, _, (wx, wy, wz) in BONES:
        ibm = (
            1.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, 1.0, 0.0,
            -wx, -wy, -wz, 1.0,
        )
        ibm_bytes.extend(struct.pack("<16f", *ibm))
    acc_ibm = add_accessor(append_bytes(ibm_bytes), 5126, len(BONES), "MAT4")

    skins = [{
        "name": "Ruby_Rig",
        "skeleton": BONE_INDEX["RUBY_ROOT"],
        "joints": list(range(len(BONES))),
        "inverseBindMatrices": acc_ibm,
    }]

    # 4. Animations
    animations = []
    for anim_name, tracks in build_animation_clips().items():
        samplers = []
        channels = []
        for bone_name, kfs in tracks.items():
            times = [float(t) for t, _, _, _ in kfs]
            quats = [euler_deg_to_quat(p, y, r) for _, p, y, r in kfs]
            t_bytes = struct.pack(f"<{len(times)}f", *times)
            q_bytes = bytearray()
            for q in quats:
                q_bytes.extend(struct.pack("<4f", *q))
            acc_t = add_accessor(append_bytes(t_bytes), 5126, len(times), "SCALAR", [min(times)], [max(times)])
            acc_q = add_accessor(append_bytes(q_bytes), 5126, len(quats), "VEC4")
            s_idx = len(samplers)
            samplers.append({"input": acc_t, "interpolation": "LINEAR", "output": acc_q})
            channels.append({
                "sampler": s_idx,
                "target": {"node": BONE_INDEX[bone_name], "path": "rotation"},
            })
        animations.append({"name": anim_name, "channels": channels, "samplers": samplers})

    while len(bin_buf) % 4 != 0:
        bin_buf.append(0)

    gltf = {
        "asset": {
            "version": "2.0",
            "generator": "EchoTalk Ruby 3D GLB Pipeline (glTF 2.0 Spec)",
            "copyright": "EchoTalk Companion Assets",
        },
        "scene": 0,
        "scenes": [{"name": "RubyScene", "nodes": [BONE_INDEX["RUBY_ROOT"], mesh_node_idx]}],
        "nodes": nodes,
        "meshes": [{
            "name": "Ruby_Character_Mesh",
            "primitives": primitives,
            "weights": [0.0] * len(SHAPE_KEYS),
            "extras": {"targetNames": SHAPE_KEYS},
        }],
        "skins": skins,
        "animations": animations,
        "materials": materials,
        "textures": textures,
        "images": images,
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 33071, "wrapT": 33071}],
        "bufferViews": buffer_views,
        "accessors": accessors,
        "buffers": [{"byteLength": len(bin_buf)}],
    }

    json_bytes = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
    while len(json_bytes) % 4 != 0:
        json_bytes += b" "

    total_len = 12 + 8 + len(json_bytes) + 8 + len(bin_buf)
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total_len))
        f.write(struct.pack("<II", len(json_bytes), 0x4E4F534A))
        f.write(json_bytes)
        f.write(struct.pack("<II", len(bin_buf), 0x004E4942))
        f.write(bin_buf)

    return {
        "out_path": out_path,
        "bytes": total_len,
        "bones": len(BONES),
        "joints_in_skin": len(skins[0]["joints"]),
        "vertices": total_verts,
        "triangles": total_tris,
        "primitives": len(primitives),
        "materials": len(materials),
        "textures": len(textures),
        "morph_targets": len(SHAPE_KEYS),
        "animations": len(animations),
        "curl_groups": len(HAIR_GROUPS),
        "forbidden_bones": len(forbidden),
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default="app/src/main/assets/Ruby_Companion.glb")
    args = parser.parse_args()
    stats = write_glb(args.out)
    print(json.dumps(stats, indent=2))


if __name__ == "__main__":
    main()
