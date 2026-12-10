"""Generates the geo models, textures and (blank) animation files of the two mobs of Arcane Additions:
the Labyrinth Minotaur (boss) and the Fenrir Cub (tameable pet). Run from the repo root.
All walking, breathing, attack and sitting motion is done in code (see the Java model classes); the animation
files only hold a blank animation that GeckoLib needs."""
import json, os, math
from PIL import Image, ImageFilter, ImageChops

ROOT = 'src/main/resources/assets/arcane_additions/'
K = 4  # texture detail: texels per model pixel


def hsh(x, y, s=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) % 1000 / 1000.0


def cl(v):
    return max(0, min(255, int(v)))


def mulc(c, f):
    return tuple(cl(v * f) for v in c)


def mixc(a, b, t):
    return tuple(cl(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Cube:
    def __init__(self, bone, origin, size, base, noise=0.06, detail=None, glow=None, inflate=0.0, grad=0.0):
        self.bone = bone
        self.o = origin
        self.s = size
        self.base = base
        self.noise = noise
        self.detail = detail
        self.glow = glow
        self.inflate = inflate
        self.grad = grad
        self.u = self.v = 0

    @property
    def fw(self):
        return 2 * (self.s[0] + self.s[2])

    @property
    def fh(self):
        return self.s[1] + self.s[2]


class Model:
    def __init__(self, ident, bones, cubes, sizes):
        self.ident = ident
        self.bones = bones
        self.cubes = cubes
        self.sizes = sizes

    def pack(self):
        for size in self.sizes:
            if self._try(size):
                self.size = size
                return
        raise RuntimeError('texture too small')

    def _try(self, size):
        x = y = rowh = 0
        for c in sorted(self.cubes, key=lambda c: -c.fh):
            if x + c.fw > size:
                x = 0
                y += rowh
                rowh = 0
            if y + c.fh > size:
                return False
            c.u, c.v = x, y
            x += c.fw
            rowh = max(rowh, c.fh)
        return True

    def geo(self):
        bones = []
        for b in self.bones:
            d = {'name': b['name'], 'pivot': b['pivot']}
            if b.get('parent'):
                d['parent'] = b['parent']
            cs = []
            for c in self.cubes:
                if c.bone == b['name']:
                    cd = {'origin': list(c.o), 'size': list(c.s), 'uv': [c.u, c.v]}
                    if c.inflate:
                        cd['inflate'] = c.inflate
                    cs.append(cd)
            if cs:
                d['cubes'] = cs
            bones.append(d)
        return {
            'format_version': '1.12.0',
            'minecraft:geometry': [{
                'description': {
                    'identifier': 'geometry.' + self.ident,
                    'texture_width': self.size, 'texture_height': self.size,
                    'visible_bounds_width': 6, 'visible_bounds_height': 6,
                    'visible_bounds_offset': [0, 1.5, 0]},
                'bones': bones}]}

    def textures(self):
        """Paints the textures at K times the resolution of the layout. The geo file keeps the small texture size,
        so the UV coordinates (which are normalised) stay valid for the big PNG."""
        S = self.size
        T = S * K
        tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
        glow = Image.new('RGBA', (T, T), (0, 0, 0, 255))
        shade = {'U': 1.12, 'D': 0.7, 'N': 1.0, 'S': 0.88, 'E': 0.94, 'W': 0.94}
        for ci, c in enumerate(self.cubes):
            w, h, d = c.s
            u, v = c.u, c.v
            faces = {'N': (u + d, v + d, w, h), 'S': (u + 2 * d + w, v + d, w, h),
                     'E': (u, v + d, d, h), 'W': (u + d + w, v + d, d, h),
                     'U': (u + d, v, w, d), 'D': (u + d + w, v, w, d)}
            for f, (x0, y0, fw, fh) in faces.items():
                FW, FH = fw * K, fh * K
                # decals and glow are described on the small grid, then smoothed up to the big one
                dec = Image.new('RGBA', (fw, fh), (0, 0, 0, 0))
                gl = Image.new('RGBA', (fw, fh), (0, 0, 0, 0))
                for j in range(fh):
                    for i in range(fw):
                        if c.detail:
                            ov = c.detail(f, i, j, fw, fh)
                            if ov:
                                dec.putpixel((i, j), tuple(ov) + (255,))
                        if c.glow:
                            g2 = c.glow(f, i, j, fw, fh)
                            if g2:
                                gl.putpixel((i, j), tuple(g2) + (255,))
                dec_big = soft(dec, FW, FH)
                gl_big = soft(gl, FW, FH)
                face_tex = Image.new('RGBA', (FW, FH))
                face_glow = Image.new('RGBA', (FW, FH), (0, 0, 0, 255))
                bx, by = (x0 * K), (y0 * K)
                for j in range(FH):
                    for i in range(FW):
                        X, Y = bx + i, by + j
                        side = f in 'NSEW'
                        g = 1.0 - c.grad * (j / max(1, FH)) if side else 1.0
                        n = (hsh(X // 2, Y // 2, ci) - 0.5) * 2 * c.noise          # coarse mottling
                        n += (hsh(X, Y, 11 + ci) - 0.5) * 0.07                       # fine grain
                        streak = hsh(X if side else Y, 5, ci) - 0.5                 # fur / grain streaks
                        n += streak * (0.10 if c.noise >= 0.05 else 0.04)
                        if hsh(X, Y // 3, 17) < 0.025:                              # light flecks
                            n += 0.10
                        dd = min(i, j, FW - 1 - i, FH - 1 - j)
                        ao = 1.0 - 0.10 * max(0.0, 1.0 - dd / (K * 0.8))            # soft edge darkening
                        col = mulc(c.base, shade[f] * g * ao * (1 + n))
                        da = dec_big.getpixel((i, j))
                        if da[3]:
                            a = da[3] / 255.0
                            dcol = mulc(da[:3], 1 + (hsh(X, Y, 23) - 0.5) * 0.06)
                            col = mixc(col, dcol, a)
                        ga = gl_big.getpixel((i, j))
                        if ga[3]:
                            a = ga[3] / 255.0
                            col = mixc(col, ga[:3], a)
                            face_glow.putpixel((i, j), tuple(cl(v2 * a) for v2 in ga[:3]) + (255,))
                        face_tex.putpixel((i, j), col + (255,))
                if c.glow:
                    halo = face_glow.filter(ImageFilter.GaussianBlur(K * 0.7)).point(lambda v2: int(v2 * 0.55))
                    face_glow = ImageChops.add(face_glow, halo)
                tex.paste(face_tex, (bx, by))
                glow.paste(face_glow, (bx, by))
        return tex, glow


def soft(img, W, H):
    """Upscales a small RGBA decal layer with smooth, rounded edges (alpha is re-sharpened a little)."""
    big = img.resize((W, H), Image.BICUBIC)
    r, g, b, a = big.split()
    a = a.point(lambda v: cl((v - 100) * 2.6))
    # colours near edges are blended with transparent black, so take them from a nearest-neighbour upscale
    near = img.resize((W, H), Image.NEAREST)
    nr, ng, nb, _ = near.split()
    return Image.merge('RGBA', (nr, ng, nb, a))


def px(*points):
    s = set(points)
    return lambda i, j: (i, j) in s


def only(face, pred, color):
    def f(fc, i, j, fw, fh):
        return color if fc == face and pred(i, j) else None
    return f


def combine(*fns):
    def f(fc, i, j, fw, fh):
        for fn in fns:
            r = fn(fc, i, j, fw, fh)
            if r:
                return r
        return None
    return f


# ------------------------------------------------------------------------------------------------------------
# Fenrir Cub
# ------------------------------------------------------------------------------------------------------------
FUR = (226, 232, 240)
FUR2 = (196, 206, 222)
FURL = (240, 245, 250)
GRAY = (128, 142, 166)
DARK = (78, 90, 112)
NOSE = (30, 34, 46)
BLUE = (96, 196, 255)
BLUE2 = (176, 232, 255)
LAV = (205, 178, 214)
PAW = (116, 128, 152)


def fenrir():
    bones = [
        {'name': 'root', 'pivot': [0, 0, 0]},
        {'name': 'body', 'parent': 'root', 'pivot': [0, 9, 0]},
        {'name': 'head', 'parent': 'body', 'pivot': [0, 11, -5]},
        {'name': 'jaw', 'parent': 'head', 'pivot': [0, 8.5, -11]},
        {'name': 'ear_l', 'parent': 'head', 'pivot': [-2.5, 14.5, -8]},
        {'name': 'ear_r', 'parent': 'head', 'pivot': [2.5, 14.5, -8]},
        {'name': 'tail', 'parent': 'body', 'pivot': [0, 11.5, 5]},
        {'name': 'tail_tip', 'parent': 'tail', 'pivot': [0, 12, 9]},
        {'name': 'leg_fl', 'parent': 'root', 'pivot': [-2.5, 7, -3.5]},
        {'name': 'leg_fr', 'parent': 'root', 'pivot': [2.5, 7, -3.5]},
        {'name': 'leg_bl', 'parent': 'root', 'pivot': [-2.5, 7, 3.5]},
        {'name': 'leg_br', 'parent': 'root', 'pivot': [2.5, 7, 3.5]},
    ]
    eyes = {(1, 2): BLUE2, (2, 2): BLUE2, (4, 2): BLUE2, (5, 2): BLUE2,
            (1, 3): BLUE, (2, 3): BLUE, (4, 3): BLUE, (5, 3): BLUE, (3, 0): BLUE, (3, 1): BLUE}
    head_glow = lambda f, i, j, fw, fh: eyes.get((i, j)) if f == 'N' else None
    head_detail = only('N', px((1, 1), (2, 1), (4, 1), (5, 1)), GRAY)
    rune = [(5, 1), (5, 2), (5, 3), (5, 4), (4, 2), (3, 1), (6, 2), (7, 1), (6, 4), (7, 5)]
    body_glow = lambda f, i, j, fw, fh: BLUE if f in 'EW' and (i, j) in rune else None
    stripe = lambda f, i, j, fw, fh: mixc(GRAY, DARK, j / max(1, fh)) if f == 'U' and 2 <= i <= 4 else None
    cubes = [
        Cube('body', (-3.5, 6.5, -5), (7, 6, 10), FUR, 0.05, stripe, body_glow, 0, 0.12),
        Cube('body', (-4, 6, -6), (8, 7, 4), FURL, 0.05),
        Cube('body', (-4, 7, 1.5), (8, 5, 4), FUR, 0.05, None, None, 0, 0.1),
        Cube('body', (-1, 7.5, -6.8), (2, 2, 1), BLUE, 0.0, None, lambda f, i, j, fw, fh: BLUE),
        Cube('head', (-3.5, 8.5, -11), (7, 6, 6), FUR, 0.05, head_detail, head_glow),
        Cube('head', (-2, 8.5, -14.5), (4, 3, 4), FUR, 0.04,
             only('N', px((1, 0), (2, 0)), NOSE)),
        Cube('head', (-4.5, 8.5, -10), (1, 3, 3), FURL, 0.05),
        Cube('head', (3.5, 8.5, -10), (1, 3, 3), FURL, 0.05),
        Cube('jaw', (-1.5, 7.5, -14), (3, 1, 3), FUR2, 0.03,
             lambda f, i, j, fw, fh: (232, 130, 150) if f == 'U' else None),
        Cube('ear_l', (-3.5, 14.5, -9), (2, 3, 2), GRAY, 0.05, only('N', lambda i, j: j >= 1, LAV)),
        Cube('ear_r', (1.5, 14.5, -9), (2, 3, 2), GRAY, 0.05, only('N', lambda i, j: j >= 1, LAV)),
        Cube('tail', (-1.5, 10.5, 5), (3, 3, 4), FUR, 0.05),
        Cube('tail_tip', (-2, 10, 9), (4, 4, 5), BLUE2, 0.05, None,
             lambda f, i, j, fw, fh: BLUE if f == 'S' and 1 <= i <= 2 and 1 <= j <= 2 else None, 0, 0.1),
    ]
    for name, x, z in (('leg_fl', -4, -5), ('leg_fr', 1, -5), ('leg_bl', -4, 2), ('leg_br', 1, 2)):
        cubes.append(Cube(name, (x, 1, z), (3, 6, 3), FUR, 0.05, None, None, 0, 0.1))
        cubes.append(Cube(name, (x, 0, z - 0.6), (3, 2, 4), PAW, 0.06, None, None, 0.2))
    return Model('fenrir_cub', bones, cubes, [64, 128])


# ------------------------------------------------------------------------------------------------------------
# Labyrinth Minotaur
# ------------------------------------------------------------------------------------------------------------
FURM = (96, 60, 42)
FURM2 = (70, 44, 32)
CHEST = (150, 108, 80)
SKIN = (120, 78, 56)
HORN = (232, 224, 200)
GOLD = (232, 190, 64)
LEATHER = (66, 44, 32)
IRON = (108, 114, 126)
HOOF = (38, 32, 32)
WOOD = (116, 82, 50)
STEEL = (176, 182, 196)
EDGE = (226, 232, 242)
REDG = (255, 70, 50)
CLOTH = (120, 30, 36)


def minotaur():
    bones = [
        {'name': 'root', 'pivot': [0, 0, 0]},
        {'name': 'leg_l', 'parent': 'root', 'pivot': [-4.5, 19, 0]},
        {'name': 'leg_r', 'parent': 'root', 'pivot': [4.5, 19, 0]},
        {'name': 'body', 'parent': 'root', 'pivot': [0, 19, 0]},
        {'name': 'torso', 'parent': 'body', 'pivot': [0, 22, 0]},
        {'name': 'head', 'parent': 'torso', 'pivot': [0, 35, -2]},
        {'name': 'horn_l', 'parent': 'head', 'pivot': [-4.5, 41, -5.5]},
        {'name': 'horn_r', 'parent': 'head', 'pivot': [4.5, 41, -5.5]},
        {'name': 'arm_l', 'parent': 'torso', 'pivot': [-12, 34, 0]},
        {'name': 'forearm_l', 'parent': 'arm_l', 'pivot': [-12, 24, 0]},
        {'name': 'arm_r', 'parent': 'torso', 'pivot': [12, 34, 0]},
        {'name': 'forearm_r', 'parent': 'arm_r', 'pivot': [12, 24, 0]},
        {'name': 'axe', 'parent': 'forearm_r', 'pivot': [12, 10, 0]},
    ]
    eye = {(1, 3), (2, 3), (6, 3), (7, 3), (1, 4), (2, 4), (6, 4), (7, 4)}
    head_glow = lambda f, i, j, fw, fh: REDG if f == 'N' and (i, j) in eye else None
    head_detail = only('N', lambda i, j: j == 2 and i not in (0, 8), FURM2)
    nostril = only('N', px((1, 2), (3, 2)), (30, 20, 18))
    belt_detail = only('N', lambda i, j: 6 <= i <= 7, GOLD)
    stud = lambda f, i, j, fw, fh: (170, 176, 190) if (i % 3 == 1 and j % 3 == 1) else None
    rune = {(4, 3), (4, 4), (4, 5), (3, 4), (5, 4), (4, 2)}
    blade_glow = lambda f, i, j, fw, fh: REDG if f in 'EW' and (i, j) in rune else None
    blade_edge = lambda f, i, j, fw, fh: EDGE if f in 'EW' and (i in (0, 8) or j in (0, 8)) else None
    cubes = [
        # legs
        Cube('leg_l', (-7.5, 5, -3.5), (6, 14, 7), FURM, 0.08, None, None, 0, 0.2),
        Cube('leg_l', (-8, 0, -4.5), (7, 5, 9), HOOF, 0.08),
        Cube('leg_r', (1.5, 5, -3.5), (6, 14, 7), FURM, 0.08, None, None, 0, 0.2),
        Cube('leg_r', (1, 0, -4.5), (7, 5, 9), HOOF, 0.08),
        # hips, belt, loincloth
        Cube('body', (-6.5, 17, -4), (13, 6, 8), FURM, 0.08),
        Cube('body', (-7, 19, -4.5), (14, 3, 9), LEATHER, 0.05, belt_detail),
        Cube('body', (-4.5, 9, -5.1), (9, 9, 1), CLOTH, 0.06,
             only('N', lambda i, j: j >= 7 or i in (0, 8), GOLD)),
        # torso
        Cube('torso', (-9.5, 22, -5.5), (19, 13, 11), FURM, 0.09, None, None, 0, 0.1),
        Cube('torso', (-8, 23, -6.3), (16, 9, 1), CHEST, 0.06,
             only('N', lambda i, j: i == 8 or j == 4, mulc(CHEST, 0.8))),
        Cube('torso', (-8, 33, -2), (16, 4, 8), FURM2, 0.1),
        # head
        Cube('head', (-3.5, 34, -6), (7, 3, 6), FURM2, 0.08),
        Cube('head', (-4.5, 35, -10), (9, 9, 9), FURM, 0.08, head_detail, head_glow),
        Cube('head', (-2.5, 35, -14), (5, 4, 4), CHEST, 0.06, nostril),
        Cube('head', (-1.5, 33, -14.6), (3, 2, 1), GOLD, 0.03),
        Cube('head', (-8.5, 38, -6), (4, 2, 2), SKIN, 0.05),
        Cube('head', (4.5, 38, -6), (4, 2, 2), SKIN, 0.05),
        # horns
        Cube('horn_l', (-9, 40, -6.5), (5, 3, 3), HORN, 0.04),
        Cube('horn_l', (-11, 41, -6.5), (3, 5, 3), HORN, 0.04),
        Cube('horn_l', (-11, 46, -8), (2, 2, 4), mulc(HORN, 0.85), 0.04),
        Cube('horn_r', (4, 40, -6.5), (5, 3, 3), HORN, 0.04),
        Cube('horn_r', (8, 41, -6.5), (3, 5, 3), HORN, 0.04),
        Cube('horn_r', (9, 46, -8), (2, 2, 4), mulc(HORN, 0.85), 0.04),
        # left arm
        Cube('arm_l', (-15, 24, -3.5), (6, 11, 7), SKIN, 0.08, None, None, 0, 0.15),
        Cube('forearm_l', (-15.5, 12, -4), (7, 12, 8), FURM, 0.08, None, None, 0, 0.1),
        Cube('forearm_l', (-16, 13, -4.5), (8, 5, 9), IRON, 0.05, stud),
        Cube('forearm_l', (-15, 8, -3.5), (6, 4, 7), SKIN, 0.07),
        # right arm
        Cube('arm_r', (9, 24, -3.5), (6, 11, 7), SKIN, 0.08, None, None, 0, 0.15),
        Cube('forearm_r', (8.5, 12, -4), (7, 12, 8), FURM, 0.08, None, None, 0, 0.1),
        Cube('forearm_r', (8, 13, -4.5), (8, 5, 9), IRON, 0.05, stud),
        Cube('forearm_r', (9, 8, -3.5), (6, 4, 7), SKIN, 0.07),
        # labrys: haft, two blades, pommel
        Cube('axe', (11, 2, -1), (2, 32, 2), WOOD, 0.08),
        Cube('axe', (11, 26, -10), (2, 9, 9), STEEL, 0.05, blade_edge, blade_glow),
        Cube('axe', (11, 26, 1), (2, 9, 9), STEEL, 0.05, blade_edge, blade_glow),
        Cube('axe', (10.5, 33.5, -1.5), (3, 2, 3), GOLD, 0.03),
    ]
    return Model('labyrinth_minotaur', bones, cubes, [128, 256])


def write_all(model, tex_name):
    model.pack()
    os.makedirs(ROOT + 'geo', exist_ok=True)
    os.makedirs(ROOT + 'textures/entity', exist_ok=True)
    os.makedirs(ROOT + 'animations', exist_ok=True)
    with open(ROOT + 'geo/%s.geo.json' % tex_name, 'w') as f:
        json.dump(model.geo(), f)
    tex, glow = model.textures()
    tex.save(ROOT + 'textures/entity/%s.png' % tex_name)
    glow.save(ROOT + 'textures/entity/%s_glow.png' % tex_name)
    anim = {'format_version': '1.8.0', 'animations': {'blank': {
        'loop': True, 'animation_length': 1.0,
        'bones': {'root': {'rotation': {'0.0': {'vector': [0, 0, 0]}, '1.0': {'vector': [0, 0, 0]}}}}}}}
    with open(ROOT + 'animations/%s.animation.json' % tex_name, 'w') as f:
        json.dump(anim, f)


if __name__ == '__main__':
    write_all(fenrir(), 'fenrir_cub')
    write_all(minotaur(), 'labyrinth_minotaur')
    print('mob models and textures written')
