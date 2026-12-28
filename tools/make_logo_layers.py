"""Draws the drop logo of the menu as two layers: a body that is tinted in the game, and its shine, which stays white.

Usage: python3 tools/make_logo_layers.py   (writes into src/main/resources/assets/aqua/textures/gui)
"""
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'aqua', 'textures', 'gui')
SIZE, SS = 512, 3
N = SIZE * SS
yy, xx = np.mgrid[0:N, 0:N].astype(np.float64)
x = (xx + 0.5) / N * 2 - 1
y = (yy + 0.5) / N * 2 - 1

# The outline: a circle below, drawn up to a point; `half` is its half width at each height.
CY, R, TOP = 0.26, 0.60, -0.86
t = np.clip((y - TOP) / (CY - TOP), 0, 1)
upper = R * np.sin(t * np.pi / 2) ** 1.45
lower = np.sqrt(np.clip(R * R - (y - CY) ** 2, 0, None))
half = np.where(y < TOP, 0, np.where(y < CY, upper, lower))
u = np.where(half > 1e-4, x / np.maximum(half, 1e-4), 9)
inside = (np.abs(u) < 1) & (y > TOP) & (y < CY + R)

# A wave of open space runs through it.
wave = 0.40 - 0.075 * np.sin((x + 0.12) * 4.2)
gap = np.abs(y - wave) - 0.030
low = y > wave

# A round glass solid: depth from the outline, and a normal from its slope.
z = np.sqrt(np.clip(1 - u * u, 0, 1)) * np.clip(half / R, 0, 1)
gy, gx = np.gradient(z, 2 / N)
inv = 1 / np.sqrt(gx * gx * 0.36 + gy * gy * 0.36 + 1)
nx, ny, nz = -gx * 0.6 * inv, -gy * 0.6 * inv, inv
light = np.array([-0.45, -0.62, 0.64])
light /= np.linalg.norm(light)
diff = np.clip(nx * light[0] + ny * light[1] + nz * light[2], 0, 1)
rim = np.clip(1 - nz, 0, 1) ** 1.6
# Light entering at the top left gathers inside, low on the right, as in a real drop.
inner = np.exp(-(((x - 0.20) / 0.34) ** 2 + ((y - 0.20) / 0.30) ** 2))
body = 0.30 + 0.42 * diff + 0.42 * inner + 0.20 * rim
body = np.where(low, body * 0.80 + 0.06, body)
soft = lambda d, w: np.clip(0.5 - d / w, 0, 1)
edge = np.clip((1 - np.abs(u)) * half / (3.0 / N), 0, 1) * inside
cut = 1 - soft(gap, 3.0 / N)
alpha = edge * cut

half_v = np.array([light[0], light[1], light[2] + 1])
half_v /= np.linalg.norm(half_v)
spec = np.clip(nx * half_v[0] + ny * half_v[1] + nz * half_v[2], 0, 1) ** 46
window = np.exp(-((((x + 0.23) * 0.93 + (y - 0.02) * 0.36) / 0.085) ** 4 + ((-(x + 0.23) * 0.36 + (y - 0.02) * 0.93) / 0.20) ** 4))
line = np.exp(-((np.abs(u) - 0.955) / 0.030) ** 2) * (0.35 + 0.65 * np.clip(-(x + y) * 0.8 + 0.35, 0, 1))
crest = np.exp(-((gap - 0.012) / 0.010) ** 2) * low * 0.75 + np.exp(-((gap - 0.010) / 0.012) ** 2) * ~low * 0.30
shine = np.clip(0.55 * spec + 0.62 * window * ~low + 0.60 * line + crest, 0, 1) * alpha


def save(name, grey, a):
    g = (np.clip(grey, 0, 1) * 255)
    im = np.dstack([g, g, g, np.clip(a, 0, 1) * 255])
    pre = im.copy()
    pre[..., :3] *= im[..., 3:] / 255
    small = pre.reshape(SIZE, SS, SIZE, SS, 4).mean((1, 3))
    al = np.maximum(small[..., 3:], 1e-3) / 255
    small[..., :3] = np.where(small[..., 3:] > 0.5, small[..., :3] / al, 255)
    Image.fromarray(np.clip(small + 0.5, 0, 255).astype(np.uint8), 'RGBA').save(os.path.join(OUT, name), optimize=True)


save('logo_body.png', np.clip(body, 0, 1), alpha)
save('logo_shine.png', np.ones_like(body), shine)
