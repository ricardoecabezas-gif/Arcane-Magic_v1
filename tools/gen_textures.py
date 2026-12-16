"""Genera todas las texturas del mod (items, GUI de la rueda, círculos mágicos, impact frames)."""
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = sys.argv[1]          # .../assets/celestialstaff/textures
REF = sys.argv[2]           # Baculo_Crafteo.png
ITEM = os.path.join(ROOT, 'item')
GUI = os.path.join(ROOT, 'gui')
ENT = os.path.join(ROOT, 'entity')
for d in (ITEM, GUI, ENT):
    os.makedirs(d, exist_ok=True)

TAU = math.pi * 2


# =============================================================== items copiados de la imagen del crafteo
def pixelize(src, box, n=16):
    x0, y0, x1, y1 = box
    a = np.array(src).astype(float)
    out = np.zeros((n, n, 4), np.uint8)
    cw = (x1 - x0) / n
    ch = (y1 - y0) / n
    for j in range(n):
        for i in range(n):
            cx = x0 + (i + .5) * cw
            cy = y0 + (j + .5) * ch
            reg = a[int(cy - ch * .25):int(cy + ch * .25) + 1, int(cx - cw * .25):int(cx + cw * .25) + 1].reshape(-1, 3)
            c = np.median(reg, 0)
            if np.abs(c - 129).sum() < 45:
                continue
            out[j, i, :3] = c
            out[j, i, 3] = 255
    return out


def drop_isolated(a):
    n = a.shape[0]
    for j in range(n):
        for i in range(n):
            if a[j, i, 3] == 0:
                continue
            nb = 0
            for dj in (-1, 0, 1):
                for di in (-1, 0, 1):
                    if (dj or di) and 0 <= j + dj < n and 0 <= i + di < n and a[j + dj, i + di, 3]:
                        nb += 1
            if nb <= 1:
                a[j, i, 3] = 0
    return a


ref = Image.open(REF).convert('RGB')
staff = drop_isolated(pixelize(ref, (958, 540, 1196, 778)))
heart = drop_isolated(pixelize(ref, (318, 388, 510, 580)))
rod = pixelize(ref, (318, 592, 510, 784))
# borde blanco del slot que se coló abajo en la vara
for i in range(16):
    if rod[15, i, 3] and rod[15, i, :3].mean() > 170:
        rod[15, i, 3] = 0
rod = drop_isolated(rod)
Image.fromarray(staff, 'RGBA').save(os.path.join(ITEM, 'celestial_staff.png'))
Image.fromarray(heart, 'RGBA').save(os.path.join(ITEM, 'arcane_heart.png'))
Image.fromarray(rod, 'RGBA').save(os.path.join(ITEM, 'chrome_rod.png'))

# =============================================================== libros de hechizos (16x16)
BOOK = [
    "................",
    "....######......",
    "...#CCCCCC##....",
    "..#CCCCCCCCC#...",
    "..#CHCCCCCCCC#..",
    ".#CHCCGGCCCCC#..",
    ".#CHCGWWGCCCC#P.",
    ".#CHCGWWGCCC#PP.",
    "#CHCCCGGCCCC#PP.",
    "#CHCCCCCCCC#PPP.",
    "#CHCCCCCCCC#PP..",
    "#SCCCCCCCCC#P...",
    "#SSCCCCCCC#P....",
    ".#SSSCCCC#P.....",
    "..###SSS##......",
    ".....###........",
]


def book(name, cover, dark, gem, glow):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(BOOK):
        for x, ch in enumerate(row):
            if ch == '#':
                px[x, y] = (*dark, 255)
            elif ch == 'C':
                shade = 1.0 - 0.012 * (x + y)
                px[x, y] = tuple(int(min(255, c * shade)) for c in cover) + (255,)
            elif ch == 'H':
                px[x, y] = tuple(min(255, int(c * 1.35 + 30)) for c in cover) + (255,)
            elif ch == 'S':
                px[x, y] = tuple(int(c * .7) for c in cover) + (255,)
            elif ch == 'G':
                px[x, y] = (*gem, 255)
            elif ch == 'W':
                px[x, y] = (*glow, 255)
            elif ch == 'P':
                px[x, y] = (236, 228, 205, 255) if (x + y) % 2 else (214, 204, 178, 255)
    img.save(os.path.join(ITEM, name + '.png'))


book('spell_book_heal', (60, 170, 80), (20, 60, 30), (255, 220, 90), (255, 255, 220))
book('spell_book_fire', (190, 50, 30), (70, 15, 10), (255, 150, 30), (255, 240, 160))
book('spell_book_ice', (70, 150, 220), (20, 50, 90), (170, 240, 255), (255, 255, 255))
book('spell_book_earth', (140, 100, 55), (55, 35, 15), (230, 180, 80), (255, 240, 190))
book('spell_book_storm', (95, 50, 170), (35, 15, 70), (255, 220, 60), (255, 255, 230))


# =============================================================== dibujo de círculos mágicos
SS = 2  # supersampling


def new_canvas(size):
    return Image.new('L', (size * SS, size * SS), 0)


def finish(img, size):
    return img.resize((size, size), Image.LANCZOS)


def circle(d, c, r, w, fill=None, cy=None):
    cy = c if cy is None else cy
    d.ellipse([c - r, cy - r, c + r, cy + r], outline=255 if fill is None else None, width=w, fill=fill)


def poly(d, pts, w):
    d.line(pts + [pts[0]], fill=255, width=w, joint='curve')


def star_points(c, r, n, step, rot=-math.pi / 2):
    pts = [(c + r * math.cos(rot + i * TAU / n), c + r * math.sin(rot + i * TAU / n)) for i in range(n)]
    order = [(i * step) % n for i in range(n)]
    return [pts[i] for i in order]


def glyph(rnd, size):
    """Runa aleatoria hecha de trazos (se ve como escritura mágica)."""
    g = Image.new('L', (size, size), 0)
    d = ImageDraw.Draw(g)
    grid = [(size * (.2 + .3 * i), size * (.12 + .25 * j)) for j in range(4) for i in range(3)]
    w = max(2, size // 9)
    spine = rnd.random() < .6
    if spine:
        x = grid[1][0]
        d.line([(x, grid[1][1]), (x, grid[10][1])], fill=255, width=w)
    for _ in range(rnd.randint(2, 3)):
        a, b = rnd.sample(grid, 2)
        d.line([a, b], fill=255, width=w)
    if rnd.random() < .35:
        p = rnd.choice(grid)
        r = size * .1
        d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], outline=255, width=w)
    if rnd.random() < .3:
        p = rnd.choice(grid)
        r = size * .05
        d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=255)
    return g


def rune_band(img, c, r_in, r_out, count, seed):
    rnd = random.Random(seed)
    gs = int((r_out - r_in) * 0.9)
    for i in range(count):
        a = i * TAU / count
        gl = glyph(rnd, gs)
        gl = gl.rotate(-math.degrees(a) - 90, resample=Image.BICUBIC, expand=True)
        rm = (r_in + r_out) / 2
        x = c + rm * math.cos(a) - gl.width / 2
        y = c + rm * math.sin(a) - gl.height / 2
        img.paste(255, (int(x), int(y)), gl)


def dotted_arc(d, c, r, n, dot, start=0, end=TAU):
    for i in range(n):
        a = start + (end - start) * i / n
        x = c + r * math.cos(a)
        y = c + r * math.sin(a)
        d.ellipse([x - dot, y - dot, x + dot, y + dot], fill=255)


def tick_ring(d, c, r1, r2, n, w):
    for i in range(n):
        a = i * TAU / n
        d.line([(c + r1 * math.cos(a), c + r1 * math.sin(a)), (c + r2 * math.cos(a), c + r2 * math.sin(a))], fill=255,
               width=w)


def make_runes(size=512, seed=3):
    S = size * SS
    c = S / 2
    img = new_canvas(size)
    d = ImageDraw.Draw(img)
    R = S / 2 * .985
    w = max(2, S // 300)
    circle(d, c, R, w * 2)
    circle(d, c, R * .955, w)
    rune_band(img, c, R * .80, R * .95, 44, seed)
    circle(d, c, R * .795, w)
    circle(d, c, R * .77, w * 2)
    tick_ring(d, c, R * .70, R * .77, 120, w)
    circle(d, c, R * .70, w)
    dotted_arc(d, c, R * .66, 90, w * 1.2)
    return finish(img, size)


def make_geo_a(size=512):
    """Estilo imagen 1: hexagrama + triángulos + arcos punteados."""
    S = size * SS
    c = S / 2
    img = new_canvas(size)
    d = ImageDraw.Draw(img)
    R = S / 2 * .985
    w = max(2, S // 260)
    circle(d, c, R * .99, w)
    poly(d, star_points(c, R * .97, 6, 1, -math.pi / 2)[0::2], w)
    poly(d, star_points(c, R * .97, 6, 1, -math.pi / 2)[1::2], w)
    poly(d, star_points(c, R * .97, 5, 2), w)
    circle(d, c, R * .48, w)
    circle(d, c, R * .45, w)
    rune_band(img, c, R * .30, R * .45, 16, 11)
    circle(d, c, R * .30, w)
    poly(d, star_points(c, R * .30, 4, 1, -math.pi / 4), w)
    poly(d, star_points(c, R * .30, 4, 1, 0), w)
    circle(d, c, R * .1, w)
    dotted_arc(d, c, R * .82, 40, w * 1.3, -math.pi * .2, math.pi * .45)
    dotted_arc(d, c, R * .82, 40, w * 1.3, math.pi * .8, math.pi * 1.45)
    for i in range(6):
        a = -math.pi / 2 + i * TAU / 6
        x = c + R * .97 * math.cos(a)
        y = c + R * .97 * math.sin(a)
        circle(d, x, R * .045, w, fill=255, cy=y)
    return finish(img, size)


def make_geo_b(size=512):
    """Estilo imagen 2: cuadrados entrelazados, 4 círculos con pentágonos, rombos."""
    S = size * SS
    c = S / 2
    img = new_canvas(size)
    d = ImageDraw.Draw(img)
    R = S / 2 * .985
    w = max(2, S // 220)
    circle(d, c, R * .80, w)
    circle(d, c, R * .74, w)
    poly(d, star_points(c, R * .99, 4, 1, -math.pi / 4), w)
    poly(d, star_points(c, R * .74, 4, 1, 0), w)
    poly(d, star_points(c, R * .74, 4, 1, -math.pi / 4), w)
    for i in range(4):
        a = -math.pi / 2 + i * TAU / 4
        x = c + R * .80 * math.cos(a)
        y = c + R * .80 * math.sin(a)
        d.ellipse([x - R * .17, y - R * .17, x + R * .17, y + R * .17], fill=0)
        circle(d, x, R * .17, w, cy=y)
        pts = [(x + R * .08 * math.cos(-math.pi / 2 + k * TAU / 5), y + R * .08 * math.sin(-math.pi / 2 + k * TAU / 5))
               for k in range(5)]
        d.polygon(pts, fill=255)
        # rombos entre círculos
        a2 = a + math.pi / 4
        p0 = (c + R * .30 * math.cos(a2), c + R * .30 * math.sin(a2))
        p1 = (c + R * .62 * math.cos(a2 - .12), c + R * .62 * math.sin(a2 - .12))
        p2 = (c + R * .92 * math.cos(a2), c + R * .92 * math.sin(a2))
        p3 = (c + R * .62 * math.cos(a2 + .12), c + R * .62 * math.sin(a2 + .12))
        poly(d, [p0, p1, p2, p3], w)
    circle(d, c, R * .40, w)
    # nudo central (cuadrados entrelazados)
    k = R * .22
    for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        x = c + dx * k * .45
        y = c + dy * k * .45
        d.rectangle([x - k * .5, y - k * .5, x + k * .5, y + k * .5], outline=255, width=w)
    d.rectangle([c - k, c - k, c + k, c + k], outline=255, width=w)
    poly(d, star_points(c, k * 1.35, 4, 1, 0), w)
    return finish(img, size)


def premult_save(lum, path, tint=(255, 255, 255)):
    a = np.array(lum).astype(np.float32) / 255.0
    rgba = np.zeros((*a.shape, 4), np.uint8)
    for i in range(3):
        rgba[..., i] = (a * tint[i]).astype(np.uint8)
    rgba[..., 3] = (a * 255).astype(np.uint8)
    Image.fromarray(rgba, 'RGBA').save(path)


def white_alpha_save(lum, path):
    a = np.array(lum)
    rgba = np.zeros((*a.shape, 4), np.uint8)
    rgba[..., :3] = 255
    rgba[..., 3] = a
    Image.fromarray(rgba, 'RGBA').save(path)


def with_glow(lum, radius, strength=1.0):
    g = lum.filter(ImageFilter.GaussianBlur(radius))
    a = np.clip(np.array(lum).astype(float) + np.array(g).astype(float) * 1.6 * strength, 0, 255)
    return Image.fromarray(a.astype(np.uint8), 'L')


runes = make_runes()
geo_a = make_geo_a()
geo_b = make_geo_b()

# entidades (aditivas: fondo negro, premultiplicado)
premult_save(with_glow(runes, 4), os.path.join(ENT, 'circle_runes.png'))
premult_save(with_glow(geo_a, 4), os.path.join(ENT, 'circle_geo_a.png'))
premult_save(with_glow(geo_b, 4), os.path.join(ENT, 'circle_geo_b.png'))


def radial(size, power, inner=0.0):
    y, x = np.mgrid[0:size, 0:size]
    r = np.sqrt((x - size / 2 + .5) ** 2 + (y - size / 2 + .5) ** 2) / (size / 2)
    v = np.clip(1 - (r - inner) / (1 - inner), 0, 1) ** power
    v[r < inner] = 1
    return v


g = radial(128, 2.2)
premult_save(Image.fromarray((g * 255).astype(np.uint8), 'L'), os.path.join(ENT, 'glow.png'))

# orbe de fuego: ruido turbulento radial
rs = np.random.default_rng(5)
size = 256
y, x = np.mgrid[0:size, 0:size]
r = np.sqrt((x - size / 2) ** 2 + (y - size / 2) ** 2) / (size / 2)
ang = np.arctan2(y - size / 2, x - size / 2)
turb = np.zeros_like(r)
for k, amp in ((3, .5), (7, .3), (13, .2), (23, .12)):
    ph = rs.uniform(0, TAU)
    turb += amp * np.sin(ang * k + ph + r * k * 1.7) * np.cos(r * k * 2.3 + ph)
edge = 0.78 + 0.16 * turb
inten = np.clip(1 - r / edge, 0, 1) ** .7
col = np.zeros((size, size, 4), np.float32)
heat = np.clip(inten * 1.3, 0, 1)
col[..., 0] = np.clip(.95 + .05 * heat, 0, 1)
col[..., 1] = np.clip(.25 + .75 * heat ** 1.5, 0, 1)
col[..., 2] = np.clip(.05 + .9 * heat ** 4, 0, 1)
col[..., 3] = inten
col[..., :3] *= col[..., 3:4]
Image.fromarray((col * 255).astype(np.uint8), 'RGBA').save(os.path.join(ENT, 'fire_orb.png'))

# rayo de luz vertical (pilares)
h, w_ = 256, 64
yy, xx = np.mgrid[0:h, 0:w_]
across = 1 - np.abs((xx + .5) / w_ * 2 - 1)
along = (yy / h)  # 0 arriba -> 1 abajo
beam = across ** 1.6 * along ** 1.4
beam += (across ** 8) * .6 * along
beam = np.clip(beam, 0, 1)
premult_save(Image.fromarray((beam * 255).astype(np.uint8), 'L'), os.path.join(ENT, 'beam.png'))

# =============================================================== GUI de la rueda (blanco + alfa)
white_alpha_save(runes, os.path.join(GUI, 'wheel_ring.png'))
white_alpha_save(geo_a, os.path.join(GUI, 'wheel_hex.png'))
white_alpha_save(geo_b, os.path.join(GUI, 'wheel_seal.png'))
glow_ring = Image.fromarray(np.clip(np.array(runes.filter(ImageFilter.GaussianBlur(10))).astype(float) * 2.2, 0, 255)
                            .astype(np.uint8), 'L')
white_alpha_save(glow_ring, os.path.join(GUI, 'wheel_glow.png'))
glow_hex = Image.fromarray(np.clip(np.array(geo_a.filter(ImageFilter.GaussianBlur(8))).astype(float) * 2.2, 0, 255)
                           .astype(np.uint8), 'L')
white_alpha_save(glow_hex, os.path.join(GUI, 'wheel_hex_glow.png'))

# sector resaltado (cuña de 60°, apuntando arriba)
size = 256
y, x = np.mgrid[0:size, 0:size]
dx = x - size / 2 + .5
dy = y - size / 2 + .5
r = np.sqrt(dx ** 2 + dy ** 2) / (size / 2)
a = np.degrees(np.arctan2(dx, -dy))
wedge = np.clip(1 - np.abs(a) / 30, 0, 1) ** .6
band = np.exp(-((r - .72) / .22) ** 2)
sector = np.clip(wedge * band, 0, 1)
white_alpha_save(Image.fromarray((sector * 255).astype(np.uint8), 'L'), os.path.join(GUI, 'wheel_sector.png'))

# halo suave
white_alpha_save(Image.fromarray((radial(128, 2.0) * 255).astype(np.uint8), 'L'), os.path.join(GUI, 'halo.png'))

# fondo viñeta (oscurece alrededor de la rueda)
size = 256
v = radial(size, 1.0)
vig = np.zeros((size, size, 4), np.uint8)
vig[..., 0] = 8
vig[..., 1] = 4
vig[..., 2] = 24
vig[..., 3] = (np.clip(v * 1.4, 0, 1) * 170).astype(np.uint8)
Image.fromarray(vig, 'RGBA').save(os.path.join(GUI, 'vignette.png'))


# =============================================================== iconos de hechizos (64x64, a color)
def icon_canvas():
    return Image.new('RGBA', (64 * SS * 2, 64 * SS * 2), (0, 0, 0, 0))


def icon_finish(img, name, color):
    big = img
    a = np.array(big.split()[3])
    glow = Image.fromarray(a).filter(ImageFilter.GaussianBlur(10))
    ga = np.clip(np.array(glow).astype(float) * 1.2, 0, 255).astype(np.uint8)
    glow_rgba = np.zeros((*ga.shape, 4), np.uint8)
    glow_rgba[..., 0], glow_rgba[..., 1], glow_rgba[..., 2] = color
    glow_rgba[..., 3] = ga
    base = Image.fromarray(glow_rgba, 'RGBA')
    base.alpha_composite(big)
    base.resize((64, 64), Image.LANCZOS).save(os.path.join(GUI, 'icon_' + name + '.png'))


def P(v):
    return v * SS * 2


def grad_fill(img, mask, top, bottom):
    h = img.height
    arr = np.zeros((h, img.width, 4), np.uint8)
    t_ = np.linspace(0, 1, h)[:, None]
    for i in range(3):
        arr[..., i] = (top[i] * (1 - t_) + bottom[i] * t_).astype(np.uint8)
    arr[..., 3] = np.array(mask)
    img.alpha_composite(Image.fromarray(arr, 'RGBA'))


# sanación: cruz con hojas y destellos
img = icon_canvas()
m = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m)
d.rounded_rectangle([P(26), P(10), P(38), P(54)], radius=P(4), fill=255)
d.rounded_rectangle([P(10), P(26), P(54), P(38)], radius=P(4), fill=255)
grad_fill(img, m, (230, 255, 210), (60, 200, 90))
d2 = ImageDraw.Draw(img)
for cx, cy, s in ((50, 12, 4), (12, 50, 3), (54, 46, 2.5)):
    d2.polygon([(P(cx), P(cy - s * 2)), (P(cx + s * .6), P(cy)), (P(cx), P(cy + s * 2)), (P(cx - s * .6), P(cy))],
               fill=(255, 250, 200, 255))
    d2.polygon([(P(cx - s * 2), P(cy)), (P(cx), P(cy + s * .6)), (P(cx + s * 2), P(cy)), (P(cx), P(cy - s * .6))],
               fill=(255, 250, 200, 255))
icon_finish(img, 'heal', (90, 255, 120))

# fuego: llama
img = icon_canvas()
m = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m)
pts = []
for i in range(0, 101):
    t_ = i / 100 * TAU
    rr = 18 + 4 * math.sin(t_ * 3)
    x = 32 + rr * math.sin(t_) * .85
    y = 40 - rr * math.cos(t_) * .75
    if math.cos(t_) > 0:
        y -= (math.cos(t_) ** 3) * 22
        x += math.sin(t_ * 2) * 3
    pts.append((P(x), P(y)))
d.polygon(pts, fill=255)
grad_fill(img, m, (255, 245, 150), (230, 50, 20))
m2 = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m2)
d.ellipse([P(24), P(34), P(40), P(52)], fill=255)
d.polygon([(P(32), P(18)), (P(40), P(40)), (P(24), P(40))], fill=255)
grad_fill(img, m2, (255, 255, 235), (255, 200, 80))
icon_finish(img, 'fire', (255, 110, 30))

# hielo: cristales
img = icon_canvas()
m = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m)
for x0, h_, w2 in ((32, 46, 7), (20, 32, 5.5), (44, 34, 5.5), (11, 20, 4), (53, 22, 4)):
    d.polygon([(P(x0), P(56 - h_)), (P(x0 + w2), P(56)), (P(x0 - w2), P(56))], fill=255)
grad_fill(img, m, (255, 255, 255), (60, 160, 255))
d2 = ImageDraw.Draw(img)
d2.line([(P(32), P(12)), (P(32), P(54))], fill=(255, 255, 255, 200), width=int(P(1)))
icon_finish(img, 'ice', (120, 210, 255))

# tierra: pico/taladro de roca
img = icon_canvas()
m = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m)
d.polygon([(P(54), P(10)), (P(40), P(38)), (P(26), P(24))], fill=255)
d.polygon([(P(40), P(38)), (P(26), P(24)), (P(10), P(46)), (P(18), P(54))], fill=255)
grad_fill(img, m, (240, 200, 130), (110, 70, 35))
d2 = ImageDraw.Draw(img)
for k in range(4):
    a_ = P(14 + k * 9)
    d2.line([(a_, P(52 - k * 9)), (a_ + P(10), P(40 - k * 9))], fill=(60, 35, 15, 255), width=int(P(1.6)))
for x, y, s in ((12, 14, 4), (20, 8, 3), (8, 26, 2.5)):
    d2.rectangle([P(x), P(y), P(x + s), P(y + s)], fill=(200, 160, 100, 255))
icon_finish(img, 'earth', (230, 170, 80))

# tormenta: nube + rayo
img = icon_canvas()
m = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m)
for cx, cy, rr in ((22, 22, 10), (34, 17, 12), (46, 23, 9), (32, 26, 11)):
    d.ellipse([P(cx - rr), P(cy - rr), P(cx + rr), P(cy + rr)], fill=255)
grad_fill(img, m, (200, 170, 255), (90, 50, 170))
m2 = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m2)
d.polygon([(P(34), P(28)), (P(24), P(44)), (P(31), P(44)), (P(26), P(60)), (P(42), P(38)), (P(34), P(38)),
           (P(40), P(28))], fill=255)
grad_fill(img, m2, (255, 255, 230), (255, 210, 60))
icon_finish(img, 'storm', (190, 120, 255))

# estallido celestial: estrella de 8 puntas
img = icon_canvas()
m = Image.new('L', img.size, 0)
d = ImageDraw.Draw(m)
pts = []
for i in range(16):
    a_ = -math.pi / 2 + i * TAU / 16
    rr = 28 if i % 4 == 0 else (16 if i % 2 == 0 else 8)
    pts.append((P(32 + rr * math.cos(a_)), P(32 + rr * math.sin(a_))))
d.polygon(pts, fill=255)
grad_fill(img, m, (255, 255, 255), (80, 190, 255))
d2 = ImageDraw.Draw(img)
d2.ellipse([P(27), P(27), P(37), P(37)], fill=(255, 255, 255, 255))
icon_finish(img, 'celestial', (90, 200, 255))

# candado
img = Image.new('RGBA', (32 * 4, 32 * 4), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle([24, 56, 104, 120], radius=10, fill=(200, 200, 215, 255))
d.arc([36, 12, 92, 76], 180, 360, fill=(200, 200, 215, 255), width=12)
d.line([(42, 44), (42, 58)], fill=(200, 200, 215, 255), width=12)
d.line([(86, 44), (86, 58)], fill=(200, 200, 215, 255), width=12)
d.ellipse([56, 74, 72, 90], fill=(40, 40, 55, 255))
d.rectangle([61, 84, 67, 104], fill=(40, 40, 55, 255))
img.resize((32, 32), Image.LANCZOS).save(os.path.join(GUI, 'lock.png'))

# =============================================================== impact frames
size = 512
rnd = random.Random(42)
img = Image.new('L', (size * SS, size * SS), 0)
d = ImageDraw.Draw(img)
c = size * SS / 2
for i in range(170):
    a_ = rnd.uniform(0, TAU)
    r0 = rnd.uniform(.28, .55) * c
    r1 = c * 1.5
    wid = rnd.uniform(.004, .022)
    p0 = (c + r0 * math.cos(a_), c + r0 * math.sin(a_))
    p1 = (c + r1 * math.cos(a_ - wid), c + r1 * math.sin(a_ - wid))
    p2 = (c + r1 * math.cos(a_ + wid), c + r1 * math.sin(a_ + wid))
    d.polygon([p0, p1, p2], fill=255)
white_alpha_save(img.resize((size, size), Image.LANCZOS), os.path.join(GUI, 'impact_lines.png'))

img = Image.new('L', (size * SS, size * SS), 0)
d = ImageDraw.Draw(img)
pts = []
n = 26
for i in range(n * 2):
    a_ = i * TAU / (n * 2) + rnd.uniform(-.03, .03)
    rr = (rnd.uniform(.55, .98) if i % 2 == 0 else rnd.uniform(.12, .25)) * c
    pts.append((c + rr * math.cos(a_), c + rr * math.sin(a_)))
d.polygon(pts, fill=255)
white_alpha_save(img.resize((size, size), Image.LANCZOS).filter(ImageFilter.GaussianBlur(1)),
                 os.path.join(GUI, 'impact_burst.png'))
print('ok')
