"""Generates the geo models, textures and (blank) animation files of the two mobs of Arcane Additions:
the Labyrinth Minotaur (boss) and the Fenrir Cub (tameable pet). Run from the repo root.
All walking, breathing, attack and sitting motion is done in code (see the Java model classes); the animation
files only hold a blank animation that GeckoLib needs."""
import json, os, math
from PIL import Image, ImageFilter, ImageChops

ROOT = 'src/main/resources/assets/arcane_additions/'


def hsh(x, y, s=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) % 1000 / 1000.0


def cl(v):
    return max(0, min(255, int(v)))


def mulc(c, f):
    return tuple(cl(v * f) for v in c)


def mixc(a, b, t):
    return tuple(cl(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Cube:
    def __init__(self, bone, origin, size, base, noise=0.06, detail=None, glow=None, inflate=0.0, grad=0.0, smooth=False):
        self.smooth = smooth  # polished metal: no edge darkening, no fur streaks, so slices join seamlessly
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
        self.k = 4  # texture detail: texels per model pixel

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
        K = self.k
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
                        if c.smooth:
                            n *= 0.4
                            ao = 1.0
                        else:
                            streak = hsh(X if side else Y, 5, ci) - 0.5             # fur / grain streaks
                            n += streak * (0.10 if c.noise >= 0.05 else 0.04)
                            if hsh(X, Y // 3, 17) < 0.025:                          # light flecks
                                n += 0.10
                            dd = min(i, j, FW - 1 - i, FH - 1 - j)
                            ao = 1.0 - 0.10 * max(0.0, 1.0 - dd / (K * 0.8))        # soft edge darkening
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


def rnd(bone, o, s, base, noise=0.05, ns=None, ew=None, glow_ns=None, glow_ew=None, grad=0.0, c=1):
    """A 'rounded' block: the same box several times, each with one pair of edges cut back by c pixels.
    The overlap looks like a chamfered, rounder shape. Details for the north/south faces go on the cube that shows
    them, details for the other faces on the cube that shows those. Axes shorter than 4 are not cut."""
    x, y, z = o
    w, h, d = s
    cuts = [ax for ax, n in enumerate((w, h, d)) if n >= 4]
    if len(cuts) < 2:
        return [Cube(bone, o, s, base, noise, ns or ew, glow_ns or glow_ew, 0, grad)]
    out = []
    for k, ax in enumerate(cuts):
        oo = [x, y, z]
        ss = [w, h, d]
        oo[ax] += c
        ss[ax] -= 2 * c
        det = gl = None
        if ax == 1 and ns:        # y inset: shows north/south
            det, gl = ns, glow_ns
        if ax == 2 and ew:        # z inset: shows east/west/up/down
            det, gl = ew, glow_ew
        out.append(Cube(bone, tuple(oo), tuple(ss), base, noise,
                        _faces(det, 'NS') if ax == 1 else (_faces(det, 'EWUD') if ax == 2 else None),
                        _faces(gl, 'NS') if ax == 1 else (_faces(gl, 'EWUD') if ax == 2 else None),
                        0.03 * k, grad))
    return out


def _faces(fn, faces):
    if fn is None:
        return None
    return lambda f, i, j, fw, fh: fn(f, i, j, fw, fh) if f in faces else None


def fenrir():
    bones = [
        {'name': 'root', 'pivot': [0, 0, 0]},
        {'name': 'body', 'parent': 'root', 'pivot': [0, 9, 0]},
        {'name': 'head', 'parent': 'body', 'pivot': [0, 11, -5]},
        {'name': 'jaw', 'parent': 'head', 'pivot': [0, 8.5, -12.5]},
        {'name': 'ear_l', 'parent': 'head', 'pivot': [-2.7, 16, -9]},
        {'name': 'ear_r', 'parent': 'head', 'pivot': [2.7, 16, -9]},
        {'name': 'tail', 'parent': 'body', 'pivot': [0, 12.5, 6]},
        {'name': 'tail_tip', 'parent': 'tail', 'pivot': [0, 12.5, 10]},
        {'name': 'leg_fl', 'parent': 'root', 'pivot': [-3, 7, -5]},
        {'name': 'leg_fr', 'parent': 'root', 'pivot': [3, 7, -5]},
        {'name': 'leg_bl', 'parent': 'root', 'pivot': [-3, 7, 4]},
        {'name': 'leg_br', 'parent': 'root', 'pivot': [3, 7, 4]},
    ]
    # face (9 wide, 6 tall on the front of the rounded head): big glowing eyes with a dark pupil and lining
    eyes = {(1, 2): BLUE, (1, 3): BLUE2, (2, 3): BLUE2, (7, 2): BLUE, (7, 3): BLUE2, (6, 3): BLUE2, (4, 0): BLUE,
            (4, 1): BLUE}
    head_glow = lambda f, i, j, fw, fh: eyes.get((i, j)) if f == 'N' else None
    lining = {(1, 1), (2, 1), (6, 1), (7, 1), (0, 2), (0, 3), (8, 2), (8, 3), (2, 2), (6, 2)}
    head_detail = lambda f, i, j, fw, fh: ((NOSE if (i, j) in ((2, 2), (6, 2)) else DARK)
                                           if f == 'N' and (i, j) in lining else None)
    rune = {(4, 1), (4, 2), (4, 3), (4, 4), (4, 5), (5, 2), (6, 1), (5, 3), (6, 4)}
    body_glow = lambda f, i, j, fw, fh: BLUE if f in 'EW' and (i, j) in rune else None
    stripe = lambda f, i, j, fw, fh: mixc(GRAY, DARK, j / max(1, fh)) if f == 'U' and 3 <= i <= 5 else None
    cubes = []
    cubes += rnd('body', (-4.5, 5.5, -5), (9, 8, 11), FUR, 0.05, ew=stripe, glow_ew=body_glow, grad=0.12)
    cubes += rnd('body', (-4.5, 5.5, -7.5), (9, 7, 3), FURL, 0.05)
    cubes += rnd('body', (-4.5, 5.5, 3), (9, 7, 4), FUR2, 0.05, grad=0.1)
    cubes.append(Cube('body', (-1, 8, -8), (2, 2, 1), BLUE, 0.0, None, lambda f, i, j, fw, fh: BLUE))
    cubes += rnd('head', (-4.5, 8, -12.5), (9, 8, 8), FUR, 0.05, ns=head_detail, glow_ns=head_glow)
    cubes.append(Cube('head', (-2, 8.5, -15.5), (4, 3, 3), FURL, 0.04))
    cubes.append(Cube('head', (-1, 10.2, -16.2), (2, 1, 1), NOSE, 0.0))
    cubes.append(Cube('head', (-5.5, 8.5, -11), (2, 3, 3), FURL, 0.05))
    cubes.append(Cube('head', (3.5, 8.5, -11), (2, 3, 3), FURL, 0.05))
    cubes.append(Cube('jaw', (-1.5, 7.5, -15.5), (3, 1, 3), FUR2, 0.03,
                      lambda f, i, j, fw, fh: (232, 130, 150) if f == 'U' else None))
    cubes.append(Cube('ear_l', (-4.2, 16, -10), (3, 4, 2), GRAY, 0.05, only('N', lambda i, j: i == 1 and j >= 1, LAV)))
    cubes.append(Cube('ear_r', (1.2, 16, -10), (3, 4, 2), GRAY, 0.05, only('N', lambda i, j: i == 1 and j >= 1, LAV)))
    cubes += rnd('tail', (-2, 10.5, 6), (4, 4, 4), FUR, 0.05)
    cubes += rnd('tail_tip', (-2.5, 10, 10), (5, 5, 5), BLUE2, 0.05, ns=lambda f, i, j, fw, fh: None,
                 glow_ns=lambda f, i, j, fw, fh: BLUE if f == 'S' and 1 <= i <= 3 and j == 1 else None, grad=0.1)
    for name, x, z in (('leg_fl', -4.5, -6.5), ('leg_fr', 1.5, -6.5), ('leg_bl', -4.5, 2.5), ('leg_br', 1.5, 2.5)):
        cubes.append(Cube(name, (x, 1, z), (3, 6, 3), FUR, 0.05, None, None, 0, 0.1))
        cubes.append(Cube(name, (x - 0.5, 0, z - 0.6), (4, 2, 4), PAW, 0.06, None, None, 0.2))
    return Model('fenrir_cub', bones, cubes, [64, 128, 256])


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
        {'name': 'axe_head', 'parent': 'axe', 'pivot': [12, 10, 0]},  # spins around the haft
    ]
    eye = {(1, 3), (2, 3), (6, 3), (7, 3), (1, 4), (2, 4), (6, 4), (7, 4)}
    head_glow = lambda f, i, j, fw, fh: REDG if f == 'N' and (i, j) in eye else None
    head_detail = only('N', lambda i, j: j == 2 and i not in (0, 8), FURM2)
    nostril = only('N', px((1, 2), (3, 2)), (30, 20, 18))
    belt_detail = only('N', lambda i, j: 6 <= i <= 7, GOLD)
    stud = lambda f, i, j, fw, fh: (170, 176, 190) if (i % 3 == 1 and j % 3 == 1) else None
    pec_detail = only('N', lambda i, j: j == 4 or i == 0, mulc(CHEST, 0.72))
    abs_detail = only('N', lambda i, j: i == 3 or j in (1, 3), mulc(CHEST, 0.7))
    cubes = []
    # legs: thick thighs, calves, hooves
    for side, tx, cx, hx in (('leg_l', -8.5, -7.5, -8), ('leg_r', 0.5, 1.5, 1)):
        cubes += rnd(side, (tx, 10, -4.5), (8, 9, 9), FURM, 0.08, grad=0.15)
        cubes += rnd(side, (cx, 4, -3.5), (6, 7, 7), FURM, 0.08, grad=0.15)
        cubes.append(Cube(side, (hx, 0, -4.5), (7, 5, 9), HOOF, 0.08))
    # hips, belt, loincloth
    cubes.append(Cube('body', (-6.5, 17, -4), (13, 6, 8), FURM, 0.08))
    cubes.append(Cube('body', (-7, 19, -4.5), (14, 3, 9), LEATHER, 0.05, belt_detail))
    cubes.append(Cube('body', (-4.5, 9, -5.1), (9, 9, 1), CLOTH, 0.06,
                      only('N', lambda i, j: j >= 7 or i in (0, 8), GOLD)))
    # torso: narrow waist with abs, broad chest with pecs, thick traps (V shape)
    cubes += rnd('torso', (-6, 22, -4), (12, 5, 8), SKIN, 0.07, grad=0.1)
    cubes.append(Cube('torso', (-3.5, 22, -5), (7, 5, 1), CHEST, 0.05, abs_detail))
    cubes += rnd('torso', (-9, 26, -5.5), (18, 9, 11), FURM, 0.09, grad=0.1, c=2)
    cubes += rnd('torso', (-8, 28, -7.5), (8, 6, 2), CHEST, 0.06, ns=pec_detail)
    cubes += rnd('torso', (0, 28, -7.5), (8, 6, 2), CHEST, 0.06, ns=pec_detail)
    cubes.append(Cube('torso', (-8, 33, -2), (16, 4, 8), FURM2, 0.1))
    # head
    cubes.append(Cube('head', (-3.5, 34, -6), (7, 3, 6), FURM2, 0.08))
    cubes.append(Cube('head', (-4.5, 35, -10), (9, 9, 9), FURM, 0.08, head_detail, head_glow))
    cubes.append(Cube('head', (-2.5, 35, -14), (5, 4, 4), CHEST, 0.06, nostril))
    cubes.append(Cube('head', (-1.5, 33, -14.6), (3, 2, 1), GOLD, 0.03))
    cubes.append(Cube('head', (-8.5, 38, -6), (4, 2, 2), SKIN, 0.05))
    cubes.append(Cube('head', (4.5, 38, -6), (4, 2, 2), SKIN, 0.05))
    # horns
    for sd, (a, b2, c2) in (('l', (-9, -11, -11)), ('r', (4, 8, 9))):
        cubes.append(Cube('horn_' + sd, (a, 40, -6.5), (5, 3, 3), HORN, 0.04))
        cubes.append(Cube('horn_' + sd, (b2, 41, -6.5), (3, 5, 3), HORN, 0.04))
        cubes.append(Cube('horn_' + sd, (c2, 46, -8), (2, 2, 4), mulc(HORN, 0.85), 0.04))
    # arms: big biceps, round shoulder caps, heavy forearms with bracers
    for sd, ux, dx, fx, bx, hx in (('l', -15.5, -16.5, -16, -16.5, -15.5), ('r', 8.5, 8.5, 8, 7.5, 8.5)):
        cubes += rnd('arm_' + sd, (ux, 24, -4.5), (7, 11, 9), SKIN, 0.08, grad=0.15)
        cubes += rnd('arm_' + sd, (dx, 31, -5), (8, 5, 10), SKIN, 0.07)
        cubes += rnd('forearm_' + sd, (fx, 12, -4.5), (8, 12, 9), FURM, 0.08, grad=0.1)
        cubes.append(Cube('forearm_' + sd, (bx, 13, -5), (9, 5, 10), IRON, 0.05, stud))
        cubes.append(Cube('forearm_' + sd, (hx, 8, -4), (7, 4, 8), SKIN, 0.07))
    # great axe: one big bearded blade that thins to a bright, sharp edge, a back spike and a spear point on top.
    # Built from 1 px slices so the outline is a smooth crescent; the edge slices are thinner and bright.
    dsteel = (96, 102, 118)
    steel = (150, 158, 178)
    bevel = (196, 202, 216)
    rune = lambda f, i, j, fw, fh: REDG if f in 'EW' and j in (fh // 2 - 2, fh // 2 + 1) and i == 0 else None
    cubes.append(Cube('axe_head', (10.5, 0, -1.5), (3, 41, 3), WOOD, 0.08))                # haft
    cubes.append(Cube('axe_head', (10.5, 5, -1.5), (3, 10, 3), LEATHER, 0.06, inflate=0.1))  # grip
    cubes.append(Cube('axe_head', (10, 15, -2), (4, 1, 4), GOLD, 0.03))
    cubes.append(Cube('axe_head', (10, 4, -2), (4, 1, 4), GOLD, 0.03))
    cubes.append(Cube('axe_head', (10, -1, -2), (4, 2, 4), GOLD, 0.03))                     # pommel
    cubes.append(Cube('axe_head', (10, 27, -2.5), (4, 13, 5), dsteel, 0.05,                  # socket (eye)
                      only('N', lambda i, j: j in (0, 12), GOLD)))
    cubes.append(Cube('axe_head', (10.5, 40, -1.5), (3, 2, 3), GOLD, 0.03))
    n = 13
    for k in range(n):
        q = k / (n - 1)
        top = 39 + round(4 * q ** 1.7)
        bot = 28 - round(11 * q ** 1.3)
        z0 = -3.5 - k
        if k < 2:
            cubes.append(Cube('axe_head', (10.5, 28, z0), (3, 11, 1), dsteel, 0.03, smooth=True))
            continue
        if k >= n - 2:
            col, x0, w = EDGE, 11.5, 1
        elif k == n - 3:
            col, x0, w = bevel, 11.5, 1
        else:
            col, x0, w = steel, 11, 2
        # each slice reaches one pixel back into the previous one, so there are no seams between them
        cubes.append(Cube('axe_head', (x0, bot, z0), (w, top - bot, 2), col, 0.03,
                          None, rune if 4 <= k <= 7 else None, 0.0, smooth=True))
    for k, (h, inf) in enumerate(((6, 0.0), (4, -0.05), (3, -0.15), (2, -0.3))):  # back spike
        cubes.append(Cube('axe_head', (11, 34 - h / 2, 2.5 + 1.5 * k), (2, h, 2), steel if k < 3 else EDGE, 0.03,
                          inflate=inf, smooth=True))
    for k, (s2, h, inf) in enumerate(((2, 3, 0.0), (2, 3, -0.2), (1, 3, -0.1), (1, 2, -0.3))):  # spear point
        o = 12 - s2 / 2
        cubes.append(Cube('axe_head', (o, 42 + 3 * k - (k > 2), o - 12), (s2, h, s2),
                          steel if k < 2 else EDGE, 0.03, inflate=inf, smooth=True))
    return Model('labyrinth_minotaur', bones, cubes, [128, 256, 512])


def write_all(model, tex_name):
    model.pack()
    model.k = 4 if model.size <= 256 else 2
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
    import gen_ef  # Epic Fight meshes, skeletons and animations (same cubes and texture layout)
    gen_ef.write_all()
    print('epic fight files written')
