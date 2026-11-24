#!/usr/bin/env python3
"""Draws Velvet's own neutral frame for the subtitle style page's preview, shown when nothing has been watched yet: a
defocused night scene (a dusk sky, a wet street, out-of-focus lights), Velvet's own picture with no licence to carry.

Pure Python (no imaging library) and deterministic: it writes a PNG with zlib, which cwebp turns into the bundled WebP.

    python3 -I tools/draw-subtitle-preview-frame.py frame.png
    cwebp -q 80 frame.png -o feature/settings/src/main/res/drawable-nodpi/subtitle_preview_frame.webp
"""
import math
import random
import struct
import sys
import zlib

W, H = 720, 392
random.seed(7)

# Out-of-focus lights: x, y, radius, colour, strength.
LIGHTS = [
    (96, 118, 34, (255, 196, 128), 0.55),
    (182, 92, 18, (255, 220, 170), 0.45),
    (268, 128, 26, (150, 190, 255), 0.35),
    (402, 84, 14, (255, 236, 200), 0.5),
    (470, 140, 42, (255, 170, 110), 0.40),
    (590, 104, 22, (170, 210, 255), 0.40),
    (664, 70, 30, (255, 210, 150), 0.50),
    (330, 52, 12, (255, 240, 220), 0.35),
]
# Their reflections in the wet street, long and soft.
REFLECTIONS = [(x, 300 + (y - 100) * 0.4, r * 1.3, c, s * 0.35) for (x, y, r, c, s) in LIGHTS]


def lerp(a, b, t):
    return a + (b - a) * t


def ground(y):
    """The scene without its lights: a deep blue dusk to a warm dark street, a soft horizon at 62 %."""
    t = y / (H - 1)
    sky = (lerp(34, 26, t), lerp(42, 30, t), lerp(58, 40, t))
    street = (lerp(36, 20, t), lerp(33, 18, t), lerp(31, 18, t))
    k = smooth(0.5, 0.78, t)
    return tuple(lerp(sky[i], street[i], k) for i in range(3))


def smooth(a, b, t):
    k = min(1.0, max(0.0, (t - a) / (b - a)))
    return k * k * (3 - 2 * k)


def light(x, y, sources, stretch_y=1.0):
    add = [0.0, 0.0, 0.0]
    for lx, ly, r, colour, strength in sources:
        dx = (x - lx) / r
        dy = (y - ly) / (r * stretch_y)
        d2 = dx * dx + dy * dy
        if d2 > 9:
            continue
        g = strength * math.exp(-d2 / 1.6)
        for i in range(3):
            add[i] += colour[i] * g
    return add


def main(out):
    rows = []
    for y in range(H):
        base = ground(y)
        row = bytearray([0])
        for x in range(W):
            lit = light(x, y, LIGHTS)
            fade = smooth(0.52, 0.74, y / (H - 1))
            ref = [c * fade for c in light(x, y, REFLECTIONS, stretch_y=2.4)] if fade > 0 else (0, 0, 0)
            grain = random.gauss(0, 3.2)
            for i in range(3):
                v = base[i] + lit[i] + ref[i] + grain
                row.append(max(0, min(255, int(v))))
        rows.append(bytes(row))
    raw = b"".join(rows)

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(out, "wb") as f:
        f.write(png)


if __name__ == "__main__":
    main(sys.argv[1])
