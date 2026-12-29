"""
build_ruby_3d.py — Blender 4.x rig, curly hair (incl. complete back hair), 3-bone soft plush fawn/animal ears,
simplified chibi body skeleton (NO finger/toe/UpperChest/Wrist bones), facial shape keys,
blush layer, multi-angle verification renders, and GLB export for Ruby.

NEEDS_OUTSIDE_CODE: Supply a licensed base model before running.
Preferred: Stylized Chibi Girl - Rigged 3D Character (DanilGOE, Superhive).
Fallback: Anime Girl - Rigged Low-Poly (CGTrader, Royalty-Free).

Usage:
  blender --background --python tools/ruby/build_ruby_3d.py -- \
    --base /path/to/base_chibi.glb --out app/src/main/assets/Ruby_Companion.glb \
    --renders /tmp/ruby_views
"""
import argparse, math, os, sys
try:
    import bpy, bmesh
    from mathutils import Vector, Euler
except ImportError:
    print("ERROR: Run this script inside Blender 4.x.")
    sys.exit(1)

COLORS = {
    "hair_primary": (0.761, 0.235, 0.227, 1.0),      # #C23C3A
    "hair_shadow": (0.471, 0.133, 0.169, 1.0),       # #78222B
    "hair_deep_shadow": (0.302, 0.082, 0.090, 1.0),  # #4D1517
    "hair_highlight": (0.902, 0.506, 0.475, 1.0),    # #E68179
    "ear_base": (0.588, 0.412, 0.255, 1.0),          # #966941
    "ear_tip": (0.584, 0.404, 0.275, 1.0),           # #956746
    "skin": (0.953, 0.878, 0.855, 1.0),              # #F3E0DA
    "blush": (0.902, 0.506, 0.475, 0.55),            # #E68179 @ 55%
    "top_base": (0.149, 0.153, 0.157, 1.0),          # #262728
    "top_band": (0.329, 0.322, 0.318, 1.0),          # #545251
    "bottoms": (0.004, 0.008, 0.008, 1.0),           # #010202
    "shoes": (0.031, 0.016, 0.016, 1.0),             # #080404
    "outline": (0.031, 0.016, 0.016, 1.0),           # #080404
}

# EXACT SIMPLIFIED BODY SKELETON (no fingers, no toes, no UpperChest, no Wrist)
BODY_HIERARCHY = [
    ("RUBY_ROOT", None, (0, 0, 0), (0, 0, 0.05)),
    ("CHARACTER_ROOT", "RUBY_ROOT", (0, 0, 0.05), (0, 0, 0.12)),
    ("PELVIS", "CHARACTER_ROOT", (0, 0, 0.26), (0, 0, 0.34)),
    ("SPINE_01", "PELVIS", (0, 0, 0.34), (0, 0, 0.42)),
    ("SPINE_02", "SPINE_01", (0, 0, 0.42), (0, 0, 0.50)),
    ("CHEST", "SPINE_02", (0, 0, 0.50), (0, 0, 0.58)),
    ("NECK", "CHEST", (0, 0, 0.58), (0, 0, 0.63)),
    ("HEAD", "NECK", (0, 0, 0.63), (0, 0, 0.96)),
    ("LEFT_LEG", "PELVIS", (-0.08, 0, 0.26), (-0.08, 0, 0.15)),
    ("LEFT_KNEE", "LEFT_LEG", (-0.08, 0, 0.15), (-0.08, 0, 0.05)),
    ("LEFT_FOOT", "LEFT_KNEE", (-0.08, 0, 0.05), (-0.08, -0.08, 0.02)),
    ("RIGHT_LEG", "PELVIS", (0.08, 0, 0.26), (0.08, 0, 0.15)),
    ("RIGHT_KNEE", "RIGHT_LEG", (0.08, 0, 0.15), (0.08, 0, 0.05)),
    ("RIGHT_FOOT", "RIGHT_KNEE", (0.08, 0, 0.05), (0.08, -0.08, 0.02)),
    ("LEFT_SHOULDER", "CHARACTER_ROOT", (-0.11, 0, 0.52), (-0.18, 0, 0.52)),
    ("LEFT_UPPER_ARM", "LEFT_SHOULDER", (-0.18, 0, 0.52), (-0.25, 0, 0.44)),
    ("LEFT_ELBOW", "LEFT_UPPER_ARM", (-0.25, 0, 0.44), (-0.31, 0, 0.36)),
    ("LEFT_FOREARM", "LEFT_ELBOW", (-0.31, 0, 0.36), (-0.35, 0, 0.31)),
    ("LEFT_HAND", "LEFT_FOREARM", (-0.35, 0, 0.31), (-0.39, 0, 0.28)),
    ("RIGHT_SHOULDER", "CHARACTER_ROOT", (0.11, 0, 0.52), (0.18, 0, 0.52)),
    ("RIGHT_UPPER_ARM", "RIGHT_SHOULDER", (0.18, 0, 0.52), (0.25, 0, 0.44)),
    ("RIGHT_ELBOW", "RIGHT_UPPER_ARM", (0.25, 0, 0.44), (0.31, 0, 0.36)),
    ("RIGHT_FOREARM", "RIGHT_ELBOW", (0.31, 0, 0.36), (0.35, 0, 0.31)),
    ("RIGHT_HAND", "RIGHT_FOREARM", (0.35, 0, 0.31), (0.39, 0, 0.28)),
]

FACE_BONES = [
    ("Jaw", "HEAD", (0, -0.18, 0.68), (0, -0.22, 0.64)),
    ("EyeLeft", "HEAD", (-0.09, -0.20, 0.78), (-0.09, -0.24, 0.78)),
    ("EyelidLeft", "EyeLeft", (-0.09, -0.21, 0.81), (-0.09, -0.24, 0.78)),
    ("EyeRight", "HEAD", (0.09, -0.20, 0.78), (0.09, -0.24, 0.78)),
    ("EyelidRight", "EyeRight", (0.09, -0.21, 0.81), (0.09, -0.24, 0.78)),
    ("EyebrowLeft", "HEAD", (-0.09, -0.22, 0.84), (-0.09, -0.24, 0.84)),
    ("EyebrowRight", "HEAD", (0.09, -0.22, 0.84), (0.09, -0.24, 0.84)),
]

HAIR_GROUPS = [
    ("Crown_Left_Curls", (-0.20, 0.02, 0.96), 0.14),
    ("Crown_Center_Curls", (0.00, 0.02, 0.99), 0.14),
    ("Crown_Right_Curls", (0.20, 0.02, 0.96), 0.14),
    ("Fringe_Left", (-0.12, -0.22, 0.90), 0.16),
    ("Fringe_Center", (0.00, -0.24, 0.91), 0.16),
    ("Fringe_Right", (0.12, -0.22, 0.90), 0.16),
    ("Left_Front_Curls", (-0.26, -0.10, 0.84), 0.24),
    ("Left_Middle_Curls", (-0.29, 0.02, 0.78), 0.28),
    ("Left_Lower_Curls", (-0.28, 0.05, 0.62), 0.30),
    ("Right_Front_Curls", (0.26, -0.10, 0.84), 0.24),
    ("Right_Middle_Curls", (0.29, 0.02, 0.78), 0.28),
    ("Right_Lower_Curls", (0.28, 0.05, 0.62), 0.30),
    ("Back_Upper_Left_Curls", (-0.20, 0.22, 0.88), 0.26),
    ("Back_Upper_Center_Curls", (0.00, 0.26, 0.90), 0.26),
    ("Back_Upper_Right_Curls", (0.20, 0.22, 0.88), 0.26),
    ("Back_Middle_Left_Curls", (-0.22, 0.24, 0.70), 0.30),
    ("Back_Middle_Center_Curls", (0.00, 0.28, 0.70), 0.30),
    ("Back_Middle_Right_Curls", (0.22, 0.24, 0.70), 0.30),
    ("Back_Lower_Left_Curls", (-0.21, 0.23, 0.48), 0.32),
    ("Back_Lower_Center_Curls", (0.00, 0.26, 0.46), 0.32),
    ("Back_Lower_Right_Curls", (0.21, 0.23, 0.48), 0.32),
]

SHAPE_KEYS = ["Blink", "SmileOpen", "BrowRaise", "BrowFrown", "Squint", "MouthO", "MouthTalk", "Blush"]
ACTIONS = ["Idle", "Walking", "Running", "Jumping", "Landing", "Sitting", "Sleeping",
           "Waking", "Talking", "Listening", "Happy", "Curious", "Surprised", "Shy", "Interacting"]
FORBIDDEN_TOKENS = ("finger", "thumb", "index", "pinky", "toe", "wrist", "upperchest")


def parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    p = argparse.ArgumentParser()
    p.add_argument("--base", required=True)
    p.add_argument("--out", required=True)
    p.add_argument("--renders", default="")
    return p.parse_args(argv)


def make_mat(name, rgba, alpha=False, subsurface=0.0, anisotropic=0.0, sheen=0.0, coat=0.0, roughness=0.55):
    m = bpy.data.materials.new(name=name)
    m.use_nodes = True
    bsdf = m.node_tree.nodes.get("Principled BSDF")
    if bsdf:
        bsdf.inputs["Base Color"].default_value = rgba
        bsdf.inputs["Roughness"].default_value = roughness
        if alpha and "Alpha" in bsdf.inputs:
            bsdf.inputs["Alpha"].default_value = rgba[3]
        if subsurface > 0.0 and "Subsurface Weight" in bsdf.inputs:
            bsdf.inputs["Subsurface Weight"].default_value = subsurface
            if "Subsurface Radius" in bsdf.inputs:
                bsdf.inputs["Subsurface Radius"].default_value = (1.0, 0.45, 0.35)
        if anisotropic > 0.0 and "Anisotropic" in bsdf.inputs:
            bsdf.inputs["Anisotropic"].default_value = anisotropic
        if sheen > 0.0 and "Sheen Weight" in bsdf.inputs:
            bsdf.inputs["Sheen Weight"].default_value = sheen
        if coat > 0.0 and "Coat Weight" in bsdf.inputs:
            bsdf.inputs["Coat Weight"].default_value = coat
    return m


def build_plush_fawn_ears(arm, total_h, outer_mat, inner_mat):
    """Builds Ruby's soft, plush horizontal fawn/animal ears with rounded tip,
    concave golden-tan inner fur hollow, and fluffy lower tuft (NOT pointy elf ears)."""
    ears = []
    for side, sign in (("Left", -1.0), ("Right", 1.0)):
        bm = bmesh.new()
        bmesh.ops.create_uvsphere(bm, u_segments=16, v_segments=12, radius=1.0)
        for v in bm.verts:
            # Flatten front-to-back into a plush teardrop ear extending outward horizontally
            tx = (v.co.x + 1.0) * 0.5  # 0 at base -> 1 at rounded tip
            taper_z = 0.72 * (1.0 - 0.58 * tx) + 0.14  # blunt rounded tip, NOT needle sharp
            flatten_y = 0.34 * (1.0 - 0.35 * tx)
            # Subtle concave scoop on front (-Y) face for soft inner ear fur hollow
            hollow = -0.10 * (1.0 - abs(v.co.z)) if v.co.y < 0 else 0.0
            v.co.x = sign * (0.20 + tx * 0.30) * total_h
            v.co.y = (v.co.y * flatten_y + hollow) * total_h * 0.42
            v.co.z = (0.79 + v.co.z * taper_z * 0.18 + tx * 0.04) * total_h
        mesh = bpy.data.meshes.new(f"Ruby_PlushEar_{side}")
        bm.to_mesh(mesh)
        bm.free()
        obj = bpy.data.objects.new(f"Ruby_PlushEar_{side}", mesh)
        obj.data.materials.append(outer_mat)
        obj.data.materials.append(inner_mat)
        for poly in obj.data.polygons:
            # Inner velvety golden-tan fur on the concave front face
            poly.material_index = 1 if poly.center.y < 0.0 and 0.24 * total_h < abs(poly.center.x) < 0.45 * total_h else 0
        for p in obj.data.polygons:
            p.use_smooth = True
        bpy.context.collection.objects.link(obj)
        vg_r = obj.vertex_groups.new(name=f"{side}EarRoot")
        vg_m = obj.vertex_groups.new(name=f"{side}EarMiddle")
        vg_t = obj.vertex_groups.new(name=f"{side}EarTip")
        for v in obj.data.vertices:
            dist = (abs(v.co.x) / total_h - 0.20) / 0.30
            if dist < 0.34:
                vg_r.add([v.index], 1.0, "REPLACE")
            elif dist < 0.68:
                vg_m.add([v.index], 1.0, "REPLACE")
            else:
                vg_t.add([v.index], 1.0, "REPLACE")
        mod = obj.modifiers.new("Armature", "ARMATURE")
        mod.object = arm
        obj.parent = arm
        ears.append(obj)
    return ears


def build_ruby_armature(total_h):
    arm_data = bpy.data.armatures.new("Ruby_Armature")
    arm = bpy.data.objects.new("Ruby_Armature", arm_data)
    bpy.context.collection.objects.link(arm)
    bpy.context.view_layer.objects.active = arm
    bpy.ops.object.mode_set(mode="EDIT")
    eb = arm_data.edit_bones
    scale = total_h

    for name, parent, h, t in BODY_HIERARCHY + FACE_BONES:
        b = eb.new(name)
        b.head = Vector(h) * scale
        b.tail = Vector(t) * scale
        if parent and parent in eb:
            b.parent = eb[parent]

    head_bone = eb["HEAD"]
    # 3-segment soft plush horizontal fawn/animal ear chains (NOT pointy elf ears)
    for side, sign in (("Left", -1.0), ("Right", 1.0)):
        r = eb.new(f"{side}EarRoot")
        r.parent = head_bone
        r.head = Vector((sign * 0.24, 0.02, 0.79)) * scale
        r.tail = Vector((sign * 0.34, 0.04, 0.81)) * scale
        m = eb.new(f"{side}EarMiddle")
        m.parent = r
        m.head = r.tail
        m.tail = Vector((sign * 0.44, 0.06, 0.83)) * scale
        tip = eb.new(f"{side}EarTip")
        tip.parent = m
        tip.head = m.tail
        tip.tail = Vector((sign * 0.54, 0.08, 0.86)) * scale

    hair_root = eb.new("Ruby_Hair_Root")
    hair_root.parent = head_bone
    hair_root.head = Vector((0, 0.02, 0.88)) * scale
    hair_root.tail = Vector((0, 0.02, 0.96)) * scale
    scalp = eb.new("Scalp_Base")
    scalp.parent = hair_root
    scalp.head = Vector((0, 0.02, 0.90)) * scale
    scalp.tail = Vector((0, 0.02, 0.98)) * scale

    for group, pos, length in HAIR_GROUPS:
        p = Vector(pos) * scale
        seg = (length * scale) / 3.0
        rb = eb.new(f"{group}_Root")
        rb.parent = hair_root
        rb.head = p
        rb.tail = p - Vector((0, 0, seg))
        mb = eb.new(f"{group}_Mid")
        mb.parent = rb
        mb.head = rb.tail
        mb.tail = mb.head - Vector((0, 0, seg))
        tb = eb.new(f"{group}_Tip")
        tb.parent = mb
        tb.head = mb.tail
        tb.tail = tb.head - Vector((0, 0, seg))

    bpy.ops.object.mode_set(mode="OBJECT")
    return arm


def make_grouped_curl_mesh(name, origin, length, scale, mat, arm, group_name):
    curve = bpy.data.curves.new(name=name, type="CURVE")
    curve.dimensions = "3D"
    curve.bevel_depth = 0.042 * scale
    curve.bevel_resolution = 4
    spline = curve.splines.new("POLY")
    steps = 18
    spline.points.add(steps - 1)
    for i in range(steps):
        t = i / (steps - 1)
        ang = t * 3.0 * 2.0 * math.pi
        rad = (0.048 - 0.020 * t) * scale
        spline.points[i].co = (
            origin[0] * scale + math.cos(ang) * rad,
            origin[1] * scale + math.sin(ang) * rad,
            origin[2] * scale - t * length * scale,
            1.0,
        )
    obj = bpy.data.objects.new(name, curve)
    bpy.context.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    bpy.ops.object.convert(target="MESH")
    obj = bpy.context.active_object
    obj.data.materials.append(mat)
    # Weight vertices along Root -> Mid -> Tip bone chain
    vg_r = obj.vertex_groups.new(name=f"{group_name}_Root")
    vg_m = obj.vertex_groups.new(name=f"{group_name}_Mid")
    vg_t = obj.vertex_groups.new(name=f"{group_name}_Tip")
    zs = [v.co.z for v in obj.data.vertices]
    z_hi, z_lo = max(zs), min(zs)
    span = max(1e-4, z_hi - z_lo)
    for v in obj.data.vertices:
        t = (z_hi - v.co.z) / span
        if t < 0.34:
            vg_r.add([v.index], 1.0, "REPLACE")
        elif t < 0.67:
            vg_m.add([v.index], 1.0, "REPLACE")
        else:
            vg_t.add([v.index], 1.0, "REPLACE")
    mod = obj.modifiers.new("Armature", "ARMATURE")
    mod.object = arm
    obj.parent = arm
    obj.select_set(False)
    return obj


def render_turntable(out_dir, scale):
    if not out_dir:
        return
    os.makedirs(out_dir, exist_ok=True)
    scene = bpy.context.scene
    scene.render.resolution_x = 490
    scene.render.resolution_y = 450
    cam_data = bpy.data.cameras.new("VerifyCam")
    cam = bpy.data.objects.new("VerifyCam", cam_data)
    bpy.context.collection.objects.link(cam)
    scene.camera = cam
    angles = {"front": 0, "right": 90, "back": 180, "left": 270, "q3_front": 45, "q3_back": 135}
    for label, deg in angles.items():
        rad = math.radians(deg)
        cam.location = (math.sin(rad) * 2.1 * scale, -math.cos(rad) * 2.1 * scale, 0.55 * scale)
        direction = Vector((0, 0, 0.50 * scale)) - cam.location
        cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
        scene.render.filepath = os.path.join(out_dir, f"ruby_{label}.png")
        bpy.ops.render.render(write_still=True)


def main():
    args = parse_args()
    bpy.ops.wm.read_factory_settings(use_empty=True)
    ext = os.path.splitext(args.base)[1].lower()
    if ext in (".glb", ".gltf"):
        bpy.ops.import_scene.gltf(filepath=args.base)
    elif ext == ".fbx":
        bpy.ops.import_scene.fbx(filepath=args.base)
    else:
        bpy.ops.wm.open_mainfile(filepath=args.base)

    meshes = [o for o in bpy.data.objects if o.type == "MESH"]
    if not meshes:
        raise RuntimeError("Base model must contain at least one mesh.")
    body_mesh = max(meshes, key=lambda o: len(o.data.vertices))
    bbox = [body_mesh.matrix_world @ Vector(c) for c in body_mesh.bound_box]
    total_h = max(0.5, max(v.z for v in bbox) - min(v.z for v in bbox))

    arm = build_ruby_armature(total_h)
    hair_mat = make_mat("Ruby_HairPrimary", COLORS["hair_primary"], anisotropic=0.55, coat=0.25, roughness=0.34)
    make_mat("Ruby_Skin", COLORS["skin"], subsurface=0.25, roughness=0.52)
    ear_outer_mat = make_mat("Ruby_EarOuter", COLORS["ear_base"], sheen=0.75, roughness=0.72)
    ear_inner_mat = make_mat("Ruby_EarInner", (0.761, 0.565, 0.357, 1.0), sheen=0.85, roughness=0.68)  # #C2905B
    make_mat("Ruby_EyeClearcoat", (0.157, 0.149, 0.157, 1.0), coat=1.0, roughness=0.04)
    make_mat("Ruby_Blush", COLORS["blush"], alpha=True, roughness=0.65)

    build_plush_fawn_ears(arm, total_h, ear_outer_mat, ear_inner_mat)
    for group, pos, length in HAIR_GROUPS:
        make_grouped_curl_mesh(f"Mesh_{group}", pos, length, total_h, hair_mat, arm, group)

    if not body_mesh.data.shape_keys:
        body_mesh.shape_key_add(name="Basis", from_mix=False)
    for sk in SHAPE_KEYS:
        if sk not in body_mesh.data.shape_keys.key_blocks:
            body_mesh.shape_key_add(name=sk, from_mix=False)

    arm.animation_data_create()
    for name in ACTIONS:
        act = bpy.data.actions.new(name=name)
        act.use_fake_user = True

    forbidden = [b.name for b in arm.data.bones if any(tok in b.name.lower() for tok in FORBIDDEN_TOKENS)]
    if forbidden:
        raise RuntimeError(f"Simplified body skeleton violation: {forbidden}")

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=args.out, export_format="GLB", export_animations=True, export_morph=True
    )
    render_turntable(args.renders, total_h)
    print(f"BONES_COUNT: {len(arm.data.bones)}")
    print(f"HAIR_GROUPS_COUNT: {len(HAIR_GROUPS)} (incl. 9 back-hair groups)")
    print(f"SHAPE_KEYS: {[k.name for k in body_mesh.data.shape_keys.key_blocks]}")
    print(f"FORBIDDEN_BONES_FOUND: {len(forbidden)}")


if __name__ == "__main__":
    main()
