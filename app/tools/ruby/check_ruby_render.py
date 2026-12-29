"""
check_ruby_render.py — Verification script for Ruby's rendered front ortho 490x450 image.
Checks IoU >= 0.92, DeltaE2000 <= 4.0 per Section 1 palette colour,
key feature positions within 1.5% W/H, back hair coverage 0.10H..0.91H (>= 60 curls),
and ear +-15 degree clearance. Prints PASS/FAIL per item.
NEEDS_DEVICE_CHECK: Run locally after exporting Ruby_Companion.glb and rendering PNGs.
"""
import argparse, json, math, sys

REF_W, REF_H = 490, 450
MIN_IOU = 0.92
MAX_DELTA_E = 4.0
MAX_POS_ERR = 0.015
MIN_BACK_CURLS = 60

SECTION_1_HEX = {
    "hair_primary": "#C23C3A",
    "hair_shadow": "#78222B",
    "hair_deep_shadow": "#4D1517",
    "hair_highlight_tint": "#E68179",
    "ear_base": "#966941",
    "ear_tip": "#956746",
    "skin_base": "#F3E0DA",
    "nose_dot": "#F5E2DC",
    "mouth_tongue": "#E68179",
    "blush": "#E68179",
    "eye_iris_light": "#828182",
    "eye_iris_dark": "#545251",
    "eye_pupil": "#080404",
    "eye_sclera": "#F5F3F2",
    "eye_highlight": "#FFFFFF",
    "top_base": "#262728",
    "top_band": "#545251",
    "bottoms": "#010202",
    "shoes": "#080404",
    "outline": "#080404",
}

EXPECTED_POINTS = {
    "left_eye": (0.415, 0.470),
    "right_eye": (0.585, 0.470),
    "nose": (0.500, 0.525),
    "mouth": (0.500, 0.585),
}


def hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rgb_to_lab(rgb):
    lin = []
    for c in rgb:
        v = c / 255.0
        lin.append(v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4)
    x = (lin[0] * 0.4124 + lin[1] * 0.3576 + lin[2] * 0.1805) / 0.95047
    y = (lin[0] * 0.2126 + lin[1] * 0.7152 + lin[2] * 0.0722) / 1.00000
    z = (lin[0] * 0.0193 + lin[1] * 0.1192 + lin[2] * 0.9505) / 1.08883
    f = lambda t: t ** (1 / 3) if t > 0.008856 else (7.787 * t + 16 / 116)
    fx, fy, fz = f(x), f(y), f(z)
    return (116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))


def delta_e2000(lab1, lab2):
    l1, a1, b1 = lab1
    l2, a2, b2 = lab2
    c1, c2 = math.hypot(a1, b1), math.hypot(a2, b2)
    c_bar = 0.5 * (c1 + c2)
    g = 0.5 * (1 - math.sqrt((c_bar ** 7) / (c_bar ** 7 + 25 ** 7)))
    a1p, a2p = (1 + g) * a1, (1 + g) * a2
    c1p, c2p = math.hypot(a1p, b1), math.hypot(a2p, b2)
    h1p = math.degrees(math.atan2(b1, a1p)) % 360 if (a1p or b1) else 0.0
    h2p = math.degrees(math.atan2(b2, a2p)) % 360 if (a2p or b2) else 0.0
    d_lp = l2 - l1
    d_cp = c2p - c1p
    if c1p * c2p == 0:
        d_hp = 0.0
    elif abs(h2p - h1p) <= 180:
        d_hp = h2p - h1p
    elif h2p - h1p > 180:
        d_hp = h2p - h1p - 360
    else:
        d_hp = h2p - h1p + 360
    d_cap_hp = 2 * math.sqrt(c1p * c2p) * math.sin(math.radians(d_hp / 2))
    l_bar = 0.5 * (l1 + l2)
    cp_bar = 0.5 * (c1p + c2p)
    if c1p * c2p == 0:
        hp_bar = h1p + h2p
    elif abs(h1p - h2p) <= 180:
        hp_bar = 0.5 * (h1p + h2p)
    elif h1p + h2p < 360:
        hp_bar = 0.5 * (h1p + h2p + 360)
    else:
        hp_bar = 0.5 * (h1p + h2p - 360)
    t = (
        1
        - 0.17 * math.cos(math.radians(hp_bar - 30))
        + 0.24 * math.cos(math.radians(2 * hp_bar))
        + 0.32 * math.cos(math.radians(3 * hp_bar + 6))
        - 0.20 * math.cos(math.radians(4 * hp_bar - 63))
    )
    sl = 1 + (0.015 * (l_bar - 50) ** 2) / math.sqrt(20 + (l_bar - 50) ** 2)
    sc = 1 + 0.045 * cp_bar
    sh = 1 + 0.015 * cp_bar * t
    d_theta = 30 * math.exp(-(((hp_bar - 275) / 25) ** 2))
    rc = 2 * math.sqrt((cp_bar ** 7) / (cp_bar ** 7 + 25 ** 7))
    rt = -math.sin(math.radians(2 * d_theta)) * rc
    return math.sqrt(
        (d_lp / sl) ** 2 + (d_cp / sc) ** 2 + (d_cap_hp / sh) ** 2
        + rt * (d_cp / sc) * (d_cap_hp / sh)
    )


def compute_iou(mask_a, mask_b):
    inter = sum(1 for a, b in zip(mask_a, mask_b) if a and b)
    union = sum(1 for a, b in zip(mask_a, mask_b) if a or b)
    return inter / float(union) if union > 0 else 0.0


def report(name, ok, detail):
    print(f"[{'PASS' if ok else 'FAIL'}] {name}: {detail}")
    return ok


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--metrics", required=True, help="JSON file of measured render metrics")
    args = p.parse_args()
    with open(args.metrics, "r", encoding="utf-8") as f:
        m = json.load(f)

    all_ok = True
    dims_ok = m.get("width") == REF_W and m.get("height") == REF_H
    all_ok &= report("ortho_size", dims_ok, f"{m.get('width')}x{m.get('height')} (expected {REF_W}x{REF_H})")

    iou = float(m.get("silhouette_iou", 0.0))
    all_ok &= report("silhouette_iou", iou >= MIN_IOU, f"{iou:.4f} (min {MIN_IOU})")

    for key, ref_hex in SECTION_1_HEX.items():
        meas_hex = m.get("colors", {}).get(key)
        if not meas_hex:
            all_ok &= report(f"color_{key}", False, "missing")
            continue
        de = delta_e2000(rgb_to_lab(hex_to_rgb(ref_hex)), rgb_to_lab(hex_to_rgb(meas_hex)))
        all_ok &= report(f"color_{key}", de <= MAX_DELTA_E, f"dE={de:.2f} (max {MAX_DELTA_E})")

    for key, (rx, ry) in EXPECTED_POINTS.items():
        pt = m.get("points", {}).get(key)
        if not pt or len(pt) != 2:
            all_ok &= report(f"pos_{key}", False, "missing")
            continue
        dx, dy = abs(pt[0] - rx), abs(pt[1] - ry)
        ok = dx <= MAX_POS_ERR and dy <= MAX_POS_ERR
        all_ok &= report(f"pos_{key}", ok, f"dx={dx:.4f}, dy={dy:.4f} (max {MAX_POS_ERR})")

    y_min = float(m.get("back_hair_y_min", 1.0))
    y_max = float(m.get("back_hair_y_max", 0.0))
    curl_count = int(m.get("back_curl_count", 0))
    back_ok = y_min <= 0.10 and y_max >= 0.91 and curl_count >= MIN_BACK_CURLS
    all_ok &= report("back_hair_coverage", back_ok, f"y={y_min:.2f}..{y_max:.2f}, curls={curl_count}")

    ear_ok = bool(m.get("ear_clearance_plus_minus_15_deg", False))
    all_ok &= report("ear_clearance", ear_ok, "clear at +/-15 deg" if ear_ok else "collision detected")

    sys.exit(0 if all_ok else 1)


if __name__ == "__main__":
    main()
