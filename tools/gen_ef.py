"""Epic Fight assets of the two mobs: a skinned mesh + armature file per mob and its keyframe animations.

The meshes are built from the same cubes and the same texture layout as the GeckoLib models (tools/gen_mobs.py),
so both look the same. The Epic Fight skeletons are finer than the GeckoLib bones (spine, chest, neck, elbows,
knees, hooves, loincloth, ears, two-part tail, ...) and the vertices near a joint are shared by the two bones that
meet there, so limbs bend without gaps.

Animations are written as eased keyframe tracks (like in Blockbench) plus a few sine layers, then sampled at 30 fps.
Springs add follow-through to loose parts (loincloth, ears, tail, jaw).

Coordinates: model pixels, front is -Z, the mob's right is +X, Y up (the same as the preview page). Epic Fight files
use Blender axes, so positions and the root joint are converted with M2B. Pure Python (no numpy), runs in CI.
"""
import json
import math
import os

import gen_mobs

ROOT = 'src/main/resources/assets/arcane_additions/animmodels/'
FPS = 30


# ------------------------------------------------------------------------------------------------ small 4x4 maths
def mmul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def ident():
    return [[1.0 if i == j else 0.0 for j in range(4)] for i in range(4)]


def tr(x, y, z):
    m = ident()
    m[0][3], m[1][3], m[2][3] = x, y, z
    return m


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]]


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]]


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]


def rot(x, y, z):
    """Z * Y * X: X is applied first (same order as the GeckoLib bones and the preview)."""
    return mmul(rz(z), mmul(ry(y), rx(x)))


M2B = rx(math.pi / 2)  # Minecraft -> Blender axes; Epic Fight applies the inverse when loading


def flat(m):
    return [round(m[i][j], 6) for i in range(4) for j in range(4)]


def m2b_vec(x, y, z):
    return [x, -z, y]


# ------------------------------------------------------------------------------------------------ eases and tracks
def e_lin(q):
    return q


def e_io(q):
    return q * q * (3 - 2 * q)


def e_in(q):
    return q * q


def e_in3(q):
    return q * q * q


def e_out(q):
    return 1 - (1 - q) * (1 - q)


def e_out3(q):
    return 1 - (1 - q) ** 3


def e_back(q):  # overshoots a little, then settles
    c = 1.9
    return 1 + (c + 1) * (q - 1) ** 3 + c * (q - 1) ** 2


EASE = {'lin': e_lin, 'io': e_io, 'in': e_in, 'in3': e_in3, 'out': e_out, 'out3': e_out3, 'back': e_back}


def K(*keys):
    """Keyframes: (time, value[, ease of the segment that ends at this key])."""
    ks = [(k[0], k[1], k[2] if len(k) > 2 else 'io') for k in keys]
    ks.sort(key=lambda k: k[0])

    def f(t):
        if t <= ks[0][0]:
            return ks[0][1]
        for i in range(1, len(ks)):
            t0, v0, _ = ks[i - 1]
            t1, v1, e = ks[i]
            if t <= t1:
                q = (t - t0) / (t1 - t0) if t1 > t0 else 1.0
                return v0 + (v1 - v0) * EASE[e](q)
        return ks[-1][1]
    return f


def S(amp, period, phase=0.0, off=0.0):
    """A sine layer; period in seconds, phase in turns."""
    return lambda t: off + amp * math.sin(2 * math.pi * (t / period + phase))


def C(v):
    return lambda t: v


CH = ('rx', 'ry', 'rz', 'x', 'y', 'z')


class Anim:
    def __init__(self, name, length, loop=False):
        self.name = name
        self.length = length
        self.loop = loop
        self.tracks = {}   # (joint, channel) -> list of functions (summed)
        self.springs = []  # (joint, channel, stiffness, damping, driver)

    def add(self, joint, **chans):
        for ch, fn in chans.items():
            if not callable(fn):
                fn = C(fn)
            self.tracks.setdefault((joint, ch), []).append(fn)
        return self

    def pose(self, base):
        """Adds a pose dict {joint: {ch: value}} as constants (the stance most animations start from)."""
        for j, chans in base.items():
            self.add(j, **chans)
        return self

    def spring(self, joint, ch, k=0.35, d=0.25, driver=None):
        """Follow-through on one channel: the value lags behind its target and overshoots a little.
        driver(values_at_frame, velocity_at_frame) adds to the target (e.g. a cloth swinging against the legs)."""
        self.springs.append((joint, ch, k, d, driver))
        return self

    def value(self, joint, ch, t):
        return sum(f(t) for f in self.tracks.get((joint, ch), ()))

    def sample(self, joints):
        n = max(2, int(round(self.length * FPS)) + 1)
        times = [min(self.length, i / FPS) for i in range(n)]
        frames = []
        for t in times:
            frames.append({(j, c): self.value(j, c, t) for j in joints for c in CH})
        for (j, c, k, d, driver) in self.springs:
            cycles = 3 if self.loop else 1
            x = frames[0][(j, c)]
            v = 0.0
            out = None
            for cyc in range(cycles):
                out = []
                for i, fr in enumerate(frames):
                    prev = frames[i - 1] if i > 0 else (frames[-2] if self.loop else fr)
                    target = fr[(j, c)]
                    if driver:
                        target += driver(fr, prev)
                    a = k * (target - x) - d * v
                    v += a
                    x += v
                    out.append(x)
            for i, fr in enumerate(frames):
                fr[(j, c)] = out[i]
        if self.loop:  # close the loop exactly
            frames[-1] = dict(frames[0])
        return times, frames


# ------------------------------------------------------------------------------------------------ skeleton / mesh
class Skeleton:
    def __init__(self, joints, scale=1.0):
        """joints: list of (name, parent or None, pivot px). The first one is the root."""
        self.joints = joints
        self.scale = scale
        self.pivot = {n: [p * scale for p in pv] for n, _, pv in joints}
        self.parent = {n: par for n, par, _ in joints}
        self.index = {n: i for i, (n, _, _) in enumerate(joints)}
        self.names = [n for n, _, _ in joints]

    def offset(self, name):
        p = self.pivot[name]
        par = self.parent[name]
        q = self.pivot[par] if par else [0, 0, 0]
        return [(p[i] - q[i]) / 16.0 for i in range(3)]

    def local(self, name, chans=None):
        o = self.offset(name)
        if chans:
            m = mmul(tr(o[0] + chans['x'] / 16.0 * self.scale, o[1] + chans['y'] / 16.0 * self.scale,
                        o[2] + chans['z'] / 16.0 * self.scale), rot(chans['rx'], chans['ry'], chans['rz']))
        else:
            m = tr(*o)
        if self.parent[name] is None:
            m = mmul(M2B, m)
        return m

    def armature(self):
        def node(name):
            return {'name': name, 'transform': flat(self.local(name)),
                    'children': [node(c) for c, p, _ in self.joints if p == name]}
        return {'joints': self.names, 'hierarchy': [node(self.names[0])]}


def build_mesh(model, skel, skin):
    """Box-UV cubes -> Epic Fight skinned mesh arrays. skin(cube, (x, y, z)) -> {joint: weight}."""
    model.pack()
    W = H = float(model.size)
    sc = skel.scale
    positions, normals, uvs, vcounts, vindices = [], [], [], [], []
    weights = [1.0]
    widx = {1.0: 0}
    norm_idx = {}
    parts = {}
    for c in model.cubes:
        (ox, oy, oz), (w, h, d), (u, v), inf = c.o, c.s, (c.u, c.v), c.inflate
        x0, y0, z0, x1, y1, z1 = ox - inf, oy - inf, oz - inf, ox + w + inf, oy + h + inf, oz + d + inf
        F = {
            'N': ([[x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0]], (0, 0, -1), (u + d, v + d, w, h)),
            'S': ([[x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1]], (0, 0, 1), (u + 2 * d + w, v + d, w, h)),
            'E': ([[x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1]], (1, 0, 0), (u, v + d, d, h)),
            'W': ([[x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0]], (-1, 0, 0), (u + d + w, v + d, d, h)),
            'U': ([[x1, y1, z0], [x0, y1, z0], [x0, y1, z1], [x1, y1, z1]], (0, 1, 0), (u + d, v, w, d)),
            'D': ([[x1, y0, z1], [x0, y0, z1], [x0, y0, z0], [x1, y0, z0]], (0, -1, 0), (u + d + w, v, w, d)),
        }
        part = parts.setdefault(c.bone, [])
        for f, (quad, n, (rx0, ry0, rw, rh)) in F.items():
            nb = tuple(m2b_vec(*n))
            if nb not in norm_idx:
                norm_idx[nb] = len(normals) // 3
                normals.extend(nb)
            ni = norm_idx[nb]
            corner_uv = [(rx0, ry0), (rx0 + rw, ry0), (rx0 + rw, ry0 + rh), (rx0, ry0 + rh)]
            ids = []
            for k, p in enumerate(quad):
                pi = len(positions) // 3
                positions.extend(round(q, 6) for q in m2b_vec(p[0] * sc / 16.0, p[1] * sc / 16.0, p[2] * sc / 16.0))
                ui = len(uvs) // 2
                uvs.extend([round(corner_uv[k][0] / W, 6), round(corner_uv[k][1] / H, 6)])
                ws = skin(c, p)
                tot = sum(ws.values())
                ws = {j: wv / tot for j, wv in ws.items() if wv > 1e-4}
                vcounts.append(len(ws))
                for j, wv in ws.items():
                    wv = round(wv, 4)
                    if wv not in widx:
                        widx[wv] = len(weights)
                        weights.append(wv)
                    vindices.extend([skel.index[j], widx[wv]])
                ids.append((pi, ui, ni))
            for tri in ((0, 1, 2), (0, 2, 3)):
                for t in tri:
                    part.extend(ids[t])

    def arr(a, stride):
        return {'stride': stride, 'count': len(a) // stride, 'array': a}
    return {
        'positions': arr(positions, 3), 'uvs': arr(uvs, 2), 'normals': arr(normals, 3),
        'vcounts': arr(vcounts, 1), 'weights': arr(weights, 1), 'vindices': arr(vindices, 1),
        'parts': {name: arr(a, 3) for name, a in parts.items()},
    }


def chain(y, segs, blend=1.5):
    """Weights along a vertical chain. segs: [(joint, y_start, y_end)] in order; vertices close to the border of two
    neighbouring segments are shared between them."""
    for i, (j, a, b) in enumerate(segs):
        lo, hi = min(a, b), max(a, b)
        if lo - 1e-6 <= y <= hi + 1e-6:
            ws = {j: 1.0}
            for k in (i - 1, i + 1):
                if 0 <= k < len(segs):
                    j2, a2, b2 = segs[k]
                    border = a if k == i - 1 else b
                    dist = abs(y - border)
                    if dist < blend:
                        share = 0.5 * (1 - dist / blend)
                        ws[j] -= share
                        ws[j2] = ws.get(j2, 0) + share
            return ws
    # outside: nearest end
    best = min(segs, key=lambda s: min(abs(y - s[1]), abs(y - s[2])))
    return {best[0]: 1.0}


# ------------------------------------------------------------------------------------------------ Labyrinth Minotaur
MINO = Skeleton([
    ('Root', None, [0, 19, 0]),
    ('Thigh_L', 'Root', [-4.5, 19, 0]), ('Shin_L', 'Thigh_L', [-4.5, 10.5, -0.5]), ('Hoof_L', 'Shin_L', [-4.5, 4.5, 0]),
    ('Thigh_R', 'Root', [4.5, 19, 0]), ('Shin_R', 'Thigh_R', [4.5, 10.5, -0.5]), ('Hoof_R', 'Shin_R', [4.5, 4.5, 0]),
    ('Loin', 'Root', [0, 18, -5]),
    ('Spine', 'Root', [0, 22, 0]), ('Chest', 'Spine', [0, 27, 0]),
    ('Neck', 'Chest', [0, 34, -1.5]), ('Head', 'Neck', [0, 36, -3]),
    ('Horn_L', 'Head', [-4.5, 41, -5.5]), ('Horn_R', 'Head', [4.5, 41, -5.5]),
    ('Shoulder_L', 'Chest', [-12, 34, 0]), ('Elbow_L', 'Shoulder_L', [-12, 24, 0]), ('Hand_L', 'Elbow_L', [-12, 12, 0]),
    ('Shoulder_R', 'Chest', [12, 34, 0]), ('Elbow_R', 'Shoulder_R', [12, 24, 0]), ('Hand_R', 'Elbow_R', [12, 12, 0]),
    ('Tool_R', 'Hand_R', [12, 10, 0]), ('Axe', 'Tool_R', [12, 10, 0]),
])


def mino_skin(c, p):
    x, y, z = p
    b = c.bone
    if b in ('leg_l', 'leg_r'):
        s = 'L' if b == 'leg_l' else 'R'
        return chain(y, [('Thigh_' + s, 19, 10.5), ('Shin_' + s, 10.5, 4.5), ('Hoof_' + s, 4.5, -1)])
    if b == 'body':
        if c.s[2] == 1 and c.o[2] < -5:  # loincloth: pinned at the belt, the hem swings
            return {'Root': 1.0} if y > 16 else {'Loin': 1.0}
        return {'Root': 1.0}
    if b == 'torso':
        if y > 32.5:
            return {'Chest': 1.0}
        return chain(y, [('Root', 15, 22), ('Spine', 22, 27.5), ('Chest', 27.5, 38)], 2.0)
    if b == 'head':
        if c.o[1] < 35 and c.s[1] == 3 and c.s[2] == 6:
            return {'Neck': 1.0}
        return {'Head': 1.0}
    if b in ('horn_l', 'horn_r'):
        return {'Horn_' + b[-1].upper(): 1.0}
    if b in ('arm_l', 'arm_r', 'forearm_l', 'forearm_r'):
        s = b[-1].upper()
        return chain(y, [('Shoulder_' + s, 37, 24), ('Elbow_' + s, 24, 12), ('Hand_' + s, 12, 6)])
    if b in ('axe', 'axe_head'):
        return {'Axe': 1.0}
    raise ValueError(b)


# the standing stance most Minotaur animations start from and go back to
M_BASE = {
    'Root': {'y': -0.6},
    'Thigh_L': {'rx': 0.1, 'rz': -0.05}, 'Shin_L': {'rx': -0.2}, 'Hoof_L': {'rx': 0.1, 'rz': 0.05},
    'Thigh_R': {'rx': 0.1, 'rz': 0.05}, 'Shin_R': {'rx': -0.2}, 'Hoof_R': {'rx': 0.1, 'rz': -0.05},
    'Spine': {'rx': -0.06}, 'Chest': {'rx': -0.05}, 'Neck': {'rx': 0.12}, 'Head': {'rx': -0.02},
    'Shoulder_L': {'rx': 0.06, 'rz': -0.12}, 'Elbow_L': {'rx': 0.3}, 'Hand_L': {'rx': 0.1},
    'Shoulder_R': {'rx': 0.25, 'rz': 0.1}, 'Elbow_R': {'rx': 0.55}, 'Hand_R': {'rx': 0.0},
    'Tool_R': {'rx': -1.25, 'rz': -0.12}, 'Axe': {'ry': -0.6},
}


def base_of(j, ch):
    return M_BASE.get(j, {}).get(ch, 0.0)


def kb(j, ch, *keys):
    """Keys relative to nothing (absolute values); None as a value means 'the base stance'."""
    return K(*[(k[0], base_of(j, ch) if k[1] is None else k[1]) + tuple(k[2:]) for k in keys])


def loin_driver(fr, prev):
    # the cloth swings against the legs and the hips
    thighs = (fr[('Thigh_L', 'rx')] + fr[('Thigh_R', 'rx')]) * 0.5
    hip_v = (fr[('Root', 'y')] - prev[('Root', 'y')])
    return -thighs * 0.6 - fr[('Spine', 'rx')] * 0.3 + hip_v * 0.25


def m_common(a, loin=True):
    for j, chans in M_BASE.items():  # anything an animation does not move stays in the stance
        for ch, v in chans.items():
            if (j, ch) not in a.tracks:
                a.add(j, **{ch: v})
    if loin:
        a.spring('Loin', 'rx', 0.22, 0.32, loin_driver)
        a.spring('Loin', 'rz', 0.22, 0.32, lambda fr, pv: -fr[('Root', 'rz')] * 1.2)
    a.spring('Horn_L', 'rz', 0.4, 0.4, lambda fr, pv: -(fr[('Head', 'ry')] - pv[('Head', 'ry')]) * 0.8)
    a.spring('Horn_R', 'rz', 0.4, 0.4, lambda fr, pv: (fr[('Head', 'ry')] - pv[('Head', 'ry')]) * 0.8)
    return a


def mino_anims():
    out = []
    J = MINO.names

    # ---------------- idle: heavy breathing, weight shifting from leg to leg, looking around, a snort
    L = 3.2
    a = Anim('idle', L, loop=True)
    for j in J:
        for ch, v in M_BASE.get(j, {}).items():
            a.add(j, **{ch: v})
    br = S(1.0, L)          # breath
    ws = S(1.0, L, 0.15)    # weight shift
    a.add('Chest', rx=lambda t: -0.035 * br(t))
    a.add('Spine', rx=lambda t: -0.015 * br(t), rz=lambda t: -0.03 * ws(t))
    a.add('Root', x=lambda t: 0.6 * ws(t), rz=lambda t: 0.035 * ws(t), y=lambda t: -0.25 * br(t))
    a.add('Thigh_L', rz=lambda t: -0.035 * ws(t)), a.add('Thigh_R', rz=lambda t: -0.035 * ws(t))
    a.add('Hoof_L', rz=lambda t: 0.035 * ws(t)), a.add('Hoof_R', rz=lambda t: 0.035 * ws(t))
    a.add('Shoulder_L', y=lambda t: 0.35 * br(t), rz=lambda t: -0.025 * br(t))
    a.add('Shoulder_R', y=lambda t: 0.35 * br(t), rz=lambda t: 0.02 * br(t))
    a.add('Elbow_R', rx=lambda t: 0.04 * br(t))
    a.add('Tool_R', rx=lambda t: -0.03 * br(t))
    a.add('Neck', ry=S(0.22, L, 0.05), rx=lambda t: -0.03 * br(t))
    a.add('Head', ry=S(0.08, L / 2, 0.3), rz=S(0.04, L, 0.4),
          rx=K((0, 0), (1.95, 0), (2.05, -0.16, 'out'), (2.25, 0.05, 'io'), (2.6, 0, 'io'), (L, 0)))
    m_common(a)
    out.append(a)

    # ---------------- walk: stomping gait with knee bend, hip roll and counter-rotating shoulders
    L = 1.4
    a = Anim('walk', L, loop=True)
    for j in J:
        for ch, v in M_BASE.get(j, {}).items():
            a.add(j, **{ch: v})
    ph = lambda t: 2 * math.pi * t / L
    pos = lambda x: max(0.0, x)
    a.add('Thigh_R', rx=lambda t: 0.5 * math.cos(ph(t)))
    a.add('Thigh_L', rx=lambda t: -0.5 * math.cos(ph(t)))
    a.add('Shin_R', rx=lambda t: -0.8 * pos(-math.sin(ph(t))) ** 1.2 - 0.12 * pos(math.sin(ph(t))) ** 2)
    a.add('Shin_L', rx=lambda t: -0.8 * pos(math.sin(ph(t))) ** 1.2 - 0.12 * pos(-math.sin(ph(t))) ** 2)
    a.add('Hoof_R', rx=lambda t: -0.5 * math.cos(ph(t)) * 0.6 + 0.35 * pos(-math.sin(ph(t))))
    a.add('Hoof_L', rx=lambda t: 0.5 * math.cos(ph(t)) * 0.6 + 0.35 * pos(math.sin(ph(t))))
    a.add('Root', y=lambda t: -0.9 * math.cos(2 * ph(t) - 0.5) - 0.6, rz=lambda t: 0.06 * math.sin(ph(t)),
          ry=lambda t: 0.1 * math.cos(ph(t)))
    a.add('Spine', rx=C(-0.08), ry=lambda t: -0.08 * math.cos(ph(t)), rz=lambda t: -0.05 * math.sin(ph(t)))
    a.add('Chest', ry=lambda t: -0.13 * math.cos(ph(t) - 0.35), rx=lambda t: 0.03 * math.cos(2 * ph(t) - 1.0))
    a.add('Shoulder_L', rx=lambda t: 0.42 * math.cos(ph(t) - 0.3))
    a.add('Elbow_L', rx=lambda t: 0.25 * pos(math.cos(ph(t) - 0.5)))
    a.add('Shoulder_R', rx=lambda t: -0.22 * math.cos(ph(t) - 0.3))
    a.add('Tool_R', rx=lambda t: 0.14 * math.cos(ph(t) - 0.9), rz=lambda t: 0.05 * math.sin(ph(t) - 0.9))
    a.add('Neck', rx=lambda t: 0.05 * math.cos(2 * ph(t) + 0.4))
    a.add('Head', ry=lambda t: 0.08 * math.cos(ph(t)), rx=lambda t: -0.03 * math.cos(2 * ph(t) + 0.8))
    m_common(a)
    out.append(a)

    # ---------------- charge loop: bent forward, horns first, galloping, axe trailing behind
    L = 0.6
    a = Anim('charge', L, loop=True)
    ph = lambda t: 2 * math.pi * t / L
    a.add('Root', y=lambda t: -1.6 - 1.4 * math.cos(2 * ph(t) - 0.6), rx=lambda t: -0.08 + 0.05 * math.cos(2 * ph(t)),
          ry=lambda t: 0.12 * math.cos(ph(t)), rz=lambda t: 0.05 * math.sin(ph(t)))
    a.add('Thigh_R', rx=lambda t: 0.25 + 0.85 * math.cos(ph(t)), rz=0.05)
    a.add('Thigh_L', rx=lambda t: 0.25 - 0.85 * math.cos(ph(t)), rz=-0.05)
    a.add('Shin_R', rx=lambda t: -0.35 - 1.1 * pos(-math.sin(ph(t))))
    a.add('Shin_L', rx=lambda t: -0.35 - 1.1 * pos(math.sin(ph(t))))
    a.add('Hoof_R', rx=lambda t: 0.25 + 0.5 * pos(-math.sin(ph(t))))
    a.add('Hoof_L', rx=lambda t: 0.25 + 0.5 * pos(math.sin(ph(t))))
    a.add('Spine', rx=-0.42, ry=lambda t: -0.1 * math.cos(ph(t)))
    a.add('Chest', rx=lambda t: -0.2 + 0.05 * math.cos(2 * ph(t) - 1.2), ry=lambda t: -0.12 * math.cos(ph(t) - 0.4))
    a.add('Neck', rx=-0.1)
    a.add('Head', rx=lambda t: -0.42 + 0.06 * math.cos(2 * ph(t) + 0.5), ry=lambda t: 0.06 * math.cos(ph(t)))
    a.add('Shoulder_L', rx=lambda t: 0.3 + 0.75 * math.cos(ph(t) - 0.25), rz=-0.2)
    a.add('Elbow_L', rx=lambda t: 0.7 + 0.3 * math.cos(ph(t)))
    a.add('Shoulder_R', rx=lambda t: -0.55 + 0.2 * math.cos(ph(t) - 0.3), rz=0.25)
    a.add('Elbow_R', rx=0.35)
    a.add('Tool_R', rx=lambda t: 1.9 + 0.12 * math.cos(ph(t) - 0.8), rz=-0.2)
    a.add('Axe', ry=-0.6)
    m_common(a)
    out.append(a)

    # ---------------- charge windup: lower the head, paw the ground twice like a bull, snort
    L = 1.2
    a = Anim('charge_windup', L)
    def bk(j, ch, *keys):
        a.add(j, **{ch: kb(j, ch, *keys)})
    bk('Root', 'y', (0, None), (0.25, -2.6), (1.2, -2.0))
    bk('Root', 'rx', (0, 0), (0.25, -0.05), (1.2, -0.08))
    bk('Spine', 'rx', (0, None), (0.3, -0.35), (1.2, -0.42))
    bk('Chest', 'rx', (0, None), (0.3, -0.15), (1.2, -0.2))
    bk('Neck', 'rx', (0, None), (0.3, -0.1))
    bk('Head', 'rx', (0, None), (0.3, -0.42), (0.5, -0.42), (0.55, -0.6, 'out'), (0.68, -0.42), (0.8, -0.42),
       (0.85, -0.6, 'out'), (0.98, -0.42), (1.2, -0.45))
    bk('Head', 'ry', (0, 0), (0.55, 0.08), (0.85, -0.08), (1.2, 0))
    # right hoof scrapes backwards twice
    bk('Thigh_R', 'rx', (0, None), (0.25, 0.35), (0.42, -0.4, 'in'), (0.55, 0.3), (0.72, -0.4, 'in'), (0.85, 0.3),
       (1.2, 0.25))
    bk('Shin_R', 'rx', (0, None), (0.25, -0.9), (0.42, -0.35), (0.55, -0.9), (0.72, -0.35), (0.85, -0.8), (1.2, -0.6))
    bk('Hoof_R', 'rx', (0, None), (0.25, 0.4), (0.42, 0.6), (0.55, 0.4), (0.72, 0.6), (0.85, 0.4), (1.2, 0.3))
    bk('Thigh_L', 'rx', (0, None), (0.3, 0.55), (1.2, 0.6))
    bk('Shin_L', 'rx', (0, None), (0.3, -0.8), (1.2, -0.85))
    bk('Hoof_L', 'rx', (0, None), (0.3, 0.3))
    bk('Shoulder_L', 'rx', (0, None), (0.35, 0.7), (1.2, 0.8))
    bk('Shoulder_L', 'rz', (0, None), (0.35, -0.3))
    bk('Elbow_L', 'rx', (0, None), (0.35, 0.9))
    bk('Shoulder_R', 'rx', (0, None), (0.4, -0.5), (1.2, -0.55))
    bk('Shoulder_R', 'rz', (0, None), (0.4, 0.25))
    bk('Elbow_R', 'rx', (0, None), (0.4, 0.35))
    bk('Tool_R', 'rx', (0, None), (0.5, 1.9))
    bk('Tool_R', 'rz', (0, None), (0.5, -0.2))
    a.add('Axe', ry=-0.6)
    m_common(a)
    out.append(a)

    # ---------------- overhead slam (2.0 s, the axe lands at 1.25 s = tick 25)
    L = 2.0
    a = Anim('slam', L)
    def bk(j, ch, *keys):
        a.add(j, **{ch: kb(j, ch, *keys)})
    up, top, hit = 0.85, 1.12, 1.25
    bk('Root', 'y', (0, None), (0.15, -1.6), (up, 0.4), (top, 0.6), (hit, -3.6, 'in3'), (1.32, -3.0, 'out'),
       (1.6, -3.2), (1.8, -2.0), (2.0, None))
    bk('Root', 'z', (0, 0), (up, 0.8), (hit, -1.2, 'in3'), (1.7, -1.0), (2.0, 0))
    bk('Spine', 'rx', (0, None), (0.15, -0.14), (up, 0.28), (top, 0.32), (hit, -0.45, 'in3'), (1.32, -0.4, 'out'),
       (1.6, -0.5), (1.78, -0.25), (2.0, None))
    bk('Chest', 'rx', (0, None), (up, 0.18), (top, 0.2), (hit, -0.28, 'in3'), (1.6, -0.25), (2.0, None))
    bk('Spine', 'ry', (0, 0), (up, -0.12), (hit, 0.08, 'in3'), (2.0, 0))
    bk('Neck', 'rx', (0, None), (up, 0.05), (hit, 0.3, 'in3'), (1.7, 0.25), (2.0, None))
    bk('Head', 'rx', (0, None), (up, 0.2), (top, 0.22), (hit, 0.02, 'in3'), (1.33, -0.12, 'out'), (1.5, 0.05),
       (2.0, None))
    # right arm: up and back over the shoulder, then down hard
    bk('Shoulder_R', 'rx', (0, None), (0.15, 0.12), (up, 2.75, 'io'), (top, 2.8), (hit, 0.95, 'in3'),
       (1.32, 1.05, 'out'), (1.62, 1.0), (1.78, 0.9), (2.0, None))
    bk('Shoulder_R', 'rz', (0, None), (up, -0.15), (hit, -0.05, 'in3'), (2.0, None))
    bk('Elbow_R', 'rx', (0, None), (up, 1.0), (top, 1.05), (hit, 0.15, 'in3'), (1.62, 0.2), (2.0, None))
    bk('Tool_R', 'rx', (0, None), (0.15, -1.1), (up, -2.05), (top, -2.0), (hit, -2.05, 'in3'), (1.62, -2.0),
       (1.78, -1.75), (2.0, None))
    bk('Tool_R', 'rz', (0, None), (0.5, 0.0), (1.7, 0.0), (2.0, None))
    bk('Axe', 'ry', (0, None), (0.5, 0.0), (1.75, 0.0), (2.0, None))
    # left arm joins the swing
    bk('Shoulder_L', 'rx', (0, None), (up, 2.5), (top, 2.55), (hit, 0.55, 'in3'), (1.6, 0.5), (2.0, None))
    bk('Shoulder_L', 'rz', (0, None), (up, 0.35), (hit, 0.3, 'in3'), (1.6, 0.25), (2.0, None))
    bk('Elbow_L', 'rx', (0, None), (up, 0.95), (hit, 0.25, 'in3'), (2.0, None))
    # legs: rise on the toes, then a wide lunge
    bk('Thigh_L', 'rx', (0, None), (up, 0.3), (hit, 0.65, 'in3'), (1.6, 0.6), (2.0, None))
    bk('Shin_L', 'rx', (0, None), (up, -0.15), (hit, -0.95, 'in3'), (1.6, -0.9), (2.0, None))
    bk('Hoof_L', 'rx', (0, None), (up, -0.1), (hit, 0.32, 'in3'), (2.0, None))
    bk('Thigh_R', 'rx', (0, None), (up, -0.12), (hit, -0.35, 'in3'), (1.6, -0.3), (2.0, None))
    bk('Shin_R', 'rx', (0, None), (up, -0.1), (hit, -0.55, 'in3'), (1.6, -0.5), (2.0, None))
    bk('Hoof_R', 'rx', (0, None), (up, 0.25), (hit, 0.5, 'in3'), (2.0, None))
    # the arms shake while the axe is stuck, then the yank
    a.add('Shoulder_R', rx=lambda t: 0.03 * math.sin(t * 70) if top - 0.25 < t < top else 0.0)
    a.add('Chest', rx=lambda t: -0.03 * math.sin((t - 1.3) * 9) if 1.3 < t < 1.65 else 0.0)
    m_common(a)
    out.append(a)

    # ---------------- sweeps (2.4 s): coil to the right, whip the flat axe across the front (hits at 0.85-1.2 s)
    for enraged in (False, True):
        L = 2.4
        a = Anim('sweep_double' if enraged else 'sweep', L)
        def bk(j, ch, *keys):
            a.add(j, **{ch: kb(j, ch, *keys)})
        c0, s0, s1 = 0.7, 0.85, 1.2
        b0, b1 = 1.65, 2.0
        if not enraged:
            bk('Root', 'ry', (0, 0), (c0, -0.35), (s0, -0.38), (s1, 0.45, 'in'), (1.38, 0.55, 'out'), (2.4, 0))
            bk('Spine', 'ry', (0, 0), (c0, -0.45), (s0, -0.48), (s1, 0.55, 'in'), (1.4, 0.7, 'out'), (2.4, 0))
            bk('Chest', 'ry', (0, 0), (c0, -0.3), (s0, -0.32), (s1, 0.45, 'in'), (1.45, 0.6, 'out'), (2.4, 0))
            bk('Shoulder_R', 'ry', (0, 0), (c0, -0.85), (s0, -1.05), (1.08, -0.2, 'in'), (1.28, 0.55, 'out'),
               (1.55, 0.35), (2.4, 0))
            bk('Shoulder_R', 'rx', (0, None), (c0, 1.35), (s1, 1.5), (1.6, 1.3), (2.4, None))
            bk('Elbow_R', 'rx', (0, None), (c0, 0.3), (s0, 0.35), (s1, 0.1), (1.6, 0.2), (2.4, None))
            bk('Tool_R', 'rx', (0, None), (c0, -3.15), (s1, -3.2), (1.6, -3.0), (2.4, None))
            bk('Tool_R', 'rz', (0, None), (c0, 0.0), (2.0, 0.0), (2.4, None))
            bk('Axe', 'ry', (0, None), (c0, 1.57), (1.8, 1.57), (2.4, None))
            bk('Shoulder_L', 'rx', (0, None), (c0, 0.7), (s1, 0.5), (1.6, 0.55), (2.4, None))
            bk('Shoulder_L', 'rz', (0, None), (c0, -0.5), (s1, -0.9, 'out'), (1.6, -0.6), (2.4, None))
            bk('Shoulder_L', 'ry', (0, 0), (c0, -0.3), (s1, 0.4), (2.4, 0))
            bk('Root', 'y', (0, None), (c0, -2.2), (s0, -2.3), (s1, -1.2), (1.5, -1.6), (2.4, None))
            bk('Thigh_L', 'rx', (0, None), (c0, 0.35), (s1, 0.45), (1.6, 0.4), (2.4, None))
            bk('Shin_L', 'rx', (0, None), (c0, -0.5), (s1, -0.55), (2.4, None))
            bk('Thigh_R', 'rx', (0, None), (c0, -0.25), (s1, -0.38), (1.6, -0.3), (2.4, None))
            bk('Shin_R', 'rx', (0, None), (c0, -0.45), (s1, -0.3), (2.4, None))
            bk('Hoof_R', 'rx', (0, None), (c0, 0.35), (s1, 0.5), (2.4, None))
            bk('Spine', 'rx', (0, None), (c0, -0.12), (s1, -0.02), (1.5, -0.1), (2.4, None))
            bk('Head', 'ry', (0, 0), (c0, 0.35), (s1, -0.3), (1.6, -0.2), (2.4, 0))
            bk('Neck', 'rx', (0, None), (c0, 0.2), (s1, 0.15), (2.4, None))
        else:
            bk('Root', 'ry', (0, 0), (c0, -0.35), (s0, -0.38), (s1, 0.45, 'in'), (1.3, 0.52, 'out'), (b0, 0.48),
               (b1, -0.45, 'in'), (2.15, -0.5, 'out'), (2.4, 0))
            bk('Spine', 'ry', (0, 0), (c0, -0.45), (s0, -0.48), (s1, 0.55, 'in'), (1.32, 0.68, 'out'), (b0, 0.6),
               (b1, -0.55, 'in'), (2.18, -0.62, 'out'), (2.4, 0))
            bk('Chest', 'ry', (0, 0), (c0, -0.3), (s0, -0.32), (s1, 0.45, 'in'), (1.35, 0.58, 'out'), (b0, 0.5),
               (b1, -0.5, 'in'), (2.2, -0.55, 'out'), (2.4, 0))
            bk('Shoulder_R', 'ry', (0, 0), (c0, -0.85), (s0, -1.05), (1.08, -0.2, 'in'), (1.28, 0.55, 'out'),
               (b0, 0.75), (1.86, 0.1, 'in'), (2.05, -0.95, 'out'), (2.4, 0))
            bk('Shoulder_R', 'rx', (0, None), (c0, 1.35), (s1, 1.5), (b0, 1.2), (b1, 1.45), (2.4, None))
            bk('Elbow_R', 'rx', (0, None), (c0, 0.3), (s0, 0.35), (s1, 0.1), (b0, 0.85), (b1, 0.1), (2.4, None))
            bk('Tool_R', 'rx', (0, None), (c0, -3.15), (s1, -3.2), (b0, -3.0), (b1, -3.2), (2.4, None))
            bk('Tool_R', 'rz', (0, None), (c0, 0.0), (2.2, 0.0), (2.4, None))
            # the blade turns over between the two sweeps, so the edge leads both ways
            bk('Axe', 'ry', (0, None), (c0, 1.57), (1.3, 1.57), (1.6, -1.57), (2.2, -1.57), (2.4, None))
            bk('Shoulder_L', 'rx', (0, None), (c0, 0.7), (s1, 0.5), (b0, 0.6), (b1, 0.7), (2.4, None))
            bk('Shoulder_L', 'rz', (0, None), (c0, -0.5), (s1, -0.9, 'out'), (b0, -0.7), (b1, -0.3), (2.4, None))
            bk('Shoulder_L', 'ry', (0, 0), (c0, -0.3), (s1, 0.4), (b0, 0.35), (b1, -0.3), (2.4, 0))
            bk('Root', 'y', (0, None), (c0, -2.2), (s0, -2.3), (s1, -1.2), (b0, -2.0), (b1, -1.0), (2.4, None))
            bk('Thigh_L', 'rx', (0, None), (c0, 0.35), (s1, 0.45), (b1, 0.35), (2.4, None))
            bk('Shin_L', 'rx', (0, None), (c0, -0.5), (s1, -0.55), (2.4, None))
            bk('Thigh_R', 'rx', (0, None), (c0, -0.25), (s1, -0.38), (b1, -0.3), (2.4, None))
            bk('Shin_R', 'rx', (0, None), (c0, -0.45), (s1, -0.3), (2.4, None))
            bk('Hoof_R', 'rx', (0, None), (c0, 0.35), (s1, 0.5), (2.4, None))
            bk('Spine', 'rx', (0, None), (c0, -0.12), (s1, -0.02), (b0, -0.15), (b1, -0.02), (2.4, None))
            bk('Head', 'ry', (0, 0), (c0, 0.35), (s1, -0.3), (b0, -0.35), (b1, 0.3), (2.4, 0))
            bk('Neck', 'rx', (0, None), (c0, 0.2), (b1, 0.15), (2.4, None))
        for j in ('Hoof_L', 'Thigh_L', 'Thigh_R', 'Shin_L', 'Shin_R', 'Hoof_R', 'Elbow_L', 'Hand_L', 'Hand_R',
                  'Chest', 'Neck', 'Head', 'Spine', 'Root', 'Shoulder_L', 'Shoulder_R', 'Elbow_R', 'Tool_R'):
            for ch, v in M_BASE.get(j, {}).items():
                if (j, ch) not in a.tracks:
                    a.add(j, **{ch: v})
        m_common(a)
        out.append(a)

    # ---------------- roar (2.5 s, the shock wave goes off at 0.75 s)
    L = 2.5
    a = Anim('roar', L)
    def bk(j, ch, *keys):
        a.add(j, **{ch: kb(j, ch, *keys)})
    bk('Root', 'y', (0, None), (0.4, -2.0), (0.65, -0.2, 'out3'), (1.9, -0.4), (2.5, None))
    bk('Spine', 'rx', (0, None), (0.4, -0.3), (0.65, 0.32, 'out3'), (1.9, 0.28), (2.5, None))
    bk('Chest', 'rx', (0, None), (0.4, -0.15), (0.65, 0.22, 'out3'), (1.9, 0.18), (2.5, None))
    bk('Neck', 'rx', (0, None), (0.4, -0.2), (0.65, 0.35, 'out3'), (1.9, 0.3), (2.5, None))
    bk('Head', 'rx', (0, None), (0.4, -0.25), (0.65, 0.42, 'out3'), (1.9, 0.35), (2.5, None))
    bk('Shoulder_L', 'rx', (0, None), (0.4, 0.3), (0.65, 1.1, 'out3'), (1.9, 1.0), (2.5, None))
    bk('Shoulder_L', 'rz', (0, None), (0.4, -0.05), (0.65, -1.25, 'out3'), (1.9, -1.15), (2.5, None))
    bk('Elbow_L', 'rx', (0, None), (0.4, 1.2), (0.65, 0.55, 'out3'), (2.5, None))
    bk('Shoulder_R', 'rx', (0, None), (0.4, 0.4), (0.65, 1.1, 'out3'), (1.9, 1.0), (2.5, None))
    bk('Shoulder_R', 'rz', (0, None), (0.4, 0.05), (0.65, 1.2, 'out3'), (1.9, 1.1), (2.5, None))
    bk('Elbow_R', 'rx', (0, None), (0.4, 1.1), (0.65, 0.55, 'out3'), (2.5, None))
    bk('Tool_R', 'rx', (0, None), (0.65, -1.3), (2.5, None))
    a.add('Tool_R', rz=M_BASE['Tool_R']['rz']), a.add('Axe', ry=M_BASE['Axe']['ry'])
    for j in ('Thigh_L', 'Thigh_R', 'Shin_L', 'Shin_R', 'Hoof_L', 'Hoof_R', 'Hand_L'):
        for ch, v in M_BASE.get(j, {}).items():
            a.add(j, **{ch: v})
    a.add('Thigh_L', rz=K((0, 0), (0.65, -0.12), (1.9, -0.12), (2.5, 0)))
    a.add('Thigh_R', rz=K((0, 0), (0.65, 0.12), (1.9, 0.12), (2.5, 0)))
    shake = lambda t: (math.sin(t * 42) * 0.06 + math.sin(t * 27) * 0.03) * (1.0 if 0.65 < t < 1.85 else 0.0)
    a.add('Head', ry=shake, rz=lambda t: shake(t + 0.3) * 0.6)
    a.add('Chest', rz=lambda t: shake(t + 0.1) * 0.25)
    m_common(a)
    out.append(a)

    # ---------------- stun (3.5 s): stagger back, drop to one knee leaning on the axe, dazed, shake it off
    L = 3.5
    a = Anim('stun', L)
    def bk(j, ch, *keys):
        a.add(j, **{ch: kb(j, ch, *keys)})
    kn, up0 = 0.9, 3.0
    bk('Root', 'y', (0, None), (0.35, 0.2), (kn, -6.8, 'in'), (0.98, -6.2, 'out'), (up0, -6.5), (3.5, None))
    bk('Root', 'z', (0, 0), (0.35, 2.0), (kn, 1.0), (up0, 1.0), (3.5, 0))
    bk('Spine', 'rx', (0, None), (0.35, 0.3), (kn, -0.38), (up0, -0.35), (3.5, None))
    bk('Chest', 'rx', (0, None), (kn, -0.15), (up0, -0.12), (3.5, None))
    bk('Neck', 'rx', (0, None), (0.35, 0.3), (kn, -0.2), (up0, -0.15), (3.5, None))
    bk('Head', 'rx', (0, None), (0.35, 0.3), (kn, -0.45), (up0, -0.4), (3.5, None))
    bk('Thigh_R', 'rx', (0, None), (0.35, -0.1), (kn, -0.15), (up0, -0.15), (3.5, None))
    bk('Shin_R', 'rx', (0, None), (0.35, -0.3), (kn, -1.5), (up0, -1.5), (3.5, None))
    bk('Hoof_R', 'rx', (0, None), (kn, 1.05), (up0, 1.05), (3.5, None))
    bk('Thigh_L', 'rx', (0, None), (0.35, 0.3), (kn, 1.15), (up0, 1.15), (3.5, None))
    bk('Shin_L', 'rx', (0, None), (0.35, -0.4), (kn, -1.25), (up0, -1.25), (3.5, None))
    bk('Hoof_L', 'rx', (0, None), (kn, 0.1), (up0, 0.1), (3.5, None))
    bk('Shoulder_R', 'rx', (0, None), (0.35, -0.2), (kn, 0.75), (up0, 0.75), (3.5, None))
    bk('Elbow_R', 'rx', (0, None), (kn, 0.25), (up0, 0.25), (3.5, None))
    bk('Tool_R', 'rx', (0, None), (0.35, -0.6), (kn, 1.6), (up0, 1.6), (3.5, None))
    bk('Tool_R', 'rz', (0, None), (kn, 0.1), (up0, 0.1), (3.5, None))
    bk('Axe', 'ry', (0, None), (kn, 0.0), (up0, 0.0), (3.5, None))
    bk('Shoulder_L', 'rx', (0, None), (0.35, -0.3), (kn, 0.75), (up0, 0.75), (3.5, None))
    bk('Shoulder_L', 'rz', (0, None), (0.35, -0.4), (kn, -0.1), (3.5, None))
    bk('Elbow_L', 'rx', (0, None), (kn, 0.65), (up0, 0.65), (3.5, None))
    daze = lambda t: 1.0 if kn < t < up0 else 0.0
    a.add('Head', rz=lambda t: 0.12 * math.sin(t * 2.3) * daze(t), ry=lambda t: (0.08 * math.sin(t * 1.4) * daze(t)
          + (0.28 * math.sin((t - 2.6) * 26) if 2.6 < t < 2.95 else 0.0)))
    a.add('Spine', rz=lambda t: 0.05 * math.sin(t * 1.1) * daze(t))
    a.add('Head', rx=lambda t: 0.06 * math.sin(t * 1.7) * daze(t))
    m_common(a)
    out.append(a)

    # ---------------- death (2.6 s): stagger, knees buckle, topple forward, the axe drops
    L = 2.6
    a = Anim('death', L)
    def bk(j, ch, *keys):
        a.add(j, **{ch: kb(j, ch, *keys)})
    bk('Root', 'y', (0, None), (0.3, 0.3), (0.9, -7.0, 'in'), (1.1, -6.5), (1.7, -12.5, 'in'), (1.8, -12.0, 'out'),
       (2.6, -12.2))
    bk('Root', 'z', (0, 0), (0.3, 1.5), (0.9, 0.5), (1.7, -7.0, 'in'), (2.6, -7.0))
    bk('Root', 'rx', (0, 0), (0.3, 0.15), (0.9, 0.0), (1.1, -0.1), (1.7, -1.4, 'in'), (1.8, -1.32, 'out'), (2.6, -1.35))
    bk('Thigh_L', 'rx', (0, None), (0.9, 1.2), (1.1, 1.15), (1.7, 1.6), (2.6, 1.6))
    bk('Thigh_R', 'rx', (0, None), (0.9, 1.1), (1.1, 1.1), (1.7, 1.5), (2.6, 1.5))
    bk('Shin_L', 'rx', (0, None), (0.9, -1.45), (1.7, -0.6), (2.6, -0.6))
    bk('Shin_R', 'rx', (0, None), (0.9, -1.5), (1.7, -0.7), (2.6, -0.7))
    bk('Hoof_L', 'rx', (0, None), (0.9, 0.2), (2.6, 0.5))
    bk('Hoof_R', 'rx', (0, None), (0.9, 0.2), (2.6, 0.5))
    bk('Spine', 'rx', (0, None), (0.3, 0.35), (0.9, -0.2), (1.7, -0.1), (2.6, -0.05))
    bk('Neck', 'rx', (0, None), (0.3, 0.4), (0.9, -0.3), (1.7, 0.5, 'out'), (2.6, 0.45))
    bk('Head', 'rx', (0, None), (0.3, 0.3), (0.9, -0.3), (1.7, 0.3), (2.6, 0.3))
    bk('Head', 'rz', (0, 0), (1.7, 0.25), (2.6, 0.3))
    bk('Shoulder_R', 'rx', (0, None), (0.3, -0.4), (0.9, 0.2), (1.7, 2.4, 'in'), (2.6, 2.5))
    bk('Shoulder_R', 'rz', (0, None), (1.7, 0.4), (2.6, 0.45))
    bk('Elbow_R', 'rx', (0, None), (1.7, 0.2))
    bk('Tool_R', 'rx', (0, None), (0.3, -0.2), (0.9, 0.6), (1.4, 1.8), (1.7, 2.9, 'in'), (2.6, 2.9))
    bk('Tool_R', 'rz', (0, None), (1.7, 0.6), (2.6, 0.6))
    a.add('Axe', ry=M_BASE['Axe']['ry'])
    bk('Shoulder_L', 'rx', (0, None), (0.3, -0.4), (0.9, 0.3), (1.7, 2.5, 'in'), (2.6, 2.6))
    bk('Shoulder_L', 'rz', (0, None), (1.7, -0.5), (2.6, -0.55))
    bk('Elbow_L', 'rx', (0, None), (1.7, 0.3))
    m_common(a)
    out.append(a)
    return out


# ------------------------------------------------------------------------------------------------ Fenrir Cub
FEN = Skeleton([
    ('Root', None, [0, 9.5, 2.5]),
    ('Chest', 'Root', [0, 9.5, -2]),
    ('Neck', 'Chest', [0, 11, -5]), ('Head', 'Neck', [0, 12, -8.5]), ('Jaw', 'Head', [0, 8.5, -12.5]),
    ('Ear_L', 'Head', [-2.7, 16, -9]), ('Ear_R', 'Head', [2.7, 16, -9]),
    ('Tail1', 'Root', [0, 12.5, 6]), ('Tail2', 'Tail1', [0, 12.5, 10]),
    ('Leg_FL', 'Chest', [-3, 7, -5]), ('Foot_FL', 'Leg_FL', [-3, 3, -5]),
    ('Leg_FR', 'Chest', [3, 7, -5]), ('Foot_FR', 'Leg_FR', [3, 3, -5]),
    ('Leg_BL', 'Root', [-3, 7, 4]), ('Foot_BL', 'Leg_BL', [-3, 3, 4]),
    ('Leg_BR', 'Root', [3, 7, 4]), ('Foot_BR', 'Leg_BR', [3, 3, 4]),
], scale=1.15)


def fen_skin(c, p):
    x, y, z = p
    b = c.bone
    if b == 'body':
        # the back bends between the shoulders and the hips
        if z <= -3.5:
            return {'Chest': 1.0}
        if z >= 2.0:
            return {'Root': 1.0}
        q = (z + 3.5) / 5.5
        return {'Chest': 1 - q, 'Root': q}
    if b == 'head':
        if z > -6:
            return {'Neck': 0.6, 'Head': 0.4}
        return {'Head': 1.0}
    if b == 'jaw':
        return {'Jaw': 1.0}
    if b in ('ear_l', 'ear_r'):
        return {'Ear_' + b[-1].upper(): 1.0}
    if b == 'tail':
        return {'Tail1': 1.0} if z < 9 else {'Tail1': 0.5, 'Tail2': 0.5}
    if b == 'tail_tip':
        return {'Tail2': 1.0}
    if b.startswith('leg_'):
        s = b[-2:].upper()
        return chain(y, [('Leg_' + s, 8, 3), ('Foot_' + s, 3, -1)], 1.2)
    raise ValueError(b)


def fen_anims():
    out = []
    pos = lambda x: max(0.0, x)

    def springs(a, ears=1.0):
        a.spring('Ear_L', 'rx', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'rx')] - pv[('Head', 'rx')]) * 2.5 * ears
                 - (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.3 * ears)
        a.spring('Ear_R', 'rx', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'rx')] - pv[('Head', 'rx')]) * 2.5 * ears
                 - (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.3 * ears)
        a.spring('Ear_L', 'rz', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'ry')] - pv[('Head', 'ry')]) * 2.0)
        a.spring('Ear_R', 'rz', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'ry')] - pv[('Head', 'ry')]) * 2.0)
        a.spring('Tail2', 'ry', 0.25, 0.22, lambda fr, pv: fr[('Tail1', 'ry')] * 0.9)
        a.spring('Tail2', 'rx', 0.25, 0.25, lambda fr, pv: (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.25)
        return a

    # idle: breathing, happy tail wag, head tilts, an ear flick
    L = 2.4
    a = Anim('idle', L, loop=True)
    a.add('Root', y=S(0.25, L))
    a.add('Chest', rx=S(-0.03, L))
    a.add('Neck', rx=C(-0.15), ry=S(0.12, L, 0.1))
    a.add('Head', rx=C(0.12), rz=K((0, 0), (0.9, 0), (1.1, 0.22, 'back'), (1.7, 0.2), (2.0, 0), (L, 0)))
    a.add('Tail1', rx=C(-0.55), ry=S(0.42, L / 4))
    a.add('Ear_L', rz=K((0, 0), (1.95, 0), (2.02, -0.35, 'out'), (2.15, 0.05), (2.3, 0), (L, 0)))
    springs(a)
    out.append(a)

    # walk: a trot (diagonal legs together), the back flexes, head bobs, tail sways
    L = 0.7
    a = Anim('walk', L, loop=True)
    ph = lambda t: 2 * math.pi * t / L
    for leg, sg in (('FL', 1), ('BR', 1), ('FR', -1), ('BL', -1)):
        a.add('Leg_' + leg, rx=(lambda sg: lambda t: 0.5 * sg * math.cos(ph(t)))(sg))
        a.add('Foot_' + leg, rx=(lambda sg, leg: lambda t: (-0.75 if leg[0] == 'F' else 0.55)
              * pos(-sg * math.sin(ph(t))))(sg, leg))
    a.add('Root', y=lambda t: -0.45 * math.cos(2 * ph(t) - 0.4), rz=lambda t: 0.04 * math.sin(ph(t)))
    a.add('Chest', ry=lambda t: 0.06 * math.cos(ph(t)), rx=lambda t: 0.03 * math.cos(2 * ph(t)))
    a.add('Neck', rx=lambda t: -0.15 + 0.06 * math.cos(2 * ph(t) + 0.6))
    a.add('Head', rx=lambda t: 0.12 - 0.04 * math.cos(2 * ph(t) + 1.0), ry=lambda t: -0.05 * math.cos(ph(t)))
    a.add('Tail1', rx=C(-0.45), ry=lambda t: 0.25 * math.sin(ph(t)))
    springs(a)
    out.append(a)

    # run: a bounding gallop, the whole back coils and stretches, ears laid back
    L = 0.45
    a = Anim('run', L, loop=True)
    ph = lambda t: 2 * math.pi * t / L
    for leg, off in (('FL', 0.0), ('FR', 0.12), ('BL', 0.5), ('BR', 0.62)):
        a.add('Leg_' + leg, rx=(lambda off: lambda t: 0.95 * math.cos(ph(t) - off * 2 * math.pi))(off))
        a.add('Foot_' + leg, rx=(lambda off, leg: lambda t: (-1.0 if leg[0] == 'F' else 0.8)
              * pos(-math.sin(ph(t) - off * 2 * math.pi)))(off, leg))
    a.add('Root', y=lambda t: 0.8 - 1.3 * math.cos(ph(t) - 0.9), rx=lambda t: 0.12 * math.cos(ph(t) - 1.6))
    a.add('Chest', rx=lambda t: -0.22 * math.cos(ph(t) - 1.6))
    a.add('Neck', rx=lambda t: -0.25 + 0.15 * math.cos(ph(t) - 1.0))
    a.add('Head', rx=lambda t: 0.25 - 0.12 * math.cos(ph(t) - 1.2))
    a.add('Ear_L', rx=C(0.7)), a.add('Ear_R', rx=C(0.7))
    a.add('Tail1', rx=lambda t: -0.15 + 0.25 * math.cos(ph(t) - 2.0))
    springs(a, 0.4)
    out.append(a)

    # sit: hind legs folded under, front legs straight, tail sweeping the ground, head tilting
    L = 2.6
    a = Anim('sit', L, loop=True)
    a.add('Root', rx=C(0.55), y=C(-1.9), z=C(0.5))
    a.add('Chest', rx=C(0.1))
    for s in ('L', 'R'):
        a.add('Leg_F' + s, rx=C(-0.65))
        a.add('Foot_F' + s, rx=C(0.0))
        a.add('Leg_B' + s, rx=C(0.85), rz=C(0.12 if s == 'R' else -0.12))
        a.add('Foot_B' + s, rx=C(-1.75))
    a.add('Neck', rx=lambda t: -0.45 + 0.03 * math.sin(2 * math.pi * t / L))
    a.add('Head', rx=C(-0.05), rz=K((0, 0), (0.8, 0), (1.05, -0.25, 'back'), (1.8, -0.22), (2.1, 0), (L, 0)))
    a.add('Tail1', rx=C(0.55), ry=S(0.5, L / 3))
    a.add('Root', y=S(0.15, L))
    springs(a)
    out.append(a)

    # bite (0.5 s): rear back, lunge with the jaw wide open, snap, shake
    L = 0.5
    a = Anim('bite', L)
    a.add('Root', z=K((0, 0), (0.1, 1.0), (0.2, -2.2, 'out'), (0.5, 0)), y=K((0, 0), (0.1, -0.6), (0.2, 0.4),
          (0.5, 0)))
    a.add('Chest', rx=K((0, 0), (0.1, 0.1), (0.2, -0.12), (0.5, 0)))
    a.add('Neck', rx=K((0, -0.15), (0.1, 0.15), (0.2, -0.45, 'out'), (0.5, -0.15)))
    a.add('Head', rx=K((0, 0.12), (0.1, 0.2), (0.2, -0.1, 'out'), (0.5, 0.12)),
          ry=lambda t: 0.3 * math.sin((t - 0.25) * 40) * (0.5 - t) * 4 if 0.25 < t < 0.5 else 0.0)
    a.add('Jaw', rx=K((0, 0), (0.1, -0.35), (0.18, -0.75), (0.23, 0.05, 'in3'), (0.5, 0)))
    a.add('Leg_FL', rx=K((0, 0), (0.1, -0.2), (0.2, 0.4), (0.5, 0)))
    a.add('Leg_FR', rx=K((0, 0), (0.1, -0.2), (0.2, 0.35), (0.5, 0)))
    a.add('Leg_BL', rx=K((0, 0), (0.1, 0.25), (0.2, -0.35), (0.5, 0)))
    a.add('Leg_BR', rx=K((0, 0), (0.1, 0.25), (0.2, -0.35), (0.5, 0)))
    a.add('Tail1', rx=K((0, -0.5), (0.2, -0.8), (0.5, -0.5)))
    a.add('Ear_L', rx=K((0, 0), (0.1, 0.5), (0.5, 0))), a.add('Ear_R', rx=K((0, 0), (0.1, 0.5), (0.5, 0)))
    springs(a)
    out.append(a)

    # death (1.6 s): legs give way and it rolls onto its side
    L = 1.6
    a = Anim('death', L)
    a.add('Root', rz=K((0, 0), (0.4, -0.1), (1.0, 1.45, 'in'), (1.12, 1.35, 'out'), (1.6, 1.4)),
          y=K((0, 0), (0.4, -2.5), (1.0, -5.2, 'in'), (1.6, -5.0)), x=K((0, 0), (1.0, 2.5), (1.6, 2.5)))
    for s in ('FL', 'FR', 'BL', 'BR'):
        a.add('Leg_' + s, rx=K((0, 0), (0.4, 0.4 if s[0] == 'B' else -0.4), (1.6, 0.25 if s[0] == 'B' else -0.2)))
        a.add('Foot_' + s, rx=K((0, 0), (0.4, -0.8), (1.6, -0.3)))
    a.add('Neck', rx=K((0, -0.15), (0.4, 0.2), (1.0, -0.1), (1.6, 0.0)))
    a.add('Head', rx=K((0, 0.12), (1.0, 0.3), (1.6, 0.25)))
    a.add('Jaw', rx=K((0, 0), (1.0, -0.2), (1.6, -0.15)))
    a.add('Tail1', rx=K((0, -0.5), (1.6, 0.3)))
    springs(a)
    out.append(a)
    return out


# ------------------------------------------------------------------------------------------------ output
def write_anim(skel, anim, path):
    times, frames = anim.sample(skel.names)
    arr = []
    for j in skel.names:  # the root must come first
        arr.append({'name': j, 'time': [round(t, 4) for t in times],
                    'transform': [flat(skel.local(j, {c: fr[(j, c)] for c in CH})) for fr in frames]})
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump({'animation': arr}, f, separators=(',', ':'))


def write_mob(name, model, skel, skin, anims):
    data = {'mesh_loader': 'skinned_mesh', 'vertices': build_mesh(model, skel, skin), 'armature': skel.armature()}
    os.makedirs(ROOT + 'entity', exist_ok=True)
    with open(ROOT + 'entity/%s.json' % name, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
    for a in anims:
        write_anim(skel, a, ROOT + 'animations/%s/%s.json' % (name, a.name))


def write_all():
    write_mob('labyrinth_minotaur', gen_mobs.minotaur(), MINO, mino_skin, mino_anims())
    write_mob('fenrir_cub', gen_mobs.fenrir(), FEN, fen_skin, fen_anims())


if __name__ == '__main__':
    write_all()
    print('epic fight meshes and animations written')
