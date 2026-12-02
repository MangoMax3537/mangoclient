#!/usr/bin/env python3
"""
Generates the built-in skyboxes of MangoConfig's Custom Sky.

Every sky is a function of direction, sampled onto the six faces of a cube,
so the faces meet without seams. Output layout (3 x 2 faces), the same one
players use for their own skies in config/mangoconfig/skies:

    +-------+-------+-------+
    | down  |  up   | north |
    +-------+-------+-------+
    | south | west  | east  |
    +-------+-------+-------+

Each face is drawn as seen from inside the cube, upright for the four sides;
up and down have north at the top of the image.

    python3 tools/gen-skies.py [face size, default 512]
"""
import os
import sys

import numpy as np
from PIL import Image

SIZE = int(sys.argv[1]) if len(sys.argv) > 1 else 512
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'world', 'w1', 'resources', 'assets', 'mangoconfig', 'textures', 'sky')

# centre, right, up of each face; minecraft axes: +x east, +y up, +z south
FACES = {
    'down':  ((0, -1, 0), (1, 0, 0), (0, 0, -1)),
    'up':    ((0, 1, 0), (1, 0, 0), (0, 0, -1)),
    'north': ((0, 0, -1), (1, 0, 0), (0, 1, 0)),
    'south': ((0, 0, 1), (-1, 0, 0), (0, 1, 0)),
    'west':  ((-1, 0, 0), (0, 0, -1), (0, 1, 0)),
    'east':  ((1, 0, 0), (0, 0, 1), (0, 1, 0)),
}
LAYOUT = [['down', 'up', 'north'], ['south', 'west', 'east']]


def face_dirs(name):
    c, r, u = (np.array(v, dtype=np.float64) for v in FACES[name])
    t = (np.arange(SIZE) + 0.5) / SIZE * 2 - 1
    uu, vv = np.meshgrid(t, -t)  # u to the right, v upwards
    d = c[None, None, :] + uu[..., None] * r + vv[..., None] * u
    return d / np.linalg.norm(d, axis=-1, keepdims=True)


# --- noise ------------------------------------------------------------------

def _hash(ix, iy, iz, seed):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 144269504) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFFFF) / float(0xFFFFFF)


def value_noise(p, seed=0):
    f = np.floor(p)
    i = f.astype(np.int64)
    t = p - f
    t = t * t * (3 - 2 * t)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (t[..., 0] if dx else 1 - t[..., 0]) * (t[..., 1] if dy else 1 - t[..., 1]) * (t[..., 2] if dz else 1 - t[..., 2])
                out = out + w * _hash(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz, seed)
    return out


def fbm(p, octaves=5, seed=0, lac=2.0, gain=0.5):
    s, a, norm = 0, 1.0, 0
    for o in range(octaves):
        s = s + a * value_noise(p * (lac ** o), seed + o * 17)
        norm += a
        a *= gain
    return s / norm


def stars(d, density, seed=1, scale=180.0, size=0.55):
    """Point stars: one candidate per cell of a 3D grid on the sphere."""
    p = d * scale
    cell = np.floor(p)
    ci = cell.astype(np.int64)
    present = _hash(ci[..., 0], ci[..., 1], ci[..., 2], seed) < density
    off = np.stack([_hash(ci[..., 0], ci[..., 1], ci[..., 2], seed + k) for k in (11, 12, 13)], -1) * 0.6 + 0.2
    dist = np.linalg.norm(p - (cell + off), axis=-1)
    bright = _hash(ci[..., 0], ci[..., 1], ci[..., 2], seed + 7) ** 3
    glow = np.clip(1 - dist / size, 0, 1) ** 2
    temp = _hash(ci[..., 0], ci[..., 1], ci[..., 2], seed + 9)
    col = np.stack([0.8 + 0.2 * temp, 0.85 + 0.05 * temp, 1.0 - 0.25 * temp], -1)
    return (present * glow * (0.35 + 0.65 * bright))[..., None] * col


def mix(a, b, t):
    t = np.clip(np.asarray(t, dtype=np.float64), 0, 1)
    if t.ndim > 0 and t.shape[-1] != 3:
        t = t[..., None]
    return a * (1 - t) + b * t


def hexc(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)])


def gradient(d, stops):
    """Vertical gradient by elevation, stops as (elevation -1..1, colour)."""
    y = d[..., 1]
    out = np.zeros(d.shape)
    out[:] = hexc(stops[0][1])
    for (y0, c0), (y1, c1) in zip(stops, stops[1:]):
        t = np.clip((y - y0) / (y1 - y0), 0, 1)
        out = np.where(((y >= y0))[..., None], mix(hexc(c0), hexc(c1), t), out)
    return out


def disc(d, centre, radius, soft=0.004):
    c = np.array(centre, dtype=np.float64)
    c /= np.linalg.norm(c)
    ang = np.arccos(np.clip(d @ c, -1, 1))
    return np.clip((radius - ang) / soft, 0, 1), ang


def direction(azimuth_deg, elevation_deg):
    """Compass azimuth (0 north, 90 east) and elevation to a vector."""
    a, e = np.radians(azimuth_deg), np.radians(elevation_deg)
    return (np.sin(a) * np.cos(e), np.sin(e), -np.cos(a) * np.cos(e))


# --- the skies --------------------------------------------------------------

def starry_night(d):
    col = gradient(d, [(-1, '#0a0f1e'), (0, '#1d2c52'), (0.25, '#0d1430'), (1, '#03040b')])
    # the milky way: a tilted band of mottled light
    n = np.array([0.35, 0.55, 0.76]); n /= np.linalg.norm(n)
    band = np.exp(-((d @ n) / 0.17) ** 2)
    cloud = fbm(d * 6, 6, 3)
    dust = fbm(d * 14, 4, 9)
    col = col + band[..., None] * (cloud ** 2)[..., None] * hexc('#b9c4ff') * 0.55
    col = col - band[..., None] * np.clip(dust - 0.55, 0, 1)[..., None] * 0.9 * 0.25
    col = col + stars(d, 0.08) + stars(d, 0.5, 5, 420.0, 0.5) * 0.5 + band[..., None] * stars(d, 0.9, 8, 700.0, 0.45) * 0.6
    return col


def nebula(d):
    col = gradient(d, [(-1, '#05020c'), (1, '#07030f')])
    w = d + 0.35 * np.stack([fbm(d * 2 + k, 4, 20 + k) for k in range(3)], -1)
    a = fbm(w * 2.2, 6, 31)
    b = fbm(w * 3.1 + 7, 6, 41)
    neb = np.clip(a - 0.42, 0, 1) * 2.4
    col = col + (neb ** 1.6)[..., None] * mix(hexc('#ff3fb4'), hexc('#3f6bff'), b)
    col = col + (np.clip(b - 0.55, 0, 1) * 3)[..., None] ** 2 * hexc('#3ef2ff') * 0.6
    col = col + stars(d, 0.12) + stars(d, 0.6, 5, 420.0, 0.5) * 0.6
    return col


def aurora(d):
    col = gradient(d, [(-1, '#020812'), (0, '#0b2233'), (0.3, '#061423'), (1, '#02050c')])
    col = col + stars(d, 0.07) + stars(d, 0.4, 5, 420.0, 0.5) * 0.4
    az = np.arctan2(d[..., 0], -d[..., 2])
    elev = np.arcsin(np.clip(d[..., 1], -1, 1))
    for k, (base, amp, freq, phase, c1, c2) in enumerate([
            (0.30, 0.10, 3, 0.0, '#3dff9a', '#9b4dff'),
            (0.42, 0.08, 5, 1.7, '#36ffd0', '#ff4dd8'),
            (0.22, 0.06, 2, 4.1, '#5dff6a', '#4d8bff')]):
        curve = base + amp * np.sin(az * freq + phase) + 0.05 * (fbm(np.stack([np.cos(az), np.sin(az), np.zeros_like(az)], -1) * 3 + k, 3, 60 + k) - 0.5)
        h = elev - curve
        curtain = np.where(h > 0, np.exp(-h / 0.16), np.exp(h / 0.015))
        streaks = 0.55 + 0.45 * value_noise(np.stack([az * 60, np.zeros_like(az), np.full_like(az, k * 3.0)], -1), 70 + k)
        strength = curtain * streaks * np.clip(1 - np.abs(elev - 0.45) / 0.6, 0, 1)
        colour = mix(hexc(c1), hexc(c2), np.clip(h / 0.35, 0, 1))
        col = col + (strength * 0.85)[..., None] * colour
    return col


def synthwave(d):
    col = gradient(d, [(-1, '#12001f'), (0, '#ff3c8a'), (0.12, '#a41d8c'), (0.45, '#3a0a5e'), (1, '#0c0220')])
    col = col + stars(d, 0.06) * np.clip(d[..., 1] * 3, 0, 1)[..., None]
    # the striped sun, sitting on the northern horizon
    sun, ang = disc(d, direction(0, 12), np.radians(16), 0.003)
    y = d[..., 1]
    stripes = np.where(y < np.sin(np.radians(12)), (np.sin(y * 260) > (0.6 - (np.sin(np.radians(12)) - y) * 9)), True)
    sun = sun * stripes * (y > 0)
    sun_col = mix(hexc('#ffe66b'), hexc('#ff2e88'), np.clip((np.sin(np.radians(28)) - y) / 0.5, 0, 1))
    glow = np.exp(-ang / 0.35) * 0.45
    col = col + glow[..., None] * hexc('#ff4fa0')
    col = mix(col, sun_col, sun)
    # a neon grid below the horizon
    below = y < 0
    g = np.where(below, 1, 0)
    px = d[..., 0] / np.maximum(-y, 0.02)
    pz = d[..., 2] / np.maximum(-y, 0.02)
    lines = (np.abs(np.sin(px * 3.1)) < 0.06) | (np.abs(np.sin(pz * 3.1)) < 0.06)
    fade = np.clip(-y * 3, 0, 1)
    col = np.where((below & lines)[..., None], mix(col, hexc('#ff3cf0'), 0.8 * fade), col)
    return col


def sunset(d):
    col = gradient(d, [(-1, '#3b1d2c'), (0, '#ff8a4c'), (0.08, '#ff6f61'), (0.3, '#b9457a'), (0.7, '#3f2a6b'), (1, '#1e1b46')])
    sun, ang = disc(d, direction(270, 4), np.radians(3.2), 0.004)
    col = col + (np.exp(-ang / 0.25) * 0.6)[..., None] * hexc('#ffb36b')
    col = mix(col, hexc('#fff1c9'), sun)
    clouds = fbm(np.stack([d[..., 0] / np.maximum(d[..., 1] + 0.12, 0.05), d[..., 1] * 3, d[..., 2] / np.maximum(d[..., 1] + 0.12, 0.05)], -1) * 0.8, 6, 90)
    c = np.clip((clouds - 0.52) * 3.5, 0, 1) * (d[..., 1] > -0.02) * np.clip(1.2 - d[..., 1] * 1.6, 0, 1)
    lit = mix(hexc('#ffcf9e'), hexc('#ff6f9e'), np.clip(ang / 2.4, 0, 1))
    col = mix(col, lit * 0.9, c * 0.85)
    return col


def blood_moon(d):
    col = gradient(d, [(-1, '#0d0204'), (0, '#3a0507'), (0.3, '#1a0204'), (1, '#060102')])
    st = stars(d, 0.07)
    col = col + st * hexc('#ffb0b0')
    moon, ang = disc(d, direction(90, 28), np.radians(9), 0.004)
    craters = fbm(d * 40, 5, 120)
    moon_col = mix(hexc('#ff3b2f'), hexc('#7a0d0a'), np.clip((craters - 0.35) * 2.2, 0, 1))
    col = col + (np.exp(-np.maximum(ang - np.radians(9), 0) / 0.18) * 0.55)[..., None] * hexc('#ff2a1a')
    col = mix(col, moon_col, moon)
    haze = fbm(d * 3, 4, 130)
    col = col + (np.clip(haze - 0.55, 0, 1) * np.clip(1 - np.abs(d[..., 1]) * 2, 0, 1))[..., None] * hexc('#ff2a1a') * 0.5
    return col


def deep_space(d):
    col = np.zeros(d.shape) + hexc('#010103')
    col = col + stars(d, 0.15) * 1.2 + stars(d, 0.7, 5, 420.0, 0.5) * 0.7 + stars(d, 0.9, 6, 900.0, 0.45) * 0.4
    dust = fbm(d * 2.5, 6, 150)
    col = col + (np.clip(dust - 0.5, 0, 1) * 1.4)[..., None] ** 2 * hexc('#4b6bff') * 0.5
    # a ringed planet
    centre = np.array(direction(200, 35)); centre /= np.linalg.norm(centre)
    planet, ang = disc(d, centre, np.radians(14), 0.003)
    light = np.array(direction(140, 50)); light /= np.linalg.norm(light)
    shade = np.clip((d - centre) @ light * 9 + 0.35, 0.05, 1)
    bands = 0.5 + 0.5 * np.sin((d @ np.array([0.2, 0.95, 0.2])) * 160 + fbm(d * 30, 3, 160) * 4)
    planet_col = mix(hexc('#d9a066'), hexc('#8a4f2b'), bands) * shade[..., None]
    col = mix(col, planet_col, planet)
    # and a small grey moon beside it
    moon, mang = disc(d, direction(225, 22), np.radians(3), 0.003)
    mshade = np.clip((d - np.array(direction(225, 22))) @ light * 30 + 0.4, 0.08, 1)
    col = mix(col, hexc('#b8b8c4')[None, None, :] * mshade[..., None], moon)
    return col


def pastel(d):
    col = gradient(d, [(-1, '#c9b8e8'), (0, '#ffd6e8'), (0.2, '#cfe3ff'), (1, '#8fbaff')])
    flat = np.stack([d[..., 0] / np.maximum(d[..., 1] + 0.1, 0.06), d[..., 2] / np.maximum(d[..., 1] + 0.1, 0.06)], -1)
    p = np.stack([flat[..., 0], np.zeros_like(flat[..., 0]), flat[..., 1]], -1) * 0.7
    clouds = fbm(p, 6, 200)
    c = np.clip((clouds - 0.5) * 4, 0, 1) * (d[..., 1] > 0) * np.clip(d[..., 1] * 8, 0, 1)
    tone = mix(hexc('#ffffff'), hexc('#ffc9e3'), np.clip(1 - d[..., 1] * 2, 0, 1))
    col = mix(col, tone, c * 0.9)
    return col


SKIES = {
    'starry_night': starry_night,
    'nebula': nebula,
    'aurora': aurora,
    'synthwave': synthwave,
    'sunset': sunset,
    'blood_moon': blood_moon,
    'deep_space': deep_space,
    'pastel': pastel,
}


def render(fn):
    sheet = np.zeros((SIZE * 2, SIZE * 3, 3))
    for row, names in enumerate(LAYOUT):
        for col, name in enumerate(names):
            sheet[row * SIZE:(row + 1) * SIZE, col * SIZE:(col + 1) * SIZE] = fn(face_dirs(name))
    # a little ordered dither so the gradients do not band
    noise = (np.random.default_rng(1).random(sheet.shape[:2]) - 0.5) / 255 * (sheet.mean(-1) < 0.25)
    return np.clip(sheet + noise[..., None], 0, 1)


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    only = sys.argv[2:] or SKIES.keys()
    for name in only:
        img = (render(SKIES[name]) * 255 + 0.5).astype(np.uint8)
        path = os.path.join(OUT, name + '.png')
        Image.fromarray(img, 'RGB').save(path, optimize=True)
        # the horizon colour, for the fog to blend into
        hz = img[SIZE + SIZE // 2 - SIZE // 16: SIZE + SIZE // 2, :, :].reshape(-1, 3).mean(0).astype(int)
        print(f'{name}: {os.path.getsize(path) // 1024} KB, horizon #{hz[0]:02x}{hz[1]:02x}{hz[2]:02x}')
