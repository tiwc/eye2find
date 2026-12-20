"""Generates the 128x128 Eye2Find mod icon (supersampled for clean edges).

The icon is a green Eye of Ender under a survey reticle, with two triangulation
bearings (amber from the left throw, aqua from the right) converging on it.
Run with: python tools/generate_icon.py
"""

from __future__ import annotations

import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter


SIZE = 128
SCALE = 4
W = SIZE * SCALE
OUT = Path(__file__).resolve().parents[1] / "src" / "main" / "resources" / "assets" / "eye2find" / "icon.png"


def px(value: float) -> float:
    """A pixel measurement at final 128px scale, expressed in supersampled units."""
    return value * SCALE


def u(value: float) -> float:
    """A fraction of the icon width, expressed in supersampled units."""
    return value * W


def cubic(p0, p1, p2, p3, steps=100):
    points = []
    for i in range(steps + 1):
        t = i / steps
        mt = 1.0 - t
        x = mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1]
        points.append((x, y))
    return points


def rounded_mask(size, radius):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=255)
    return mask


def radial_gradient(size, center, radius, stops, power=1.0):
    """RGB gradient with multi-stop interpolation. Stops are (position, (r, g, b))."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    t = np.clip(np.hypot(xx - center[0], yy - center[1]) / radius, 0.0, 1.0) ** power
    positions = [stop[0] for stop in stops]
    channels = [
        np.interp(t, positions, [stop[1][channel] for stop in stops])
        for channel in range(3)
    ]
    return Image.fromarray(np.clip(np.stack(channels, axis=-1), 0, 255).astype(np.uint8), "RGB").convert("RGBA")


def transparent():
    return Image.new("RGBA", (W, W), (0, 0, 0, 0))


def composite(base, layer):
    return Image.alpha_composite(base, layer)


def round_cap_line(draw, p0, p1, fill, width):
    draw.line((p0, p1), fill=fill, width=int(round(width)))
    radius = width / 2.0
    for point in (p0, p1):
        draw.ellipse((point[0] - radius, point[1] - radius, point[0] + radius, point[1] + radius), fill=fill)


def four_point_star(draw, center, radius, color):
    x, y = center
    inner = radius * 0.26
    draw.polygon(
        [(x, y - radius), (x + inner, y - inner), (x + radius, y), (x + inner, y + inner),
         (x, y + radius), (x - inner, y + inner), (x - radius, y), (x - inner, y - inner)],
        fill=color,
    )


def build_icon():
    cx, cy = u(0.500), u(0.452)

    # ---------------------------------------------------------------
    # Deep ocean/teal background with a soft central glow and vignette
    # ---------------------------------------------------------------
    yy, xx = np.mgrid[0:W, 0:W].astype(np.float32)
    vertical = (yy / (W - 1))[:, :, None]
    top = np.array([4, 14, 27], dtype=np.float32)
    bottom = np.array([7, 36, 40], dtype=np.float32)
    background = top + (bottom - top) * vertical

    glow = np.exp(-(((xx - cx) ** 2 + (yy - u(0.44)) ** 2) / (u(0.43)) ** 2))[:, :, None]
    background = background + glow * np.array([0, 50, 42], dtype=np.float32)

    radial = np.hypot(xx - cx, yy - cy) / u(0.74)
    vignette = (1.0 - 0.44 * np.clip(radial, 0.0, 1.0) ** 2)[:, :, None]
    background = np.clip(background * vignette, 0, 255).astype(np.uint8)
    base = Image.fromarray(background, "RGB").convert("RGBA")

    # Faint survey grid, fading a little toward the rounded edges.
    grid = transparent()
    grid_draw = ImageDraw.Draw(grid)
    for i in range(1, 8):
        pos = W * i / 8
        grid_draw.line((pos, 0, pos, W), fill=(124, 232, 210, 24), width=int(px(1.0)))
        grid_draw.line((0, pos, W, pos), fill=(124, 232, 210, 24), width=int(px(1.0)))
    grid_array = np.array(grid, dtype=np.float32)
    grid_array[:, :, 3] *= np.clip(1.05 - 0.55 * radial, 0.0, 1.0)
    base = composite(base, Image.fromarray(grid_array.astype(np.uint8), "RGBA"))

    # ---------------------------------------------------------------
    # Target reticle behind the eye
    # ---------------------------------------------------------------
    reticle = transparent()
    rd = ImageDraw.Draw(reticle)
    ring_radius = u(0.372)
    rd.ellipse(
        (cx - ring_radius, cy - ring_radius, cx + ring_radius, cy + ring_radius),
        outline=(140, 242, 216, 72),
        width=int(px(1.3)),
    )
    for angle_degrees in (45, 135, 225, 315):
        angle = math.radians(angle_degrees)
        inner = ring_radius - px(4.0)
        outer = ring_radius + px(4.5)
        rd.line(
            (cx + math.cos(angle) * inner, cy + math.sin(angle) * inner,
             cx + math.cos(angle) * outer, cy + math.sin(angle) * outer),
            fill=(206, 255, 238, 120),
            width=int(px(1.5)),
        )
    base = composite(base, reticle)

    # ---------------------------------------------------------------
    # Triangulation bearings from two throw points
    # ---------------------------------------------------------------
    origins = (
        ((u(0.170), u(0.845)), (255, 207, 96)),
        ((u(0.830), u(0.845)), (104, 242, 221)),
    )
    target = (cx, cy)

    bearing_glow = transparent()
    for origin, accent in origins:
        ImageDraw.Draw(bearing_glow).line((origin, target), fill=accent + (88,), width=int(px(10)))
    base = composite(base, bearing_glow.filter(ImageFilter.GaussianBlur(px(6.5))))

    bearings = transparent()
    bd = ImageDraw.Draw(bearings)
    for origin, accent in origins:
        total = math.hypot(target[0] - origin[0], target[1] - origin[1])
        dash = px(7.2)
        gap = px(5.2)
        travelled = px(12.0)
        while travelled < total - px(4.0):
            end = min(travelled + dash, total - px(4.0))
            t0 = travelled / total
            t1 = end / total
            p0 = (origin[0] + (target[0] - origin[0]) * t0, origin[1] + (target[1] - origin[1]) * t0)
            p1 = (origin[0] + (target[0] - origin[0]) * t1, origin[1] + (target[1] - origin[1]) * t1)
            round_cap_line(bd, p0, p1, accent + (230,), px(2.4))
            travelled += dash + gap
    base = composite(base, bearings)

    # Throw-point markers: dark coin, bright rim, small pearl centre.
    marker_glow = transparent()
    for origin, accent in origins:
        radius = px(13)
        ImageDraw.Draw(marker_glow).ellipse(
            (origin[0] - radius, origin[1] - radius, origin[0] + radius, origin[1] + radius),
            fill=accent + (62,),
        )
    base = composite(base, marker_glow.filter(ImageFilter.GaussianBlur(px(7.0))))

    markers = transparent()
    md = ImageDraw.Draw(markers)
    for origin, accent in origins:
        radius = px(8.4)
        md.ellipse(
            (origin[0] - radius, origin[1] - radius, origin[0] + radius, origin[1] + radius),
            fill=(7, 27, 35, 255),
            outline=accent + (255,),
            width=int(px(2.4)),
        )
        inner = px(2.9)
        md.ellipse(
            (origin[0] - inner, origin[1] - inner, origin[0] + inner, origin[1] + inner),
            fill=(244, 255, 246, 250),
        )
    base = composite(base, markers)

    # A few quiet motes in the open background; no clutter near the eye.
    sparkles = transparent()
    sd = ImageDraw.Draw(sparkles)
    four_point_star(sd, (u(0.205), u(0.185)), px(4.8), (200, 255, 227, 195))
    four_point_star(sd, (u(0.805), u(0.225)), px(3.6), (255, 227, 154, 175))
    sd.ellipse((u(0.116) - px(1.7), u(0.470) - px(1.7), u(0.116) + px(1.7), u(0.470) + px(1.7)),
               fill=(180, 255, 230, 130))
    sd.ellipse((u(0.892) - px(1.4), u(0.565) - px(1.4), u(0.892) + px(1.4), u(0.565) + px(1.4)),
               fill=(180, 255, 230, 110))
    base = composite(base, sparkles)

    # ---------------------------------------------------------------
    # Eye geometry (almond with pointed tear-duct corners)
    # ---------------------------------------------------------------
    eye_rx, eye_ry = u(0.342), u(0.186)
    left = (cx - eye_rx, cy)
    right = (cx + eye_rx, cy)
    upper = cubic(left, (cx - eye_rx * 0.44, cy - eye_ry * 1.72),
                  (cx + eye_rx * 0.44, cy - eye_ry * 1.72), right)
    lower = cubic(right, (cx + eye_rx * 0.44, cy + eye_ry * 1.72),
                  (cx - eye_rx * 0.44, cy + eye_ry * 1.72), left)
    eye_polygon = upper + lower

    eye_mask = Image.new("L", (W, W), 0)
    ImageDraw.Draw(eye_mask).polygon(eye_polygon, fill=255)

    # Drop shadow under the eye.
    shadow = transparent()
    ImageDraw.Draw(shadow).polygon([(x, y + px(4.5)) for x, y in eye_polygon], fill=(0, 12, 17, 145))
    base = composite(base, shadow.filter(ImageFilter.GaussianBlur(px(5.5))))

    # Soft ender-green halo.
    halo = transparent()
    ImageDraw.Draw(halo).polygon(eye_polygon, fill=(60, 235, 166, 165))
    base = composite(base, halo.filter(ImageFilter.GaussianBlur(px(11.0))))

    # Ender-green almond, brightest near the brow/iris.
    eye_gradient = radial_gradient(
        W,
        (cx - u(0.062), cy - u(0.058)),
        eye_rx * 1.28,
        [
            (0.00, (228, 255, 186)),
            (0.28, (158, 249, 160)),
            (0.52, (62, 210, 141)),
            (0.76, (16, 143, 110)),
            (0.92, (5, 88, 78)),
            (1.00, (3, 62, 63)),
        ],
        power=1.10,
    )
    base.paste(eye_gradient, (0, 0), eye_mask)
    draw = ImageDraw.Draw(base, "RGBA")

    # Iris with a luminous lime core and emerald edge.
    iris_r = u(0.148)
    icx, icy = cx, cy + u(0.006)
    iris_gradient = radial_gradient(
        W,
        (icx - u(0.034), icy - u(0.040)),
        iris_r * 1.26,
        [
            (0.00, (255, 255, 204)),
            (0.26, (240, 255, 142)),
            (0.52, (169, 248, 108)),
            (0.76, (54, 196, 101)),
            (0.91, (13, 116, 83)),
            (1.00, (4, 68, 60)),
        ],
        power=1.08,
    )
    iris_mask = Image.new("L", (W, W), 0)
    ImageDraw.Draw(iris_mask).ellipse((icx - iris_r, icy - iris_r, icx + iris_r, icy + iris_r), fill=255)
    base.paste(iris_gradient, (0, 0), iris_mask)
    draw = ImageDraw.Draw(base, "RGBA")

    # Iris rim rings for definition at small sizes.
    draw.ellipse((icx - iris_r, icy - iris_r, icx + iris_r, icy + iris_r),
                 outline=(4, 55, 46, 185), width=int(px(1.8)))
    inner_ring = iris_r * 0.84
    draw.ellipse((icx - inner_ring, icy - inner_ring, icx + inner_ring, icy + inner_ring),
                 outline=(246, 255, 190, 64), width=int(px(1.2)))

    # Vertical slit pupil, the signature of an Eye of Ender.
    pupil_rx, pupil_ry = iris_r * 0.285, iris_r * 0.86
    draw.ellipse((icx - pupil_rx, icy - pupil_ry, icx + pupil_rx, icy + pupil_ry),
                 fill=(2, 22, 24, 255))
    draw.ellipse((icx - pupil_rx * 0.5, icy - pupil_ry * 0.78, icx + pupil_rx * 0.5, icy - pupil_ry * 0.12),
                 fill=(11, 55, 46, 200))

    # Glints: one crisp highlight and a small bounce light.
    glint = (icx - iris_r * 0.45, icy - iris_r * 0.48)
    gr = iris_r * 0.245
    draw.ellipse((glint[0] - gr, glint[1] - gr, glint[0] + gr, glint[1] + gr),
                 fill=(255, 255, 246, 250))
    glint2 = (icx + iris_r * 0.43, icy + iris_r * 0.38)
    gr2 = iris_r * 0.105
    draw.ellipse((glint2[0] - gr2, glint2[1] - gr2, glint2[0] + gr2, glint2[1] + gr2),
                 fill=(235, 255, 214, 205))
    # Thin crescent catch-light on the upper-left iris.
    arc_r = iris_r * 0.72
    draw.arc((icx - arc_r, icy - arc_r, icx + arc_r, icy + arc_r), start=200, end=250,
             fill=(255, 255, 232, 105), width=int(px(1.4)))

    # Eyelid rims: dark outline, bright upper lid, deeper lower lid, corner tips.
    for rim in (upper, lower):
        draw.line(rim, fill=(2, 40, 38, 225), width=int(px(7.4)), joint="curve")
    draw.line(upper, fill=(222, 255, 196, 250), width=int(px(4.2)), joint="curve")
    draw.line(lower, fill=(36, 172, 131, 250), width=int(px(4.0)), joint="curve")
    # A soft highlight just inside the upper lid gives the eye some volume.
    draw.line([(x, y + px(2.7)) for x, y in upper], fill=(248, 255, 214, 56), width=int(px(1.8)), joint="curve")
    for tip in (left, right):
        draw.ellipse((tip[0] - px(3.2), tip[1] - px(3.2), tip[0] + px(3.2), tip[1] + px(3.2)),
                     fill=(238, 255, 218, 255))

    # ---------------------------------------------------------------
    # Rounded-square mask, thin double rim
    # ---------------------------------------------------------------
    mask = rounded_mask(W, px(27))
    result = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    result.paste(base, (0, 0), mask)

    rim = transparent()
    rdraw = ImageDraw.Draw(rim)
    rdraw.rounded_rectangle(
        (px(1.2), px(1.2), W - px(1.2) - 1, W - px(1.2) - 1),
        radius=px(26.0),
        outline=(2, 24, 31, 190),
        width=int(px(2.2)),
    )
    rdraw.rounded_rectangle(
        (px(3.1), px(3.1), W - px(3.1) - 1, W - px(3.1) - 1),
        radius=px(24.0),
        outline=(150, 241, 218, 105),
        width=int(px(1.4)),
    )
    rim.putalpha(Image.composite(rim.getchannel("A"), Image.new("L", (W, W), 0), mask))
    result = composite(result, rim)

    result = result.resize((SIZE, SIZE), Image.Resampling.LANCZOS)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    result.save(OUT, "PNG", optimize=True)
    print(f"Wrote {OUT} ({SIZE}x{SIZE})")


if __name__ == "__main__":
    build_icon()
