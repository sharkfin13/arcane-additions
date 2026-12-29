"""The three bosses of Arcane Additions (Dragerion, Pig Bob, the weak looking muscle man): geo models, pixel
textures, glow textures, blank animations, spawn eggs, loot tables, spawn rules and names. Run from the repo root."""
import json, math, os, random
from PIL import Image

ROOT = 'src/main/resources/assets/arcane_additions/'
DATA = 'src/main/resources/data/arcane_additions/'


K = 4  # texels per model pixel


def cl(v):
    return max(0, min(255, int(v)))


def mul(c, f):
    return tuple(cl(v * f) for v in c)


class Model:
    def __init__(self):
        self.bones = []
        self.cubes = []

    def bone(self, name, pivot, parent='root'):
        self.bones.append((name, pivot, parent if name != 'root' else None))

    def box(self, bone, x, y, z, w, h, d, base, paint=None, noise=0.09, glow=False):
        self.cubes.append(dict(bone=bone, o=(x, y, z), s=(w, h, d), base=base, paint=paint, noise=noise, glow=glow))

    def pack(self):
        for size in (128, 256, 512):
            x = y = row = 0
            ok = True
            for c in sorted(self.cubes, key=lambda c: -(c['s'][1] + c['s'][2])):
                w, h, d = c['s']
                fw, fh = 2 * (w + d), h + d
                if x + fw > size:
                    x, y, row = 0, y + row, 0
                if fw > size or y + fh > size:
                    ok = False
                    break
                c['uv'] = (x, y)
                x, row = x + fw, max(row, fh)
            if ok:
                self.size = size
                return
        raise RuntimeError('texture too small')

    def geo(self, ident):
        bones = []
        for name, pivot, parent in self.bones:
            d = {'name': name, 'pivot': list(pivot)}
            if parent:
                d['parent'] = parent
            cs = [{'origin': list(c['o']), 'size': list(c['s']), 'uv': list(c['uv'])} for c in self.cubes if c['bone'] == name]
            if cs:
                d['cubes'] = cs
            bones.append(d)
        return {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {
            'identifier': 'geometry.' + ident, 'texture_width': self.size, 'texture_height': self.size,
            'visible_bounds_width': 12, 'visible_bounds_height': 9, 'visible_bounds_offset': [0, 3, 0]}, 'bones': bones}]}

    def textures(self):
        S = self.size * K
        tex = Image.new('RGBA', (S, S), (0, 0, 0, 0))
        glow = Image.new('RGBA', (S, S), (0, 0, 0, 255))
        tp, gp = tex.load(), glow.load()
        shade = {'U': 1.13, 'D': 0.66, 'N': 1.0, 'S': 0.86, 'E': 0.9, 'W': 0.9}
        for n, c in enumerate(self.cubes):
            w, h, d = c['s']
            u, v = c['uv']
            material = MATERIALS.get(c['base'], 'flat')
            faces = {'N': (u + d, v + d, w, h), 'S': (u + 2 * d + w, v + d, w, h), 'E': (u, v + d, d, h),
                     'W': (u + d + w, v + d, d, h), 'U': (u + d, v, w, d), 'D': (u + d + w, v, w, d)}
            for f, (x0, y0, fw, fh) in faces.items():
                seed = n * 7919 + ord(f) * 131
                rng = random.Random(seed)
                for j in range(fh * K):
                    for i in range(fw * K):
                        x, y = (i + 0.5) / K, (j + 0.5) / K
                        k = 1.0 + (vnoise(x * 0.55, y * 0.55, seed) - 0.5) * c['noise'] * 2.2 + (rng.random() - 0.5) * c['noise'] * 0.45
                        col, lit = c['base'], c['glow']
                        p = c['paint'](f, x, y, fw, fh, seed) if c['paint'] else None
                        if p and p[0] == 'glow':
                            col, lit, k = p[1], True, 1.0 + (rng.random() - 0.5) * 0.05
                        else:
                            if p:
                                col = p
                            if not c['glow']:
                                k *= surface(material, f, x, y, fw, fh, seed) * shade[f]
                            else:
                                k *= bevel(x, y, fw, fh, 0.12)
                        out = mul(col, k)
                        tp[x0 * K + i, y0 * K + j] = out + (255,)
                        if lit:
                            gp[x0 * K + i, y0 * K + j] = mul(out, 0.8) + (255,)
        return tex, glow


def hashf(a, b, seed):
    n = (a * 374761393 + b * 668265263 + seed * 2246822519) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return (n ^ (n >> 16)) / 4294967295.0


def vnoise(x, y, seed):
    """Soft value noise, 0 to 1."""
    ix, iy = math.floor(x), math.floor(y)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = hashf(ix, iy, seed) * (1 - fx) + hashf(ix + 1, iy, seed) * fx
    b = hashf(ix, iy + 1, seed) * (1 - fx) + hashf(ix + 1, iy + 1, seed) * fx
    return a * (1 - fy) + b * fy


def bevel(x, y, w, h, strength):
    """Lit from above: a bright upper edge and darker sides and foot."""
    k = 1.0
    if y < 0.5:
        k += strength
    if h - y < 0.6:
        k -= strength * 1.5
    if x < 0.4 or w - x < 0.4:
        k -= strength * 0.8
    return k


def surface(material, face, x, y, w, h, seed):
    """How bright a material is at this spot of a face (1 = its own colour)."""
    side = face not in 'UD'
    k = bevel(x, y, w, h, 0.09)
    if side:
        k *= 1.07 - 0.16 * (y / max(1.0, h))
    if material == 'scale':  # overlapping rows of rounded scales
        row = math.floor(y / 1.7)
        cx = (x + (row % 2) * 1.0) % 2.0 - 1.0
        cy = y - row * 1.7
        edge = cy + cx * cx * 0.75
        k *= 0.72 if edge > 1.55 else 1.14 if edge < 0.5 else 1.0
        k *= 0.94 + 0.12 * hashf(int((x + (row % 2)) // 2), row, seed)
    elif material == 'belly':  # broad plates
        cy = y % 3.0
        k *= 0.68 if cy > 2.6 else 1.14 if cy < 0.6 else 1.0
    elif material == 'bone':
        k *= 1.0 - 0.14 * (y % 1.5 > 1.25) - 0.1 * (vnoise(x * 3, y * 0.6, seed) > 0.68)
    elif material == 'crystal':  # slanted facets
        t = (x + y * 0.6) % 2.6
        k *= 1.5 if t < 0.35 else 1.15 if t < 1.2 else 0.85
    elif material == 'membrane':
        k *= 0.92 + 0.2 * vnoise(x * 2.2, y * 0.35, seed)
        k *= 0.78 if abs((x + y * 0.22) % 3.0 - 1.5) < 0.16 else 1.0
    elif material in ('metal', 'gold'):
        sheen = (x + y) % 9.0
        k *= (1.22 if sheen < 1.4 else 1.08 if sheen < 2.4 else 0.97) if material == 'metal' else (1.18 if sheen < 1.6 else 0.94)
        k *= bevel(x, y, w, h, 0.13)
    elif material == 'hair':  # strands
        col = int(x * K)
        k *= 0.8 + 0.34 * hashf(col // 2, int((y + hashf(col, 0, seed) * 3) // 3), seed)
        k *= 1.14 if abs(y - h * 0.3) < 0.45 else 1.0
    elif material == 'cloth':
        k *= 1.0 + 0.09 * math.sin(x * 2.1 + 2.5 * vnoise(x * 0.3, y * 0.15, seed)) - 0.035 * ((int(x * K) + int(y * K)) % 2)
    elif material == 'muscle' and side:  # rounded, like a swollen limb
        nx = x / w * 2 - 1
        ny = y / h * 2 - 1
        k *= 1.14 - 0.26 * nx * nx - 0.12 * ny * ny
    elif material == 'skin':
        nx = x / w * 2 - 1
        k *= 1.05 - 0.1 * nx * nx
    return k


def cracks(color, share, glowing=False):
    """Thin branching veins."""
    def f(face, x, y, w, h, seed):
        a = abs(vnoise(x * 0.42 + 9, y * 0.42, seed) - 0.5)
        if a < share * 0.28 and vnoise(x * 0.23, y * 0.23, seed + 5) > 0.45:
            return ('glow', color) if glowing else color
        return None
    return f


def trim(color):
    """A raised rim of another colour round every face."""
    def f(face, x, y, w, h, seed):
        e = min(x, y, w - x, h - y)
        if e < 0.75:
            return mul(color, 1.22 if (y < 0.75 or x < 0.3) else 0.95)
        if e < 1.05:
            return mul(color, 0.45)
        return None
    return f


def ellipse(x, y, cx, cy, rx, ry):
    return ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2


def line(x, y, x0, y0, x1, y1, width):
    dx, dy = x1 - x0, y1 - y0
    t = max(0.0, min(1.0, ((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy)))
    return (x - x0 - t * dx) ** 2 + (y - y0 - t * dy) ** 2 < width * width


def eye_round(face, x, y, w, h, seed):
    """The big round eye."""
    if face != 'N':
        return None
    cx, cy = w / 2, h / 2
    r = ellipse(x, y, cx, cy, w / 2 - 0.15, h / 2 - 0.15)
    if ellipse(x, y, cx - 0.35, cy - 0.55, 0.4, 0.4) < 1:
        return ('glow', (255, 255, 255))
    if ellipse(x, y, cx + 0.15, cy, 1.25, 1.45) < 1:
        return (20, 12, 16)
    if r > 1:
        return (86, 52, 62)
    if r > 0.72:
        return (196, 188, 186)
    return None


def eye_glare(face, x, y, w, h, seed):
    """The small evil one."""
    if face != 'N':
        return None
    if y < 0.35 + (x / w) * 1.1:
        return (52, 30, 42)  # the slanting lid
    if ellipse(x, y, w * 0.55, h * 0.64, 0.34, 0.8) < 1:
        return ('glow', (40, 0, 0))
    if ellipse(x, y, w * 0.55, h * 0.64, 1.0, 1.0) < 1:
        return ('glow', (232, 44, 34))
    return ('glow', (255, 214, 40))


# ------------------------------------------------------------------------------------------------ Dragerion
HIDE = (76, 46, 58)
HIDE2 = (60, 36, 48)
BELLY = (104, 70, 72)
OBS = (30, 18, 42)
BONE = (214, 190, 148)
MEMB = (104, 52, 100)
PURPLE = (190, 92, 255)
RED = (128, 24, 36)


def dragerion():
    m = Model()
    m.bone('root', (0, 0, 0))
    m.bone('body', (0, 25, 4))
    m.bone('head', (0, 38, -14), 'body')
    m.bone('jaw', (0, 37, -16), 'head')
    for s, side in ((-1, 'r'), (1, 'l')):
        m.bone('arm_' + side, (15 * s, 30, -6))
        m.bone('leg_' + side, (12 * s, 22, 14))
        m.bone('wing_' + side, (12 * s, 36, 0), 'body')
    m.bone('tail', (0, 24, 22), 'body')
    m.bone('tail2', (0, 19, 38), 'tail')

    def X(s, x0, w):  # mirror a span of x
        return x0 if s > 0 else -x0 - w

    veins = cracks((150, 30, 46), 0.2)
    rim = trim((92, 66, 112))  # the edge of the obsidian armour plates

    def spike(bone, x, y, z, w, h, d):
        """A thick dark crystal with a narrower glowing point."""
        m.box(bone, x, y, z, w, h, d, OBS, cracks(PURPLE, 0.2, True))
        m.box(bone, x + 0.5, y + h, z + 0.5, w - 1, max(3, h // 2), d - 1, OBS, cracks(PURPLE, 0.8, True))

    # a deep, wide trunk with a heavy chest
    m.box('body', -13, 15, -11, 26, 23, 20, HIDE, veins)
    m.box('body', -11, 12, -13, 22, 22, 3, BELLY)
    m.box('body', -8, 30, -14, 16, 6, 2, OBS, rim)  # breastplate
    m.box('body', -3, 29, -15, 6, 8, 2, (70, 40, 108), trim((214, 190, 148)))
    m.box('body', -1, 31, -15.5, 2, 4, 1, PURPLE, glow=True)
    m.box('body', -11, 14, 8, 22, 20, 17, HIDE2, veins)
    m.box('body', -9, 29, -18, 18, 15, 12, HIDE, veins)  # bull neck
    for z, y in ((-16, 43), (-11, 43)):
        m.box('body', -10, y, z, 20, 3, 4, OBS, rim)
    # back armour and two rows of great spikes
    for z, y in ((-8, 37), (-1, 37), (8, 33), (16, 33)):
        m.box('body', -10 if z < 8 else -9, y, z, 20 if z < 8 else 18, 3, 6, OBS, rim)
    for z, y, h in ((-7, 40, 8), (0, 40, 11), (9, 36, 10), (17, 36, 7)):
        for x in (-9, 4):
            spike('body', x, y, z, 5, h, 4)
    for z, y in ((-4, 39), (4, 39), (13, 35), (21, 35)):
        m.box('body', -2, y, z, 4, 6, 4, BONE)
    for s in (1, -1):  # huge shoulder guards, bristling
        m.box('body', X(s, 11, 11), 30, -13, 11, 12, 15, OBS, rim)
        m.box('body', X(s, 13, 8), 42, -10, 8, 3, 10, OBS, cracks((160, 32, 48), 0.45))
        spike('body', X(s, 17, 4), 45, -9, 4, 8, 4)
        spike('body', X(s, 13, 4), 45, -3, 4, 6, 4)
        m.box('body', X(s, 22, 4), 34, -10, 4, 4, 4, BONE)
        m.box('body', X(s, 26, 3), 36, -9, 3, 3, 3, (236, 218, 180))
        m.box('body', X(s, 22, 4), 33, -2, 4, 4, 4, BONE)

    # head: broad, with a heavy brow and a blunt muzzle
    m.box('head', -10, 36, -28, 20, 15, 16, HIDE, veins)
    m.box('head', -8, 35, -38, 16, 8, 10, (98, 64, 76))
    m.box('head', -6, 43, -37, 12, 1, 8, OBS, rim)  # nose armour
    m.box('head', -1.5, 44, -37, 3, 2, 3, BONE)
    m.box('head', -1, 46, -36.5, 2, 2, 2, (236, 218, 180))
    for x in (-7, 4):
        m.box('head', x, 41, -39, 3, 3, 2, HIDE2)  # nostrils
    for x in (-7.5, -4, -0.5, 3, 5.5):
        m.box('head', x, 31, -37.5, 2, 4, 3, BONE, noise=0.05)
    for s in (1, -1):
        for z in (-33, -29):
            m.box('head', X(s, 6, 2), 32, z, 2, 3, 2, BONE, noise=0.05)
    # in a geo file +X is on the viewer's right when the mob faces them
    m.box('head', -9, 45.5, -29.2, 5, 4, 1, (255, 208, 40), eye_glare, noise=0.02)
    m.box('head', -11, 50, -31, 10, 3, 4, OBS, rim)
    m.box('head', 1.5, 44, -30, 8, 8, 2, (242, 240, 234), eye_round, noise=0.015)
    m.box('head', 1, 52, -30, 10, 2, 3, OBS, rim)
    for s in (1, -1):  # thick horns sweeping up, out and forward, and cheek tusks
        m.box('head', X(s, 5, 6), 50, -22, 6, 5, 7, BONE)
        m.box('head', X(s, 9, 5), 53, -18, 5, 7, 6, BONE)
        m.box('head', X(s, 12, 4), 58, -17, 4, 7, 5, BONE)
        m.box('head', X(s, 14, 3), 64, -19, 3, 6, 3, (236, 218, 180))
        m.box('head', X(s, 10, 6), 43, -19, 6, 5, 5, BONE)
        m.box('head', X(s, 15, 5), 44, -22, 5, 4, 4, BONE)
        m.box('head', X(s, 18, 3), 45, -26, 3, 3, 5, (236, 218, 180))
        m.box('head', X(s, 10, 4), 37, -21, 4, 3, 4, BONE)
        m.box('head', X(s, 13, 3), 37, -22, 3, 2, 3, (236, 218, 180))
    for x, h in ((-2, 8), (-7, 5), (3, 5)):
        spike('head', x, 51, -19, 4, h, 4)

    mouth = lambda f, x, y, w, h, seed: ((176, 78, 104) if abs(x - w / 2) < w * 0.28 else (128, 50, 74)) if f == 'U' else None
    m.box('jaw', -9, 25, -37, 18, 6, 22, (92, 58, 66), mouth)
    m.box('jaw', -7, 23, -34, 14, 2, 16, OBS, rim)
    for x in (-8.5, -5, -1.5, 2, 6):
        m.box('jaw', x, 31, -36.5, 2, 4, 2, BONE, noise=0.05)
    for s in (1, -1):
        for z in (-31, -26):
            m.box('jaw', X(s, 7, 2), 31, z, 2, 3, 2, BONE, noise=0.05)
        m.box('jaw', X(s, 7, 2), 20, -33, 2, 5, 2, BONE, noise=0.05)  # chin spikes
    for x, h, y in ((-6, 8, 15), (3, 6, 17), (7, 4, 19)):  # purple drool
        m.box('jaw', x, y, -37.4, 1, h, 1, PURPLE, noise=0.05, glow=True)
        m.box('jaw', x, y - 3, -37.4, 1, 1, 1, PURPLE, noise=0.05, glow=True)

    for s, side in ((-1, 'r'), (1, 'l')):
        arm, leg, wing = 'arm_' + side, 'leg_' + side, 'wing_' + side
        m.box(arm, X(s, 12, 13), 17, -13, 13, 17, 14, HIDE, veins)
        m.box(arm, X(s, 13, 11), 4, -13, 11, 14, 11, HIDE2, veins)
        m.box(arm, X(s, 12, 13), 6, -15, 13, 8, 3, OBS, rim)  # forearm guard
        m.box(arm, X(s, 11, 15), 0, -20, 15, 5, 17, HIDE)
        for k in range(3):
            m.box(arm, X(s, 11 + k * 5 + 0.5, 4), 0, -26, 4, 4, 7, BONE, noise=0.05)
            m.box(arm, X(s, 11 + k * 5 + 1.5, 2), 0, -29, 2, 2, 3, (236, 218, 180), noise=0.05)
        spike(arm, X(s, 24, 4), 18, -9, 4, 7, 5)
        m.box(arm, X(s, 24, 4), 12, -5, 4, 3, 3, BONE)

        m.box(leg, X(s, 8, 12), 13, 7, 12, 16, 15, HIDE, veins)
        m.box(leg, X(s, 10, 9), 4, 13, 9, 10, 9, HIDE2)
        m.box(leg, X(s, 9, 11), 14, 5, 11, 9, 3, OBS, rim)  # knee guard
        m.box(leg, X(s, 7, 14), 0, 6, 14, 5, 17, HIDE)
        for k in range(3):
            m.box(leg, X(s, 7 + k * 5 + 0.5, 3), 0, 1, 3, 3, 5, BONE, noise=0.05)
        spike(leg, X(s, 19, 4), 20, 12, 4, 6, 5)

        # wing: a thick leading bone rising to the thumb and falling to the tip, skin with a ragged lower edge
        top = [40, 45, 49, 53, 57, 60, 60, 58, 56, 53, 50, 46, 42, 39]
        low = [26, 24, 30, 22, 17, 28, 32, 21, 18, 30, 33, 27, 24, 31]
        for k, (t, b) in enumerate(zip(top, low)):
            x = X(s, 12 + k * 4, 4)
            m.box(wing, x, t - 5, -2.5, 4, 5, 5, HIDE2, veins)

            def skin(f, x, y, w, h, seed, k=k):
                if k % 3 == 2:
                    return None
                r = ellipse(x + (vnoise(x * 1.7, y * 1.7, seed) - 0.5) * 1.8, y, 2.0, 6.0 + (k * 5) % 9, 2.4 if k % 3 == 0 else 1.6, 3.0 if k % 3 == 0 else 2.0)
                if r < 0.55:
                    return ('glow', (222, 122, 255))
                if r < 1.0:
                    return ('glow', (172, 74, 214))
                return (132, 62, 128) if r < 1.7 else None
            m.box(wing, x, b, -0.5, 4, t - 5 - b, 1, MEMB, skin, noise=0.08)
            if k % 2 == 1:
                m.box(wing, X(s, 12 + k * 4 + 1, 2), t, -1, 2, 3, 2, BONE)  # studs along the leading edge
        for k in (4, 8, 12):
            x = X(s, 12 + k * 4 + 1, 2)
            m.box(wing, x, low[k] - 1, -1.5, 2, top[k] - low[k], 3, OBS)
            m.box(wing, x, low[k] - 6, -1.5, 2, 5, 3, BONE, noise=0.05)
        m.box(wing, X(s, 33, 5), 60, -2.5, 5, 7, 5, BONE)
        m.box(wing, X(s, 36, 4), 66, -2, 4, 5, 4, (236, 218, 180))
        m.box(wing, X(s, 68, 7), 35, -2, 7, 4, 4, BONE)

    m.box('tail', -9, 16, 24, 18, 16, 16, HIDE, veins)
    m.box('tail2', -7, 13, 38, 14, 12, 15, HIDE2, veins)
    m.box('tail2', -5, 12, 52, 10, 9, 13, HIDE2, veins)
    m.box('tail2', -7, 10, 64, 14, 12, 10, OBS, rim)  # a club at the end
    for s in (1, -1):
        spike('tail2', X(s, 4, 4), 22, 66, 4, 6, 5)
        m.box('tail2', X(s, 7, 6), 14, 67, 6, 4, 4, BONE)
    m.box('tail2', -2, 14, 74, 4, 4, 6, BONE)
    for bone, z, y in (('tail', 26, 32), ('tail', 33, 32), ('tail2', 41, 25), ('tail2', 47, 25), ('tail2', 55, 21)):
        spike(bone, -2.5, y, z, 5, 5, 4)
    return m


# ------------------------------------------------------------------------------------------------ Pig Bob
PINK = (222, 148, 124)
PINK2 = (190, 112, 96)
ARMOR = (62, 46, 52)
GOLD = (234, 186, 62)
GEM = (182, 70, 232)
HAIR = (236, 196, 92)
CAPE = (58, 34, 74)


def pigbob():
    m = Model()
    m.bone('root', (0, 0, 0))
    m.bone('body', (0, 16, 0))
    m.bone('head', (0, 31, 0), 'body')
    m.bone('cape', (0, 30, 6), 'body')
    for s, side in ((-1, 'r'), (1, 'l')):
        m.bone('arm_' + side, (12 * s, 28, 0), 'body')
        m.bone('leg_' + side, (5 * s, 16, 0))
    m.bone('sword', (-15, 14, -1), 'arm_r')

    def X(s, x0, w):
        return x0 if s > 0 else -x0 - w

    gold = trim(GOLD)
    for s, side in ((-1, 'r'), (1, 'l')):
        leg = 'leg_' + side
        m.box(leg, X(s, 2, 7), 3, -3.5, 7, 13, 7, PINK)
        m.box(leg, X(s, 2, 7), 0, -5, 7, 3, 9, PINK2)
        m.box(leg, X(s, 5, 1), 0, -5.2, 1, 3, 1, (110, 60, 54))
    m.box('body', -9, 19, -5, 18, 12, 11, ARMOR, gold)
    m.box('body', -8, 24, -6, 7, 6, 1, (80, 62, 68), gold)
    m.box('body', 1, 24, -6, 7, 6, 1, (80, 62, 68), gold)
    m.box('body', -2, 22, -6.5, 4, 5, 2, GOLD)
    m.box('body', -1, 23, -7, 2, 3, 1, GEM, glow=True)
    m.box('body', -7, 16, -4.5, 14, 3, 9, (48, 34, 40))
    m.box('body', -9.5, 14, -5.5, 19, 3, 12, (86, 58, 34), trim((60, 40, 26)))
    m.box('body', -3, 13, -6.5, 6, 5, 1, GOLD)
    m.box('body', -1, 14, -7, 2, 3, 1, GEM, glow=True)
    m.box('body', -3, 5, -6, 6, 9, 1, (66, 46, 48), gold)
    for s in (1, -1):
        m.box('body', X(s, 3, 6), 8, -5.5, 6, 6, 1, (92, 62, 40), gold)
        m.box('body', X(s, 9, 1), 8, -4, 1, 6, 8, (92, 62, 40), gold)
    for k, h in enumerate((24, 22, 25, 21, 24, 23)):
        m.box('cape', -12 + k * 4, 30 - h, 6 + (k % 2) * 0.2, 4, h, 1, CAPE, None)
    m.box('cape', -12, 29, 4, 24, 3, 3, CAPE)

    def face(f, x, y, w, h, seed):
        if f != 'N':
            return None
        for ex, out in ((3.4, -1), (w - 3.4, 1)):
            if line(x, y, ex + out * 2.0, 2.5, ex - out * 1.4, 4.0, 0.55):
                return (112, 62, 28)  # angry brow
            r = ellipse(x, y, ex, 5.1, 1.55, 1.05)
            if ellipse(x, y, ex - 0.45, 4.7, 0.28, 0.28) < 1:
                return (255, 255, 255)
            if ellipse(x, y, ex - out * 0.25, 5.15, 0.42, 0.6) < 1:
                return (16, 30, 60)
            if ellipse(x, y, ex - out * 0.25, 5.15, 0.85, 1.0) < 1:
                return (74, 156, 232)
            if r < 1:
                return (246, 244, 240)
            if r < 1.45:
                return (120, 66, 58)
        return None
    m.box('head', -7, 31, -6, 14, 12, 12, PINK, face)
    nose = lambda f, x, y, w, h, seed: None if f != 'N' else (92, 40, 36) if min(ellipse(x, y, 2.3, 2.7, 0.75, 1.15), ellipse(x, y, w - 2.3, 2.7, 0.75, 1.15)) < 1 else (240, 176, 152) if y < 1.0 else None
    m.box('head', -4, 32, -8, 8, 5, 2, (232, 164, 140), nose)
    for s in (1, -1):
        m.box('head', X(s, 4, 2), 30, -8, 2, 4, 2, (240, 232, 208), noise=0.04)
        m.box('head', X(s, 7, 4), 37, -2, 4, 6, 2, PINK2)
        m.box('head', X(s, 9, 2), 34, -2, 2, 4, 2, PINK2)
    m.box('head', 10, 31, -2.5, 2, 3, 2, GOLD)
    hair = None
    m.box('head', -7, 43, -6, 13, 3, 11, HAIR, hair)
    m.box('head', -4, 46, -7, 10, 2, 8, HAIR, hair)
    m.box('head', -8, 40, -7, 5, 4, 3, HAIR, hair)
    m.box('head', 2, 47, -6, 6, 2, 5, HAIR, hair)
    m.box('head', -7, 40, 5, 14, 3, 2, HAIR, hair)

    for s, side in ((-1, 'r'), (1, 'l')):
        arm = 'arm_' + side
        m.box(arm, X(s, 8, 10), 26, -6, 10, 6, 12, ARMOR, gold)
        m.box(arm, X(s, 10, 8), 32, -4, 8, 2, 8, ARMOR, gold)
        m.box(arm, X(s, 15, 4), 28, -2, 4, 4, 4, GEM, trim(GOLD), glow=True)
        m.box(arm, X(s, 10, 7), 20, -3.5, 7, 7, 7, PINK)
        m.box(arm, X(s, 9.5, 8), 15, -4, 8, 6, 8, ARMOR, gold)
        m.box(arm, X(s, 10, 7), 10, -3.5, 7, 5, 7, PINK)
    # the great sword, held point forward
    m.box('sword', 12.5, 11, 0, 3, 3, 7, (86, 54, 34))
    m.box('sword', 12, 10.5, 7, 4, 4, 3, GOLD)
    m.box('sword', 12, 7, -6, 4, 11, 3, GOLD)
    m.box('sword', 11.5, 10.5, -6.5, 5, 4, 2, (30, 150, 130), cracks((140, 255, 214), 0.7, True))
    def edge(f, x, y, w, h, seed):
        if f not in 'EW':
            return (112, 68, 108) if f == 'U' else None
        if y < 0.9 or y > h - 0.9:
            return mul(GOLD, 1.2 if y < 0.9 else 0.9)
        d = abs(y - h / 2 - (vnoise(x * 0.8, 0, seed) - 0.5) * 2.4)
        if d < 0.35:
            return ('glow', (246, 190, 255))
        if d < 0.95:
            return ('glow', GEM)
        return None
    m.box('sword', 13, 8, -34, 2, 9, 28, (74, 40, 70), edge)
    m.box('sword', 13, 9.5, -38, 2, 6, 4, GOLD)
    m.box('sword', 13, 11, -41, 2, 3, 3, (255, 224, 130))
    for c in m.cubes:  # into the right hand, on the viewer's left
        if c['bone'] == 'sword':
            c['o'] = (-c['o'][0] - c['s'][0], c['o'][1], c['o'][2])
    return m


# ------------------------------------------------------------------------------------------------ the weak looking muscle
SKIN = (192, 136, 100)
TANK = (112, 132, 84)
PANTS = (74, 56, 156)
BROWN = (88, 56, 34)


def face_paint(angry):
    dark = (48, 30, 20)

    def f(face, x, y, w, h, seed):
        hairline = 2.0 + 0.7 * vnoise(x * 1.6, 0, seed)
        if face != 'N':
            return BROWN if y < hairline else None
        if y < hairline:
            return BROWN
        for ex, out in ((2.6, -1), (w - 2.6, 1)):
            if angry:
                if line(x, y, ex + out * 1.5, 2.6, ex - out * 1.0, 3.8, 0.45):
                    return (26, 14, 8)
                if ellipse(x, y, ex, 4.5, 1.1, 0.65) < 1:
                    return ('glow', (255, 70, 40)) if ellipse(x, y, ex - out * 0.2, 4.5, 0.45, 0.5) < 1 else ('glow', (250, 240, 236))
            else:
                if line(x, y, ex + out * 1.3, 4.0, ex - out * 0.8, 3.0, 0.3):  # worried brows
                    return dark
                if ellipse(x, y, ex - out * 0.35, 4.85, 0.18, 0.18) < 1:
                    return (255, 255, 255)
                if ellipse(x, y, ex - out * 0.1, 5.1, 0.45, 0.62) < 1:
                    return dark
                if ellipse(x, y, ex, 5.1, 0.95, 0.75) < 1:
                    return (240, 238, 234)
                if ellipse(x, y, ex + out * 0.4, 6.4, 0.9, 0.45) < 1:
                    return (210, 128, 108)  # blush
        if abs(x - w / 2) < 0.45 and 5.0 < y < 6.5:
            return mul(SKIN, 1.1 if x < w / 2 else 0.84)
        if angry:
            if ellipse(x, y, w / 2, 7.9, 2.2, 0.85) < 1:
                return (238, 234, 226) if abs(y - 7.9) < 0.35 else (90, 26, 26)
        elif line(x, y, w / 2 - 0.9, 7.75, w / 2, 7.5, 0.24) or line(x, y, w / 2, 7.5, w / 2 + 0.9, 7.75, 0.24):
            return (132, 68, 58)
        return None
    return f


def knuckles(face, x, y, w, h, seed):
    if face not in 'UD' and y > h * 0.45 and abs(x % 1.5 - 0.75) < 0.13:
        return mul(SKIN, 0.72)
    return None


def arm_lines(face, x, y, w, h, seed):
    """The split between the muscles."""
    if face in 'UD':
        return None
    if abs(x - w / 2 - (y / h - 0.5) * 1.6) < 0.14 and 1.0 < y < h - 1.5:
        return mul(SKIN, 0.72)
    if abs(y - h * 0.62 - ((x / w - 0.5) ** 2) * 3.0) < 0.13:
        return mul(SKIN, 0.78)
    return None


def muscle():
    m = Model()
    m.bone('root', (0, 0, 0))
    m.bone('body', (0, 12, 0))
    m.bone('head', (0, 24, 0), 'body')
    m.bone('sweat', (0, 24, 0), 'head')
    for s, side in ((-1, 'r'), (1, 'l')):
        m.bone('arm_' + side, (8 * s, 22, 0), 'body')
        m.bone('forearm_' + side, (10 * s, 16, 0), 'arm_' + side)
        m.bone('leg_' + side, (3 * s, 12, 0))

    def X(s, x0, w):
        return x0 if s > 0 else -x0 - w

    for s, side in ((-1, 'r'), (1, 'l')):
        leg = 'leg_' + side
        m.box(leg, X(s, 0.5, 5), 2, -2.5, 5, 10, 5, PANTS)
        m.box(leg, X(s, 0.5, 5), 0, -3, 5, 2, 6, (112, 112, 118))
        arm, fore = 'arm_' + side, 'forearm_' + side
        m.box(arm, X(s, 6, 8), 18, -4, 8, 7, 8, SKIN, arm_lines)
        m.box(arm, X(s, 7, 7), 14, -3.5, 7, 5, 7, SKIN)
        m.box(fore, X(s, 6.5, 8), 7, -4, 8, 8, 8, SKIN, arm_lines)
        m.box(fore, X(s, 7.5, 6), 3, -3, 6, 4, 6, SKIN, knuckles)
    def neck(f, x, y, w, h, seed):
        if f != 'N':
            return None
        d = 4.2 - abs(x - w / 2) * 0.95 - y
        if d > 0:
            return SKIN
        if d > -0.55:
            return mul(TANK, 0.68)  # the hem
        if abs(y - 5.4) < 0.14 and 1.0 < abs(x - w / 2) < w / 2 - 1.0 or abs(x - w / 2) < 0.12 and y > 4.4:
            return mul(TANK, 0.8)
        return None
    m.box('body', -6, 17, -3.5, 12, 7, 7, TANK, neck)
    m.box('body', -5, 13, -3, 10, 4, 6, TANK)
    m.box('body', -5.5, 10, -3, 11, 3, 6, PANTS)
    m.box('head', -5, 24, -4.5, 10, 10, 9, SKIN, face_paint(False), noise=0.05)
    m.box('head', -5.5, 32, -5, 11, 3, 10, BROWN)
    for s in (1, -1):
        m.box('head', X(s, 5, 1), 27, -2, 1, 3, 3, SKIN)
    for x, y in ((-4.5, 29), (-0.5, 33), (4, 27.5), (-5.8, 26)):
        m.box('sweat', x, y, -5.6, 1, 2, 1, (130, 200, 255), noise=0.05, glow=True)
    return m


MATERIALS = {HIDE: 'scale', HIDE2: 'scale', (98, 64, 76): 'scale', (92, 58, 66): 'scale', BELLY: 'belly', OBS: 'crystal',
             BONE: 'bone', (236, 218, 180): 'bone', MEMB: 'membrane', PINK: 'skin', PINK2: 'skin', (232, 164, 140): 'skin',
             ARMOR: 'metal', (80, 62, 68): 'metal', (92, 62, 40): 'metal', (86, 58, 34): 'metal', (66, 46, 48): 'metal', GOLD: 'gold',
             HAIR: 'hair', BROWN: 'hair', CAPE: 'cloth', TANK: 'cloth', PANTS: 'cloth', SKIN: 'muscle'}

MODELS = {'dragerion': dragerion, 'pig_bob': pigbob, 'weak_muscle': muscle}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=1)


def drop(item, lo, hi):
    return {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': item, 'functions': [
        {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}},
        {'function': 'minecraft:looting_enchant', 'count': {'min': 0, 'max': 1}}]}]}


LOOT = {
    'dragerion': [('minecraft:nether_star', 1, 2), ('minecraft:netherite_ingot', 3, 6), ('irons_spellbooks:legendary_ink', 2, 4),
                  ('irons_spellbooks:arcane_essence', 16, 32)],
    'pig_bob': [('minecraft:netherite_ingot', 4, 8), ('minecraft:enchanted_golden_apple', 2, 4), ('minecraft:gold_block', 8, 16),
                ('irons_spellbooks:legendary_ink', 2, 4)],
    'weak_muscle': [('minecraft:echo_shard', 6, 12), ('minecraft:diamond', 12, 24), ('minecraft:cooked_beef', 32, 64),
                    ('irons_spellbooks:legendary_ink', 2, 4)],
}
BIOMES = {
    'dragerion': ['minecraft:nether_wastes', 'minecraft:crimson_forest', 'minecraft:soul_sand_valley', 'minecraft:basalt_deltas'],
    'pig_bob': ['minecraft:the_end', 'minecraft:end_midlands', 'minecraft:end_highlands'],
    'weak_muscle': ['minecraft:deep_dark'],
}
NAMES = {'dragerion': ('超神星ドラゲリオン', 'Supernova Dragerion'),
         'pig_bob': ('終焉の覇王 ピッグ・ボブ', 'Pig Bob, Overlord of the End'),
         'weak_muscle': ('弱そうなフツメンの筋肉', 'Weak-looking Ordinary Muscle')}

SAYS = [('すみません、いきます…!', 'Sorry, here goes...!'), ('本当にごめんなさい!', 'I am really sorry!'),
        ('あの、手が勝手に…!', 'Um, my hands are moving on their own...!'), ('よ、避けてくださいね…?', 'P-please dodge...?'),
        ('……もう、本気を出します。', '...Fine. No more holding back.')]


def main():
    for name, make in MODELS.items():
        m = make()
        m.pack()
        write(ROOT + 'geo/%s.geo.json' % name, m.geo(name))
        os.makedirs(ROOT + 'textures/entity', exist_ok=True)
        tex, glow = m.textures()
        tex.save(ROOT + 'textures/entity/%s.png' % name)
        glow.save(ROOT + 'textures/entity/%s_glow.png' % name)
        if name == 'weak_muscle':  # the same man, no longer holding back
            next(c for c in m.cubes if c['bone'] == 'head' and c['s'] == (10, 10, 9))['paint'] = face_paint(True)
            tex, glow = m.textures()
            tex.save(ROOT + 'textures/entity/%s_angry.png' % name)
        write(ROOT + 'animations/%s.animation.json' % name,
              {'format_version': '1.8.0', 'animations': {'blank': {'loop': True, 'animation_length': 1}}})
        write(ROOT + 'models/item/%s_spawn_egg.json' % name, {'parent': 'minecraft:item/template_spawn_egg'})
        write(DATA + 'loot_tables/entities/%s.json' % name, {'type': 'minecraft:entity', 'pools': [drop(*d) for d in LOOT[name]]})
        write(DATA + 'forge/biome_modifier/%s_spawns.json' % name, {'type': 'forge:add_spawns', 'biomes': BIOMES[name],
              'spawners': {'type': 'arcane_additions:' + name, 'weight': 1, 'minCount': 1, 'maxCount': 1}})
    for lang, i in (('ja_jp', 0), ('en_us', 1)):
        path = ROOT + 'lang/%s.json' % lang
        data = json.load(open(path, encoding='utf-8')) if os.path.exists(path) else {}
        for name, names in NAMES.items():
            data['entity.arcane_additions.' + name] = names[i]
            data['item.arcane_additions.%s_spawn_egg' % name] = names[i] + ('のスポーンエッグ' if i == 0 else ' Spawn Egg')
        for n, line in enumerate(SAYS):
            data['boss.arcane_additions.muscle.%d' % (n + 1)] = line[i]
        write(path, data)


if __name__ == '__main__':
    main()
