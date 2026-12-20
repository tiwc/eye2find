"""Generates the 128x128 Eye2Find mod icon.

The icon is a hand-built, flat pixel badge around Minecraft's actual 16x16 Eye
of Ender item texture (`tools/icon_assets/ender_eye.png`, extracted from the
Minecraft Java 1.21.11 client). The sprite is scaled 3x with nearest-neighbour
into a 64x64 grid; the finished badge is then upscaled 2x to 128x128, so every
pixel stays crisp.

The badge layout — flat two-tone background, amber/aqua triangulation bearings,
throw-point gems, border and the 1px dark sprite outline — is original artwork
and deliberately uses no gradients, glows, blurs, or sparkles.

The Minecraft texture remains the property of Mojang Studios / Microsoft and
is not covered by Eye2Find's MIT licence; see README "Icon credit".

Run with: python tools/generate_icon.py
"""

from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw


HERE = Path(__file__).resolve().parent
SRC = HERE / "icon_assets" / "ender_eye.png"
OUT = HERE.parent / "src" / "main" / "resources" / "assets" / "eye2find" / "icon.png"


def rounded_mask(size: int, radius: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=255)
    return mask


def build_icon() -> None:
    if not SRC.is_file():
        raise FileNotFoundError(f"Missing vanilla Eye of Ender texture: {SRC}")

    # Work on a 64x64 pixel grid; the final image is a 2x nearest-neighbour upscale.
    badge = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    draw = ImageDraw.Draw(badge)

    # Flat badge, darker bottom strip, and a 2px inner border.
    draw.rounded_rectangle((0, 0, 63, 63), radius=10, fill="#123B38")
    draw.rectangle((0, 50, 63, 63), fill="#0C2E30")
    draw.line((10, 50, 53, 50), fill="#204D47", width=2)
    draw.rounded_rectangle((2, 2, 61, 61), radius=8, outline="#2E625B", width=2)

    # Two flat triangulation bearings from the throw points toward the eye.
    left_origin = (10, 53)
    right_origin = (54, 53)
    target = (32, 26)
    draw.line((left_origin, target), fill="#D4A34F", width=2)
    draw.line((right_origin, target), fill="#58AFA4", width=2)

    # Throw-point gems: dark pixel block, accent square, cream centre.
    for origin, accent in ((left_origin, "#E8B65A"), (right_origin, "#70C8BC")):
        draw.rounded_rectangle(
            (origin[0] - 5, origin[1] - 5, origin[0] + 5, origin[1] + 5),
            radius=2,
            fill="#082427",
        )
        draw.rectangle((origin[0] - 3, origin[1] - 3, origin[0] + 3, origin[1] + 3), fill=accent)
        draw.rectangle((origin[0] - 1, origin[1] - 1, origin[0] + 1, origin[1] + 1), fill="#FFF4CE")

    # The actual 16x16 vanilla sprite, enlarged 3x without smoothing.
    source = Image.open(SRC).convert("RGBA")
    if source.size != (16, 16):
        raise ValueError(f"Expected a 16x16 Eye of Ender texture, got {source.size}")
    eye = source.resize((48, 48), Image.Resampling.NEAREST)
    position = (7, 0)

    # Add a 1px dark silhouette around the sprite's opaque pixels so the orb
    # separates cleanly from the dark badge. Still flat pixel art, no glow.
    alpha = np.array(eye.getchannel("A"))
    opaque = alpha > 0
    silhouette = opaque.copy()
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dx == 0 and dy == 0:
                continue
            shifted = np.zeros_like(opaque)
            ys = slice(max(0, dy), 48 + min(0, dy))
            xs = slice(max(0, dx), 48 + min(0, dx))
            ys0 = slice(max(0, -dy), 48 + min(0, -dy))
            xs0 = slice(max(0, -dx), 48 + min(0, -dx))
            shifted[ys, xs] = opaque[ys0, xs0]
            silhouette |= shifted
    outline = Image.new("RGBA", (48, 48), (7, 28, 31, 0))
    outline.putalpha(Image.fromarray((silhouette * 255).astype(np.uint8)))
    badge.alpha_composite(outline, position)
    draw = ImageDraw.Draw(badge)
    badge.alpha_composite(eye, position)

    # Round the corners on the 64px grid, then upscale 2x with no filtering.
    result = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    result.paste(badge, (0, 0), rounded_mask(64, 10))
    result = result.resize((128, 128), Image.Resampling.NEAREST)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    result.save(OUT, "PNG", optimize=True)
    print(f"Wrote {OUT} ({result.width}x{result.height})")


if __name__ == "__main__":
    build_icon()
