"""Generates the 128x128 Eye2Find mod icon (supersampled for clean edges)."""

from __future__ import annotations

import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter


SIZE = 128
SCALE = 4
W = SIZE * SCALE
OUT = Path(__file__).resolve().parents[1] / "src" / "main" / "resources" / "assets" / "eye2find" / "icon.png"


def lerp_color(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def rounded_mask(size, radius):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=255)
    return mask


def cubic(p0, p1, p2, p3, steps=80):
    points = []
    for i in range(steps + 1):
        t = i / steps
        mt = 1.0 - t
        x = mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1]
        points.append((x, y))
    return points


def radial_gradient(size, center, radius, inner, outer, power=1.0):
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    distance = np.sqrt((xx - center[0]) ** 2 + (yy - center[1]) ** 2) / radius
    t = np.clip(distance, 0.0, 1.0) ** power
    gradient = np.zeros((size, size, 3), dtype=np.uint8)
    for channel in range(3):
        gradient[:, :, channel] = np.clip(inner[channel] + (outer[channel] - inner[channel]) * t, 0, 255).astype(np.uint8)
    return Image.fromarray(gradient, "RGB")


def build_icon():
    # Deep ocean/teal background.
    yy, xx = np.mgrid[0:W, 0:W].astype(np.float32)
    vertical = (yy / (W - 1))[:, :, None]
    top = np.array([5, 17, 31], dtype=np.float32)
    bottom = np.array([9, 46, 45], dtype=np.float32)
    bg = top + (bottom - top) * vertical
    glow = np.exp(-(((xx - W * 0.5) ** 2 + (yy - W * 0.46) ** 2) / (W * 0.42) ** 2))[:, :, None]
    bg = np.clip(bg + glow * np.array([0, 48, 40], dtype=np.float32), 0, 255).astype(np.uint8)
    base = Image.fromarray(bg, "RGB").convert("RGBA")

    draw = ImageDraw.Draw(base, "RGBA")

    # Faint survey grid.
    grid_alpha = 22
    for i in range(1, 8):
        pos = W * i / 8
        draw.line((pos, 0, pos, W), fill=(116, 231, 204, grid_alpha), width=SCALE)
        draw.line((0, pos, W, pos), fill=(116, 231, 204, grid_alpha), width=SCALE)

    cx, cy = W * 0.50, W * 0.455
    eye_rx, eye_ry = W * 0.335, W * 0.198
    left = (cx - eye_rx, cy)
    right = (cx + eye_rx, cy)
    upper = cubic(left, (cx - eye_rx * 0.42, cy - eye_ry * 1.52), (cx + eye_rx * 0.42, cy - eye_ry * 1.52), right)
    lower = cubic(right, (cx + eye_rx * 0.42, cy + eye_ry * 1.52), (cx - eye_rx * 0.42, cy + eye_ry * 1.52), left)
    eye_polygon = upper + lower

    # Triangulation rays from two throws, converging on the eye.
    o1 = (W * 0.165, W * 0.845)
    o2 = (W * 0.835, W * 0.845)
    for origin, accent in ((o1, (255, 221, 113)), (o2, (117, 245, 226))):
        # Soft under-glow.
        draw.line((origin, (cx, cy)), fill=accent + (42,), width=11 * SCALE)
        # Dashed ray.
        total = math.hypot(cx - origin[0], cy - origin[1])
        dash, gap = 9 * SCALE, 8 * SCALE
        travelled = 24 * SCALE
        while travelled < total - 10 * SCALE:
            t0 = travelled / total
            t1 = min((travelled + dash) / total, 1.0)
            p0 = (origin[0] + (cx - origin[0]) * t0, origin[1] + (cy - origin[1]) * t0)
            p1 = (origin[0] + (cx - origin[0]) * t1, origin[1] + (cy - origin[1]) * t1)
            draw.line((p0, p1), fill=accent + (205,), width=2 * SCALE)
            travelled += dash + gap
        # Origin bead.
        r = 7 * SCALE
        draw.ellipse((origin[0] - r * 2.2, origin[1] - r * 2.2, origin[0] + r * 2.2, origin[1] + r * 2.2),
                     fill=accent + (32,))
        draw.ellipse((origin[0] - r, origin[1] - r, origin[0] + r, origin[1] + r),
                     fill=(238, 255, 249, 255), outline=accent + (255,), width=2 * SCALE)

    # Target ring behind the eye.
    ring = 71 * SCALE
    for radius, width, alpha in ((ring, 2 * SCALE, 135), (ring + 12 * SCALE, 2 * SCALE, 60)):
        draw.ellipse((cx - radius, cy - radius, cx + radius, cy + radius),
                     outline=(139, 240, 212, alpha), width=width)
    for angle in range(0, 360, 90):
        a = math.radians(angle + 45)
        r1, r2 = ring - 9 * SCALE, ring + 9 * SCALE
        draw.line((cx + math.cos(a) * r1, cy + math.sin(a) * r1, cx + math.cos(a) * r2, cy + math.sin(a) * r2),
                  fill=(201, 255, 235, 150), width=2 * SCALE)

    # Soft halo under the eye.
    halo = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(halo).polygon(eye_polygon, fill=(72, 238, 180, 210))
    halo = halo.filter(ImageFilter.GaussianBlur(18 * SCALE))
    base = Image.alpha_composite(base, halo)
    draw = ImageDraw.Draw(base, "RGBA")

    # Eye almond: clip a teal-to-lime gradient with the bezier shape.
    eye_mask = Image.new("L", (W, W), 0)
    ImageDraw.Draw(eye_mask).polygon(eye_polygon, fill=255)
    eye_gradient = radial_gradient(W, (cx - 40 * SCALE, cy - 30 * SCALE), eye_rx * 1.25,
                                   (186, 255, 176), (7, 92, 74), power=1.35).convert("RGBA")
    base.paste(eye_gradient, (0, 0), eye_mask)
    draw = ImageDraw.Draw(base, "RGBA")

    # Ender-green iris.
    iris_r = W * 0.132
    iris = radial_gradient(W, (cx - 12 * SCALE, cy - 14 * SCALE), iris_r * 1.3,
                           (247, 255, 176), (21, 137, 74), power=1.1).convert("RGBA")
    iris_mask = Image.new("L", (W, W), 0)
    ImageDraw.Draw(iris_mask).ellipse((cx - iris_r, cy - iris_r, cx + iris_r, cy + iris_r), fill=255)
    base.paste(iris, (0, 0), iris_mask)
    draw = ImageDraw.Draw(base, "RGBA")

    # Vertical slit pupil and glints.
    pupil_rx, pupil_ry = iris_r * 0.34, iris_r * 0.86
    draw.ellipse((cx - pupil_rx, cy - pupil_ry, cx + pupil_rx, cy + pupil_ry), fill=(3, 35, 31, 255))
    draw.ellipse((cx - pupil_rx * 0.58, cy - pupil_ry * 0.8, cx + pupil_rx * 0.58, cy - pupil_ry * 0.05),
                 fill=(12, 71, 50, 255))
    glint = (cx - iris_r * 0.34, cy - iris_r * 0.36)
    draw.ellipse((glint[0] - 12 * SCALE, glint[1] - 12 * SCALE, glint[0] + 12 * SCALE, glint[1] + 12 * SCALE),
                 fill=(248, 255, 238, 245))
    glint2 = (cx + iris_r * 0.37, cy + iris_r * 0.34)
    draw.ellipse((glint2[0] - 5 * SCALE, glint2[1] - 5 * SCALE, glint2[0] + 5 * SCALE, glint2[1] + 5 * SCALE),
                 fill=(232, 255, 198, 185))

    # Eyelid rims.
    draw.line(upper, fill=(204, 255, 205, 245), width=4 * SCALE, joint="curve")
    draw.line(lower, fill=(30, 155, 121, 245), width=4 * SCALE, joint="curve")
    draw.line([(left[0], left[1] - 3 * SCALE), (left[0], left[1] + 3 * SCALE)],
              fill=(232, 255, 218, 255), width=5 * SCALE)
    draw.line([(right[0], right[1] - 3 * SCALE), (right[0], right[1] + 3 * SCALE)],
              fill=(232, 255, 218, 255), width=5 * SCALE)

    # A few ender motes for life.
    for mx, my, mr, alpha in ((W * 0.14, W * 0.50, 4, 150), (W * 0.86, W * 0.42, 3, 120),
                              (W * 0.80, W * 0.62, 5, 120), (W * 0.19, W * 0.66, 3, 100)):
        draw.ellipse((mx - mr * SCALE, my - mr * SCALE, mx + mr * SCALE, my + mr * SCALE),
                     fill=(173, 255, 212, alpha))

    # Round the icon corners and give it a thin teal rim.
    mask = rounded_mask(W, 27 * SCALE)
    result = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    result.paste(base, (0, 0), mask)
    rim = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(rim).rounded_rectangle((2 * SCALE, 2 * SCALE, W - 2 * SCALE - 1, W - 2 * SCALE - 1),
                                          radius=26 * SCALE, outline=(77, 174, 157, 130), width=2 * SCALE)
    rim.putalpha(Image.composite(rim.getchannel("A"), Image.new("L", (W, W), 0), mask))
    result = Image.alpha_composite(result, rim)
    result = result.resize((SIZE, SIZE), Image.Resampling.LANCZOS)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    result.save(OUT, "PNG", optimize=True)
    print(f"Wrote {OUT} ({SIZE}x{SIZE})")


if __name__ == "__main__":
    build_icon()
