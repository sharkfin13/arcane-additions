"""Our own glow textures for the jutsu effects (drawn additively, so black means invisible)."""
import math, os, random
from PIL import Image, ImageDraw, ImageFilter

D = 'src/main/resources/assets/arcane_additions/textures/entity/'
os.makedirs(D, exist_ok=True)
random.seed(7)


def save(name, size, fn):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 255))
    px = img.load()
    for y in range(size):
        for x in range(size):
            u, v = (x + 0.5) / size * 2 - 1, (y + 0.5) / size * 2 - 1
            k = int(max(0.0, min(1.0, fn(math.hypot(u, v), math.atan2(v, u), u, v))) * 255)
            px[x, y] = (k, k, k, 255)
    img.save(D + name + '.png')


def edge(r):
    return max(0.0, min(1.0, (1 - r) / 0.12))


# soft halo with a hot middle
save('fx_glow', 64, lambda r, a, u, v: (math.exp(-r * r * 14) + 0.55 * math.exp(-r * r * 3.2)) * edge(r))

# streaks of chakra circling: several broken spiral arcs
ARCS = [(random.uniform(0.3, 0.88), random.uniform(0, math.tau), random.uniform(1.2, 3.6), random.uniform(0.018, 0.045)) for _ in range(20)]


def swirl(r, a, u, v):
    k = 0.0
    for rad, start, span, w in ARCS:
        t = ((a - start) % math.tau) / span
        if t < 1:
            d = (r - rad - t * 0.1) / w
            k += math.exp(-d * d) * math.sin(t * math.pi)
    return k * edge(r)


save('fx_swirl', 128, swirl)


# four curved wind blades
def blades(r, a, u, v):
    k = 0.0
    if 0.1 < r < 1:
        t = ((a + r * 2.6) % (math.tau / 4)) / (math.tau / 4)
        width = 0.55 * (1 - r) + 0.08
        if t < width:
            f = t / width
            k = (0.35 + 0.65 * f * f) * min(1, (1 - r) * 4)
            k *= 0.8 + 0.2 * math.sin(r * 40 + a * 6)
    return k + math.exp(-r * r * 30)


save('fx_blades', 128, blades)

# thin bright shock ring
save('fx_ring', 128, lambda r, a, u, v: (math.exp(-((r - 0.86) / 0.035) ** 2) + 0.35 * math.exp(-((r - 0.78) / 0.09) ** 2)) * edge(r))

# a jagged star of lightning, two different ones side by side
bolt = Image.new('RGB', (256, 128), (0, 0, 0))
dr = ImageDraw.Draw(bolt)
for frame in range(2):
    cx, cy = 64 + frame * 128, 64
    for i in range(9):
        a = i * math.tau / 9 + random.uniform(-0.3, 0.3)
        x, y = cx, cy
        for k in range(5):
            a2 = a + random.uniform(-0.9, 0.9)
            nx, ny = x + math.cos(a2) * 12, y + math.sin(a2) * 12
            dr.line((x, y, nx, ny), fill=(255, 255, 255), width=max(1, 4 - k))
            x, y = nx, ny
glow = bolt.filter(ImageFilter.GaussianBlur(3))
from PIL import ImageChops
ImageChops.add(bolt, glow).convert('RGBA').save(D + 'fx_bolt.png')

# eight frames of a flame tongue, 4 by 2
sheet = Image.new('RGBA', (256, 160), (0, 0, 0, 255))
for f in range(8):
    img = Image.new('L', (64, 80), 0)
    px = img.load()
    for y in range(80):
        h = 1 - y / 79  # 0 at the bottom
        for x in range(64):
            sway = math.sin(h * 7 - f * math.tau / 8) * 0.13 * h
            u = (x + 0.5) / 32 - 1 - sway
            w = 0.62 * math.sin(min(1, h * 1.6 + 0.22) * math.pi * 0.5) * (1 - h) ** 0.7
            w *= 1 + 0.18 * math.sin(h * 19 - f * math.tau / 4)
            if w > 0.01:
                k = max(0.0, 1 - (abs(u) / w) ** 2) * min(1, h * 8)
                px[x, y] = int(k * 255)
    img = img.filter(ImageFilter.GaussianBlur(1))
    sheet.paste(img.convert('RGBA'), ((f % 4) * 64, (f // 4) * 80))
sheet.save(D + 'fx_flame.png')
