"""Blender 4.x pipeline generating Aiden_Kid.glb and Aiden_Adult.glb.
Run: blender --background --python build_aiden.py -- [--preview] [--out ./out]
Non-sexual, ordinary-clothed forms on one 50-bone AidenRig. No teenage stage.
"""
import math, os, sys, bpy
from mathutils import Vector, Euler

CORE_BONES = [
    ("Root", None, (0, 0, 0), (0, 0, 0.12)),
    ("Hips", "Root", (0, 0, 0.56), (0, 0, 0.64)),
    ("Spine", "Hips", (0, 0, 0.64), (0, 0, 0.76)),
    ("Chest", "Spine", (0, 0, 0.76), (0, 0, 0.90)),
    ("Neck", "Chest", (0, 0, 0.90), (0, 0, 0.97)),
    ("Head", "Neck", (0, 0, 0.97), (0, 0, 1.18)),
    ("Shoulder_L", "Chest", (0.04, 0, 0.87), (0.12, 0, 0.86)),
    ("UpperArm_L", "Shoulder_L", (0.12, 0, 0.86), (0.28, 0, 0.79)),
    ("Forearm_L", "UpperArm_L", (0.28, 0, 0.79), (0.43, 0, 0.73)),
    ("Hand_L", "Forearm_L", (0.43, 0, 0.73), (0.49, 0, 0.71)),
    ("Shoulder_R", "Chest", (-0.04, 0, 0.87), (-0.12, 0, 0.86)),
    ("UpperArm_R", "Shoulder_R", (-0.12, 0, 0.86), (-0.28, 0, 0.79)),
    ("Forearm_R", "UpperArm_R", (-0.28, 0, 0.79), (-0.43, 0, 0.73)),
    ("Hand_R", "Forearm_R", (-0.43, 0, 0.73), (-0.49, 0, 0.71)),
    ("Thigh_L", "Hips", (0.085, 0, 0.55), (0.09, 0, 0.30)),
    ("Shin_L", "Thigh_L", (0.09, 0, 0.30), (0.09, 0, 0.06)),
    ("Foot_L", "Shin_L", (0.09, 0, 0.06), (0.09, -0.10, 0.02)),
    ("Thigh_R", "Hips", (-0.085, 0, 0.55), (-0.09, 0, 0.30)),
    ("Shin_R", "Thigh_R", (-0.09, 0, 0.30), (-0.09, 0, 0.06)),
    ("Foot_R", "Shin_R", (-0.09, 0, 0.06), (-0.09, -0.10, 0.02)),
]
DIGITS = ["Thumb", "Index", "Middle", "Ring", "Pinky"]
DIGIT_OFF = [(0.02, -0.022, 0.008), (0.048, -0.015, 0.004), (0.052, -0.003, 0.005),
             (0.049, 0.009, 0.003), (0.043, 0.020, -0.002)]
DIGIT_LEN = [0.022, 0.026, 0.028, 0.025, 0.020]
SHAPE_KEYS = ["Basis", "Blink", "Smile", "Open", "BrowRaise", "BrowFrown"]

FORMS = {
    "Aiden_Kid": dict(height=1.15, head_r=0.148, head_z=0.98, torso_s=(1.05, 1.0, 0.90),
                      limb_r=0.046, leg_r=0.058, top=(0.24, 0.45, 0.72), bot=(0.20, 0.24, 0.34),
                      shoe=(0.14, 0.15, 0.18), skin=(0.90, 0.73, 0.62), curls=48),
    "Aiden_Adult": dict(height=1.75, head_r=0.122, head_z=1.58, torso_s=(1.0, 0.88, 1.15),
                        limb_r=0.042, leg_r=0.066, top=(0.20, 0.31, 0.44), bot=(0.16, 0.18, 0.22),
                        shoe=(0.12, 0.11, 0.10), skin=(0.88, 0.71, 0.59), curls=58),
}

def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)

def smooth(obj):
    if obj.type == "MESH":
        obj.data.polygons.foreach_set("use_smooth", [True] * len(obj.data.polygons))
        obj.data.update()

def make_mat(name, color, rough=0.5, subsurf=0.0, radial_eye=False):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*color, 1.0)
    bsdf.inputs["Roughness"].default_value = rough
    if "Subsurface Weight" in bsdf.inputs:
        bsdf.inputs["Subsurface Weight"].default_value = subsurf
    if radial_eye:
        tc = nt.nodes.new("ShaderNodeTexCoord")
        sep = nt.nodes.new("ShaderNodeSeparateXYZ")
        recomb = nt.nodes.new("ShaderNodeCombineXYZ")
        comb = nt.nodes.new("ShaderNodeVectorMath"); comb.operation = "DISTANCE"
        comb.inputs[1].default_value = (0.5, 0.5, 0.0)
        ramp = nt.nodes.new("ShaderNodeValToRGB")
        elts = ramp.color_ramp.elements
        elts[0].position = 0.0; elts[0].color = (0.04, 0.03, 0.03, 1.0)
        elts[1].position = 0.14; elts[1].color = (0.24, 0.42, 0.58, 1.0)
        e2 = ramp.color_ramp.elements.new(0.28); e2.color = (0.14, 0.28, 0.42, 1.0)
        e3 = ramp.color_ramp.elements.new(0.32); e3.color = (0.96, 0.93, 0.89, 1.0)
        nt.links.new(tc.outputs["Generated"], sep.inputs[0])
        nt.links.new(sep.outputs["X"], recomb.inputs["X"])
        nt.links.new(sep.outputs["Z"], recomb.inputs["Y"])
        nt.links.new(recomb.outputs["Vector"], comb.inputs[0])
        nt.links.new(comb.outputs["Value"], ramp.inputs["Fac"])
        nt.links.new(ramp.outputs["Color"], bsdf.inputs["Base Color"])
    elif subsurf > 0.0:
        noise = nt.nodes.new("ShaderNodeTexNoise"); noise.inputs["Scale"].default_value = 18.0
        mix = nt.nodes.new("ShaderNodeMix"); mix.data_type = "RGBA"
        mix.inputs["Factor"].default_value = 0.06
        mix.inputs[6].default_value = (*color, 1.0)
        mix.inputs[7].default_value = (color[0] * 0.92, color[1] * 0.86, color[2] * 0.84, 1.0)
        nt.links.new(noise.outputs["Fac"], mix.inputs["Factor"])
        nt.links.new(mix.outputs[2], bsdf.inputs["Base Color"])
    return mat

def gauss(p, c, s):
    d = ((p.x - c[0]) / s[0]) ** 2 + ((p.y - c[1]) / s[1]) ** 2 + ((p.z - c[2]) / s[2]) ** 2
    return math.exp(-d)

def build_armature(form):
    h_scale = form["height"] / 1.15
    arm_data = bpy.data.armatures.new("AidenRig")
    arm = bpy.data.objects.new("AidenRig", arm_data)
    bpy.context.collection.objects.link(arm)
    bpy.context.view_layer.objects.active = arm
    bpy.ops.object.mode_set(mode="EDIT")
    eb = arm_data.edit_bones
    def sc(pt):
        return Vector((pt[0] * (1.0 + 0.16 * (h_scale - 1.0)), pt[1] * h_scale, pt[2] * h_scale))
    for name, parent, head, tail in CORE_BONES:
        b = eb.new(name)
        b.head = sc(head); b.tail = sc(tail)
        if name == "Head":
            b.tail = Vector((0, 0, form["head_z"] + form["head_r"]))
        if parent:
            b.parent = eb[parent]
    for side, sgn in (("L", 1.0), ("R", -1.0)):
        hand = eb[f"Hand_{side}"]
        base = hand.tail.copy()
        for di, dname in enumerate(DIGITS):
            ox, oy, oz = DIGIT_OFF[di]
            ln = DIGIT_LEN[di] * (1.0 + 0.14 * (h_scale - 1.0))
            pos = base + Vector((sgn * ox * 0.55, oy, oz))
            prev = hand
            for seg in (1, 2, 3):
                bn = eb.new(f"{dname}_{seg}_{side}")
                bn.head = pos.copy()
                step = Vector((sgn * ln * 0.85, -ln * 0.18 if di == 0 else 0.0, -ln * 0.12))
                pos = pos + step
                bn.tail = pos.copy()
                bn.parent = prev
                prev = bn
    bpy.ops.object.mode_set(mode="OBJECT")
    return arm

def sculpt_head(form, skin_mat):
    r, cz = form["head_r"], form["head_z"]
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=5, radius=r, location=(0, 0, cz))
    head = bpy.context.active_object; head.name = "Aiden_Head"
    for v in head.data.vertices:
        p = v.co / r
        disp = Vector((0, 0, 0))
        if p.z < 0: p_y = p.y * 0.94
        else: p_y = p.y
        # Jaw taper, chin, cheekbones, brow ridge, nose, sockets, ears, lips
        if p.z < -0.25:
            disp.x -= p.x * 0.14 * abs(p.z)
        disp.y -= 0.18 * gauss(p, (0, -0.95, 0.24), (0.48, 0.28, 0.18))   # brow ridge
        disp.y += 0.14 * gauss(p, (-0.34, -0.88, 0.08), (0.20, 0.22, 0.18))  # socket L
        disp.y += 0.14 * gauss(p, (0.34, -0.88, 0.08), (0.20, 0.22, 0.18))   # socket R
        disp.y -= 0.10 * gauss(p, (-0.50, -0.76, -0.14), (0.26, 0.28, 0.22)) # cheek L
        disp.y -= 0.10 * gauss(p, (0.50, -0.76, -0.14), (0.26, 0.28, 0.22))  # cheek R
        disp.y -= 0.20 * gauss(p, (0, -0.98, -0.02), (0.14, 0.25, 0.22))     # nose bridge
        disp.y -= 0.28 * gauss(p, (0, -1.0, -0.18), (0.13, 0.22, 0.13))      # nose tip
        disp.y -= 0.08 * gauss(p, (-0.11, -0.96, -0.21), (0.07, 0.14, 0.07)) # nostril L
        disp.y -= 0.08 * gauss(p, (0.11, -0.96, -0.21), (0.07, 0.14, 0.07))  # nostril R
        disp.y -= 0.11 * gauss(p, (0, -0.92, -0.44), (0.24, 0.20, 0.07))     # upper lip
        disp.y -= 0.10 * gauss(p, (0, -0.90, -0.54), (0.22, 0.20, 0.07))     # lower lip
        disp.y -= 0.12 * gauss(p, (0, -0.82, -0.76), (0.26, 0.28, 0.18))     # chin
        disp.x -= 0.16 * gauss(p, (-0.98, 0.05, -0.02), (0.16, 0.18, 0.28))  # ear R
        disp.x += 0.16 * gauss(p, (0.98, 0.05, -0.02), (0.16, 0.18, 0.28))   # ear L
        v.co = Vector((p.x, p_y * 1.04, p.z * 1.08)) * r + disp * r
    smooth(head)
    head.data.materials.append(skin_mat)
    # Add shape keys before Subsurf
    basis = head.shape_key_add(name="Basis", from_mix=False)
    for sk_name in SHAPE_KEYS[1:]:
        sk = head.shape_key_add(name=sk_name, from_mix=False)
        for i, v in enumerate(head.data.vertices):
            p = basis.data[i].co / r
            d = Vector((0, 0, 0))
            if sk_name == "Blink" and abs(p.z - 0.08) < 0.18 and abs(abs(p.x) - 0.34) < 0.22 and p.y < -0.5:
                d.z = -0.09 * r * (1 if p.z > 0.08 else -0.4)
            elif sk_name == "Smile" and abs(p.x) > 0.12 and abs(p.x) < 0.45 and -0.62 < p.z < -0.32 and p.y < -0.5:
                d.z = 0.07 * r * (abs(p.x) / 0.4); d.x = math.copysign(0.03 * r, p.x)
            elif sk_name == "Open" and -0.82 < p.z < -0.46 and abs(p.x) < 0.35 and p.y < -0.5:
                d.z = -0.10 * r
            elif sk_name == "BrowRaise" and 0.18 < p.z < 0.36 and abs(p.x) < 0.55 and p.y < -0.5:
                d.z = 0.06 * r
            elif sk_name == "BrowFrown" and 0.18 < p.z < 0.36 and abs(p.x) < 0.55 and p.y < -0.5:
                d.z = -0.05 * r; d.x = -math.copysign(0.025 * r, p.x)
            sk.data[i].co = basis.data[i].co + d
    sub = head.modifiers.new("Subsurf", "SUBSURF"); sub.levels = 1; sub.render_levels = 1
    return head

def build_face_parts(form, skin_mat):
    r, cz = form["head_r"], form["head_z"]
    eye_mat = make_mat("Eye_Iris", (0.95, 0.92, 0.88), rough=0.05, radial_eye=True)
    brow_mat = make_mat("Hair_Auburn", (0.45, 0.14, 0.07), rough=0.6)
    lip_mat = make_mat("Lip_Mat", (0.76, 0.45, 0.42), rough=0.38)
    parts = []
    for sgn in (-1, 1):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=24, ring_count=16, radius=r * 0.175,
                                             location=(sgn * r * 0.33, -r * 0.84, cz + r * 0.08))
        eye = bpy.context.active_object; eye.name = f"Eye_{'R' if sgn < 0 else 'L'}"
        eye.rotation_euler = (math.radians(90), 0, 0)
        eye.data.materials.append(eye_mat); smooth(eye); parts.append(eye)
        for lid_s in (1, -1):
            bpy.ops.mesh.primitive_uv_sphere_add(segments=20, ring_count=10, radius=r * 0.19,
                                                 location=(sgn * r * 0.33, -r * 0.84, cz + r * (0.08 + 0.055 * lid_s)))
            lid = bpy.context.active_object; lid.scale = (1.05, 0.95, 0.45)
            lid.name = f"Eyelid_{'U' if lid_s > 0 else 'D'}_{'R' if sgn < 0 else 'L'}"
            lid.data.materials.append(skin_mat); smooth(lid); parts.append(lid)
        bpy.ops.mesh.primitive_cube_add(size=1, location=(sgn * r * 0.34, -r * 0.93, cz + r * 0.27))
        br = bpy.context.active_object; br.scale = (r * 0.21, r * 0.04, r * 0.036)
        br.rotation_euler = (0, sgn * 0.12, sgn * -0.18)
        br.name = f"Brow_{'R' if sgn < 0 else 'L'}"
        br.data.materials.append(brow_mat); smooth(br); parts.append(br)
    bpy.ops.mesh.primitive_uv_sphere_add(segments=20, ring_count=10, radius=r * 0.14,
                                         location=(0, -r * 0.95, cz - r * 0.48))
    lips = bpy.context.active_object; lips.scale = (1.65, 0.48, 0.44); lips.name = "Lips"
    lips.data.materials.append(lip_mat); smooth(lips); parts.append(lips)
    return parts, brow_mat

def build_curls(form, hair_mat):
    r, cz, n = form["head_r"], form["head_z"], form["curls"]
    curls = []
    for i in range(n):
        t = (i + 0.5) / n
        phi = math.acos(1 - 0.68 * t)
        theta = math.pi * (1 + 5 ** 0.5) * i
        x = r * 1.02 * math.sin(phi) * math.cos(theta)
        y = r * 1.05 * math.sin(phi) * math.sin(theta)
        z = r * 1.08 * math.cos(phi)
        if y < -r * 0.62 and z < r * 0.40: continue
        cd = bpy.data.curves.new(f"Curl_{i}", "CURVE"); cd.dimensions = "3D"
        cd.bevel_depth = 0.006; cd.bevel_resolution = 4
        sp = cd.splines.new("BEZIER"); sp.bezier_points.add(4)
        base = Vector((x, y, cz + z))
        nrm = Vector((x, y, z)).normalized()
        for k, bp in enumerate(sp.bezier_points):
            ang = k * 1.7 + i * 0.5; rad = 0.014 * (1 - k * 0.12)
            bp.co = base + nrm * (k * 0.012) + Vector((math.cos(ang) * rad, math.sin(ang) * rad, -k * 0.006))
            bp.handle_left_type = bp.handle_right_type = "AUTO"
        co = bpy.data.objects.new(f"CurlObj_{i}", cd)
        bpy.context.collection.objects.link(co)
        co.data.materials.append(hair_mat); curls.append(co)
    bpy.ops.object.select_all(action="DESELECT")
    for co in curls: co.select_set(True)
    bpy.context.view_layer.objects.active = curls[0]
    bpy.ops.object.convert(target="MESH"); bpy.ops.object.join()
    hair = bpy.context.active_object; hair.name = "Aiden_Hair"; smooth(hair)
    return hair

def add_capsule(name, a, b, rad, mat):
    av, bv = Vector(a), Vector(b); mid = (av + bv) * 0.5; d = bv - av
    bpy.ops.mesh.primitive_cylinder_add(vertices=18, radius=rad, depth=max(d.length, 0.01), location=mid)
    obj = bpy.context.active_object; obj.name = name
    obj.rotation_mode = "QUATERNION"
    obj.rotation_quaternion = Vector((0, 0, 1)).rotation_difference(d.normalized())
    obj.data.materials.append(mat); smooth(obj)
    return obj

def build_body_and_hands(form, arm, skin_mat):
    top_m = make_mat("Top_Cloth", form["top"], rough=0.72)
    bot_m = make_mat("Bottom_Cloth", form["bot"], rough=0.78)
    shoe_m = make_mat("Shoe_Mat", form["shoe"], rough=0.55)
    eb = arm.data.bones; parts = []
    torso_mid = (eb["Hips"].head_local + eb["Chest"].tail_local) * 0.5
    bpy.ops.mesh.primitive_uv_sphere_add(segments=24, ring_count=16, radius=0.145, location=torso_mid)
    torso = bpy.context.active_object; torso.scale = form["torso_s"]; torso.name = "Aiden_Torso"
    torso.data.materials.append(top_m); smooth(torso); parts.append(torso)
    parts.append(add_capsule("Neck_Geo", eb["Neck"].head_local, eb["Neck"].tail_local, form["limb_r"] * 0.9, skin_mat))
    for side in ("L", "R"):
        parts.append(add_capsule(f"UA_{side}", eb[f"UpperArm_{side}"].head_local, eb[f"UpperArm_{side}"].tail_local, form["limb_r"], top_m))
        parts.append(add_capsule(f"FA_{side}", eb[f"Forearm_{side}"].head_local, eb[f"Forearm_{side}"].tail_local, form["limb_r"] * 0.85, skin_mat))
        parts.append(add_capsule(f"Palm_{side}", eb[f"Hand_{side}"].head_local, eb[f"Hand_{side}"].tail_local, form["limb_r"] * 0.72, skin_mat))
        parts.append(add_capsule(f"Th_{side}", eb[f"Thigh_{side}"].head_local, eb[f"Thigh_{side}"].tail_local, form["leg_r"], bot_m))
        parts.append(add_capsule(f"Sh_{side}", eb[f"Shin_{side}"].head_local, eb[f"Shin_{side}"].tail_local, form["leg_r"] * 0.85, bot_m))
        ft = eb[f"Foot_{side}"]
        sh = add_capsule(f"Shoe_{side}", ft.head_local, ft.tail_local, form["leg_r"] * 0.88, shoe_m)
        parts.append(sh)
        for dname in DIGITS:
            for seg in (1, 2, 3):
                bn = eb[f"{dname}_{seg}_{side}"]
                fg = add_capsule(f"F_{dname}_{seg}_{side}", bn.head_local, bn.tail_local, 0.0085 - seg * 0.001, skin_mat)
                vg = fg.vertex_groups.new(name=bn.name)
                vg.add(list(range(len(fg.data.vertices))), 1.0, "REPLACE")
                parts.append(fg)
    return parts

def rig_and_normalize(arm, head, face_parts, hair, body_parts):
    head_rigid = face_parts + [hair]
    for obj in head_rigid:
        obj.parent = arm
        mod = obj.modifiers.new("Arm", "ARMATURE"); mod.object = arm
        vg = obj.vertex_groups.new(name="Head")
        vg.add(list(range(len(obj.data.vertices))), 1.0, "REPLACE")
    auto_objs = [head] + [p for p in body_parts if not p.name.startswith("F_")]
    bpy.ops.object.select_all(action="DESELECT")
    for o in auto_objs: o.select_set(True)
    arm.select_set(True); bpy.context.view_layer.objects.active = arm
    bpy.ops.object.parent_set(type="ARMATURE_AUTO")
    for o in [p for p in body_parts if p.name.startswith("F_")]:
        o.parent = arm; mod = o.modifiers.new("Arm", "ARMATURE"); mod.object = arm
    for o in auto_objs:
        for v in o.data.vertices:
            gs = sorted(v.groups, key=lambda g: g.weight, reverse=True)[:4]
            tot = sum(g.weight for g in gs) or 1.0
            keep = {g.group: g.weight / tot for g in gs}
            for g in list(v.groups):
                if g.group not in keep: o.vertex_groups[g.group].remove([v.index])
                else: o.vertex_groups[g.group].add([v.index], keep[g.group], "REPLACE")

def add_actions(arm, head):
    def new_act(name, frames, fn):
        act = bpy.data.actions.new(name); arm.animation_data_create(); arm.animation_data.action = act
        for f in frames:
            bpy.context.scene.frame_set(f); fn(f)
            for pb in arm.pose.bones:
                pb.keyframe_insert("rotation_euler", frame=f)
                pb.keyframe_insert("location", frame=f)
        tr = arm.animation_data.nla_tracks.new(); tr.name = name
        tr.strips.new(name, frames[0], act); arm.animation_data.action = None
    pb = arm.pose.bones
    def reset():
        for b in pb: b.rotation_mode = "XYZ"; b.rotation_euler = (0, 0, 0); b.location = (0, 0, 0)
    new_act("Idle", range(1, 49, 12), lambda f: (reset(), setattr(pb["Chest"], "rotation_euler", Euler((0.03 * math.sin(f / 48 * 6.28), 0, 0)))))
    new_act("Wave", range(1, 49, 8), lambda f: (reset(), setattr(pb["UpperArm_R"], "rotation_euler", Euler((0, 0, 1.3))), setattr(pb["Forearm_R"], "rotation_euler", Euler((0.35 * math.sin(f / 12 * 6.28), 0, 0.5)))))
    new_act("Dance", range(1, 385, 24), lambda f: (reset(), setattr(pb["Hips"], "location", Vector((0, 0, 0.03 * abs(math.sin(f / 12 * 3.14))))), setattr(pb["UpperArm_L"], "rotation_euler", Euler((0.4 * math.sin(f / 24 * 6.28), 0, -0.5))), setattr(pb["UpperArm_R"], "rotation_euler", Euler((-0.4 * math.sin(f / 24 * 6.28), 0, 0.5)))))
    new_act("Climb", range(1, 61, 15), lambda f: (reset(), setattr(pb["UpperArm_L"], "rotation_euler", Euler((0.9 * math.sin(f / 60 * 6.28), 0, 0))), setattr(pb["Thigh_R"], "rotation_euler", Euler((-0.7 * math.sin(f / 60 * 6.28), 0, 0)))))
    new_act("GrowthScene", range(1, 73, 18), lambda f: (reset(), setattr(pb["Chest"], "rotation_euler", Euler((0.05 * math.sin(f / 72 * 3.14), 0, 0)))))
    for fname, curl in [("Fingers_Open", 0.0), ("Fingers_Fist", 1.1), ("Fingers_Point", 1.0), ("Fingers_Wave", 0.45)]:
        def fn(f, c=curl, nm=fname):
            reset()
            for side in ("L", "R"):
                for dn in DIGITS:
                    ang = 0.0 if (nm == "Fingers_Point" and dn == "Index") else c * (0.5 + 0.5 * math.sin(f / 24 * 6.28) if nm == "Fingers_Wave" else 1.0)
                    for seg in (1, 2, 3): pb[f"{dn}_{seg}_{side}"].rotation_euler = Euler((ang * 0.7, 0, 0))
        new_act(fname, [1, 13, 25], fn)
    kb = head.data.shape_keys
    for f, bl, sm in [(1, 0.0, 0.25), (36, 1.0, 0.5), (42, 0.0, 0.5), (96, 0.0, 0.25)]:
        kb.key_blocks["Blink"].value = bl; kb.key_blocks["Blink"].keyframe_insert("value", frame=f)
        kb.key_blocks["Smile"].value = sm; kb.key_blocks["Smile"].keyframe_insert("value", frame=f)

def self_check(name, arm, head, glb_path):
    assert len(arm.data.bones) == 50, f"{name}: expected 50 bones, got {len(arm.data.bones)}"
    keys = set(head.data.shape_keys.key_blocks.keys())
    assert set(SHAPE_KEYS).issubset(keys), f"{name}: missing shape keys"
    sz = os.path.getsize(glb_path)
    assert sz < 15 * 1024 * 1024, f"{name}: GLB exceeds 15 MB ({sz})"
    tris = sum(max(len(p.vertices) - 2, 1) for o in bpy.data.objects if o.type == "MESH" for p in o.data.polygons)
    print(f"[CHECK OK] {name}: bones=50 keys={len(keys)} tris={tris} bytes={sz}")

def build_form(name, form, out_dir, preview):
    clear_scene()
    arm = build_armature(form)
    skin_mat = make_mat("Skin_Mat", form["skin"], rough=0.5, subsurf=0.05)
    head = sculpt_head(form, skin_mat)
    face_parts, hair_mat = build_face_parts(form, skin_mat)
    hair = build_curls(form, hair_mat)
    body_parts = build_body_and_hands(form, arm, skin_mat)
    rig_and_normalize(arm, head, face_parts, hair, body_parts)
    add_actions(arm, head)
    os.makedirs(out_dir, exist_ok=True)
    glb_path = os.path.join(out_dir, f"{name}.glb")
    bpy.ops.export_scene.gltf(filepath=glb_path, export_format="GLB", export_yup=True,
                              export_skins=True, export_morph=True, export_animations=True)
    self_check(name, arm, head, glb_path)
    if preview:
        sc = bpy.context.scene; sc.render.resolution_x = 640; sc.render.resolution_y = 640
        cam_d = bpy.data.cameras.new("Cam"); cam = bpy.data.objects.new("Cam", cam_d)
        bpy.context.collection.objects.link(cam); sc.camera = cam
        cam.location = (0, -2.6, form["height"] * 0.55); cam.rotation_euler = (math.radians(90), 0, 0)
        sc.render.filepath = os.path.join(out_dir, f"{name.lower()}_preview.png")
        bpy.ops.render.render(write_still=True)

def main():
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    preview = "--preview" in args
    out_dir = args[args.index("--out") + 1] if "--out" in args else os.path.join(os.getcwd(), "aiden_out")
    for name, form in FORMS.items():
        build_form(name, form, out_dir, preview)
    assert FORMS["Aiden_Adult"]["height"] > FORMS["Aiden_Kid"]["height"]
    assert FORMS["Aiden_Adult"]["height"] <= 1.80

if __name__ == "__main__":
    main()
