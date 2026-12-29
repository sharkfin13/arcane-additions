"""Epic Fight assets of the three bosses: skinned meshes, armatures and keyframe animations.

The mesh uses the cubes and texture layout of tools/gen_boss.py, mirrored the way GeckoLib mirrors a geo file, so the
mob's right is +X. The skeletons have knees, elbows, a jointed neck, tail and wings; vertices near a joint are shared,
so nothing comes apart. Every animation is a list of whole-body key poses with an ease per segment.

Signs (front is -Z): +rx swings a hanging limb forward and lifts what points forward (lowers what points back);
+ry turns what points forward toward the mob's left; +rz raises what points to the mob's right.
"""
import math

import gen_boss
import gen_ef
from gen_ef import Anim, C, CH, K, S, Skeleton, chain


# ------------------------------------------------------------------------------------------------ model adapter
class Cube:
    def __init__(self, c):
        self.bone, self.o, self.s = c['bone'], c['o'], c['s']
        self.u, self.v = c['uv']
        self.inflate = 0


class Adapted:
    def __init__(self, model):
        model.pack()
        self.size = model.size
        self.cubes = [Cube(c) for c in model.cubes]

    def pack(self):
        pass


def write_boss(name, skel, skin, anims):
    """Like gen_ef.write_mob, with the mesh mirrored in X."""
    import json
    import os
    mesh = gen_ef.build_mesh(Adapted(gen_boss.MODELS[name]()), skel, skin)
    for key in ('positions', 'normals'):
        a = mesh[key]['array']
        for i in range(0, len(a), 3):
            a[i] = -a[i]
    data = {'mesh_loader': 'skinned_mesh', 'vertices': mesh, 'armature': skel.armature()}
    os.makedirs(gen_ef.ROOT + 'entity', exist_ok=True)
    with open(gen_ef.ROOT + 'entity/%s.json' % name, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
    for a in anims:
        gen_ef.write_anim(skel, a, gen_ef.ROOT + 'animations/%s/%s.json' % (name, a.name))


# ------------------------------------------------------------------------------------------------ pose timelines
def P(*poses, **joints):
    """Merges pose dicts {joint: {channel: value}}; later ones win channel by channel."""
    out = {}
    for pose in poses + (joints,):
        for j, ch in pose.items():
            out.setdefault(j, {}).update(ch)
    return out


def R(rx=None, ry=None, rz=None, x=None, y=None, z=None):
    return {c: v for c, v in zip(CH, (rx, ry, rz, x, y, z)) if v is not None}


def timeline(name, length, base, keys, loop=False):
    """keys: [(time, pose over the base stance, ease of the segment ending here)]."""
    a = Anim(name, length, loop)
    used = set((j, c) for j, ch in base.items() for c in ch)
    for k in keys:
        used |= set((j, c) for j, ch in k[1].items() for c in ch)
    for j, c in sorted(used):
        b = base.get(j, {}).get(c, 0.0)
        track = [(k[0], k[1].get(j, {}).get(c, b), k[2] if len(k) > 2 else 'io') for k in keys]
        a.add(j, **{c: K(*track)})
    return a


def layer(a, joint, **chans):
    a.add(joint, **chans)
    return a


def window(fn, start, end, fade=0.15):
    """fn only between start and end (faded in and out)."""
    def f(t):
        w = max(0.0, min(1.0, (t - start) / fade, (end - t) / fade))
        return fn(t) * w
    return f


# ------------------------------------------------------------------------------------------------ feet on the floor
def joint_heights(skel, fr, joint):
    """World height (blocks) of a joint in one sampled frame."""
    chain_ = []
    j = joint
    while j:
        chain_.append(j)
        j = skel.parent[j]
    m = gen_ef.ident()
    for j in reversed(chain_):
        o, c, s = skel.offset(j), {ch: fr[(j, ch)] for ch in CH}, skel.scale / 16.0
        m = gen_ef.mmul(m, gen_ef.mmul(gen_ef.tr(o[0] + c['x'] * s, o[1] + c['y'] * s, o[2] + c['z'] * s),
                                       gen_ef.rot(c['rx'], c['ry'], c['rz'])))
    return m[1][3]


def grounded(anim, skel, limbs):
    """A limb whose foot would sink into the floor folds until it stands on it. limbs: (upper, lower, end, sign);
    sign +1 bends like a hind leg (knee forward), -1 like a front leg (elbow back)."""
    plain = anim.sample

    def sample(joints):
        times, frames = plain(joints)
        for fr in frames:
            for upper, lower, end, sign in limbs:
                floor_ = skel.pivot[end][1] / 16.0 - 0.02
                if joint_heights(skel, fr, end) >= floor_:
                    continue
                base = [fr[(j, 'rx')] for j in (upper, lower, end)]

                def bend(b):
                    for j, v, k in zip((upper, lower, end), base, (1, -2, 1)):
                        fr[(j, 'rx')] = v + sign * k * b
                    return joint_heights(skel, fr, end)

                steps = [i * 0.05 for i in range(1, 29)]
                best = max(steps, key=bend)
                for b in steps:
                    if bend(b) >= floor_:
                        lo, hi = b - 0.05, b
                        for _ in range(12):
                            mid = (lo + hi) / 2
                            lo, hi = (lo, mid) if bend(mid) >= floor_ else (mid, hi)
                        best = hi
                        break
                bend(best)
        return times, frames
    anim.sample = sample
    return anim


HIND = [('Thigh_R', 'Knee_R', 'Foot_R', 1), ('Thigh_L', 'Knee_L', 'Foot_L', 1)]
FRONT = [('Arm_R', 'Elbow_R', 'Paw_R', -1), ('Arm_L', 'Elbow_L', 'Paw_L', -1)]


# ------------------------------------------------------------------------------------------------ Dragerion
def mirrored(pairs):
    """[(name, parent, (x, y, z))] for the right side -> both sides."""
    out = []
    for side, s in (('R', 1), ('L', -1)):
        for n, par, (x, y, z) in pairs:
            out.append((n + '_' + side, par if par in ('Root', 'Chest', 'Spine') else par + '_' + side, [s * x, y, z]))
    return out


DRAGON = Skeleton([
    ('Root', None, [0, 26, 12]), ('Chest', 'Root', [0, 30, -2]),
    ('Neck1', 'Chest', [0, 37, -10]), ('Neck2', 'Neck1', [0, 44, -16]), ('Neck3', 'Neck2', [0, 51, -21]),
    ('Head', 'Neck3', [0, 58, -27]), ('Jaw', 'Head', [0, 56, -30]),
    ('Tail1', 'Root', [0, 27, 22]), ('Tail2', 'Tail1', [0, 22, 37]), ('Tail3', 'Tail2', [0, 17, 50]),
    ('Tail4', 'Tail3', [0, 14, 63]), ('Tail5', 'Tail4', [0, 13, 76]), ('Tail6', 'Tail5', [0, 12, 88]),
] + mirrored([
    ('Arm', 'Chest', (13, 29, -6)), ('Elbow', 'Arm', (15, 19, -5)), ('Paw', 'Elbow', (15.5, 9, -8)),
    ('Thigh', 'Root', (13, 26, 12)), ('Knee', 'Thigh', (14, 17, 16)), ('Foot', 'Knee', (14, 6, 20)),
    ('Wing1', 'Chest', (9, 40, -2)), ('Wing2', 'Wing1', (25, 58, -1)), ('Wing3', 'Wing2', (41, 79, -1)),
    ('Wing4', 'Wing3', (57, 72, -1)),
]), scale=2.5)


def side_of(bone):
    return 'R' if bone.endswith('_r') else 'L'


def dragon_skin(c, p):
    x, y, z = p
    b = c.bone
    if b == 'body':
        return chain(z, [('Chest', -30, 3), ('Root', 3, 40)], 5.0)
    if b == 'neck':
        # how far along the line from the chest to the skull
        t = ((z + 10) * -17 + (y - 37) * 21) / (17 * 17 + 21 * 21)
        return chain(t, [('Chest', -2.0, 0.04), ('Neck1', 0.04, 0.34), ('Neck2', 0.34, 0.66),
                         ('Neck3', 0.66, 0.96), ('Head', 0.96, 3.0)], 0.12)
    if b == 'head':
        return {'Head': 1.0}
    if b == 'jaw':
        return {'Jaw': 1.0}
    if b.startswith('arm'):
        s = side_of(b)
        return chain(y, [('Arm_' + s, 60, 19), ('Elbow_' + s, 19, 9), ('Paw_' + s, 9, -10)], 3.0)
    if b.startswith('leg'):
        s = side_of(b)
        return chain(y, [('Thigh_' + s, 60, 17), ('Knee_' + s, 17, 6), ('Foot_' + s, 6, -10)], 3.0)
    if b.startswith('wing'):
        s = side_of(b)
        return chain(abs(x), [('Wing1_' + s, 0, 25), ('Wing2_' + s, 25, 41), ('Wing3_' + s, 41, 57),
                              ('Wing4_' + s, 57, 120)], 4.0)
    if b in ('tail', 'tail2'):
        return chain(z, [('Root', 0, 24), ('Tail1', 24, 37), ('Tail2', 37, 50), ('Tail3', 50, 63),
                         ('Tail4', 63, 76), ('Tail5', 76, 88), ('Tail6', 88, 120)], 4.0)
    raise ValueError(b)


def both(joint, rx=None, ry=None, rz=None):
    """The same pose on both sides; ry and rz are given for the right side and mirrored."""
    return {joint + '_R': R(rx, ry, rz),
            joint + '_L': R(rx, None if ry is None else -ry, None if rz is None else -rz)}


def wings(flap, sweep=0.0, fold=0.0):
    """flap raises the wing, sweep brings it forward, fold pulls the outer part in (positive) or spreads it."""
    return P(both('Wing1', ry=sweep, rz=flap), both('Wing2', ry=sweep * 0.5, rz=flap * 0.3 - fold),
             both('Wing3', ry=sweep * 0.4, rz=flap * 0.2 - fold * 1.2), both('Wing4', rz=-fold * 0.5))


def neck(lift, head=0.0, turn=0.0):
    """lift rears the neck up and back (positive) or stretches it forward and down; head counters it."""
    return {'Neck1': R(lift, turn), 'Neck2': R(lift * 0.8, turn), 'Neck3': R(lift * 0.6, turn),
            'Head': R(head, turn)}


def tail(lift, curl=0.0):
    out = {}
    for i in range(1, 7):
        out['Tail%d' % i] = R(-lift * (1.0 if i < 4 else 0.6), curl * (0.5 + i * 0.12))
    return out


def legs(crouch, hip=0.0):
    """Both hind legs: crouch folds them (the root has to drop by about 20 * (1 - cos(crouch)))."""
    return P(both('Thigh', rx=crouch + hip), both('Knee', rx=-crouch * 1.8), both('Foot', rx=crouch * 0.8 - hip))


D_BASE = P(wings(0.02, 0.0, 0.10), neck(0.0), tail(0.0), legs(0.06), both('Arm', rx=0.04, rz=0.05),
           both('Elbow', rx=0.18), both('Paw', rx=-0.16),
           {'Root': R(y=0.0, z=0.0, rx=0.0), 'Chest': R(0.0), 'Jaw': R(-0.12)})


def breathing(a, L, amount=1.0):
    br = S(1.0, L)
    layer(a, 'Chest', rx=lambda t: 0.025 * amount * br(t))
    layer(a, 'Root', y=lambda t: 0.5 * amount * br(t))
    for i, (j, ph) in enumerate((('Neck1', 0.1), ('Neck2', 0.2), ('Neck3', 0.3))):
        layer(a, j, rx=S(0.02 * amount, L, -ph))
    layer(a, 'Head', rx=S(-0.04 * amount, L, -0.35))


def sway(a, L, amount):
    for i in range(1, 7):
        layer(a, 'Tail%d' % i, ry=S(amount * (0.5 + 0.1 * i), L, -0.1 * i))


def dragon_anims():
    out = []
    B = D_BASE

    L = 4.0
    a = timeline('idle', L, B, [(0, {}), (L, {})], True)
    breathing(a, L / 2)
    sway(a, L, 0.11)
    for s, m in (('R', 1), ('L', -1)):
        layer(a, 'Wing1_' + s, rz=S(0.07 * m, L / 2, 0.0))
        layer(a, 'Wing2_' + s, rz=S(0.04 * m, L / 2, -0.12))
        layer(a, 'Wing3_' + s, rz=S(0.04 * m, L / 2, -0.24))
    layer(a, 'Neck2', ry=S(0.07, L, 0.0))
    layer(a, 'Head', ry=S(0.12, L, -0.1))
    out.append(a)

    # heavy four legged walk: diagonal pairs, the lifted limb bends
    L = 1.6
    a = timeline('walk', L, B, [(0, {}), (L, {})], True)

    def cyc(phase):
        return lambda t: math.sin(2 * math.pi * (t / L + phase))

    def up(phase):  # positive while the foot is off the ground and moving forward
        return lambda t: max(0.0, math.cos(2 * math.pi * (t / L + phase)))

    for s, ph in (('R', 0.0), ('L', 0.5)):
        sw, lf = cyc(ph), up(ph)
        layer(a, 'Arm_' + s, rx=lambda t, f=sw: 0.42 * f(t))
        layer(a, 'Elbow_' + s, rx=lambda t, f=lf: 0.6 * f(t))
        layer(a, 'Paw_' + s, rx=lambda t, f=lf, g=sw: -0.45 * f(t) - 0.3 * g(t))
        sw, lf = cyc(ph + 0.5), up(ph + 0.5)
        layer(a, 'Thigh_' + s, rx=lambda t, f=sw, g=lf: 0.36 * f(t) + 0.3 * g(t))
        layer(a, 'Knee_' + s, rx=lambda t, g=lf: -0.55 * g(t))
        layer(a, 'Foot_' + s, rx=lambda t, f=sw, g=lf: -0.36 * f(t) + 0.25 * g(t))
    bob = lambda t: math.cos(4 * math.pi * t / L)
    layer(a, 'Root', y=lambda t: 0.9 * bob(t), rz=S(0.035, L, 0.0))
    layer(a, 'Chest', rx=lambda t: 0.035 * bob(t), ry=S(0.06, L, 0.25))
    layer(a, 'Neck1', rx=lambda t: -0.05 * bob(t), ry=S(-0.05, L, 0.2))
    layer(a, 'Head', rx=lambda t: 0.05 * bob(t))
    sway(a, L, 0.13)
    out.append(a)

    # bite (hit at 0.7 s): rear back with open jaws, lunge, snap, recover
    wind = P(neck(0.34, -0.45), {'Jaw': R(-0.75), 'Root': R(y=-1.5, z=4.0, rx=0.05), 'Chest': R(0.12)},
             legs(0.3), both('Arm', rx=-0.12), wings(0.22, 0.0, 0.0), tail(0.08))
    hit = P(neck(-0.36, 0.55), {'Jaw': R(-0.1), 'Root': R(y=-3.0, z=-9.0, rx=-0.06), 'Chest': R(-0.18)},
            legs(0.2, -0.22), both('Arm', rx=0.45), both('Elbow', rx=0.35), both('Paw', rx=-0.6),
            wings(-0.12, 0.2, 0.25), tail(0.14))
    a = timeline('bite', 1.5, B, [(0, {}), (0.5, wind, 'io'), (0.58, wind), (0.7, hit, 'in3'),
                                  (0.8, P(hit, {'Jaw': R(-0.02)}), 'out'), (0.95, P(hit, {'Jaw': R(-0.3)})),
                                  (1.45, {}, 'io'), (1.5, {})])
    out.append(a)

    # breath (fire from 1.0 s to 3.0 s): deep inhale, head thrust forward, jaws wide, sweeping
    inhale = P(neck(0.3, -0.35), {'Jaw': R(-0.15), 'Chest': R(0.16), 'Root': R(y=-1.0, z=2.0)},
               wings(0.4, -0.1, -0.05), legs(0.22))
    blow = P(neck(-0.2, 0.34), {'Jaw': R(-0.8), 'Chest': R(-0.08), 'Root': R(y=-3.5, z=-3.0)},
             wings(0.2, 0.15, 0.0), legs(0.32, -0.08), both('Arm', rx=0.2), both('Elbow', rx=0.3),
             both('Paw', rx=-0.45), tail(0.18))
    a = timeline('breath', 3.6, B, [(0, {}), (0.75, inhale, 'io'), (1.0, blow, 'out3'), (3.0, blow),
                                    (3.5, {}, 'io'), (3.6, {})])
    for j in ('Neck1', 'Neck2', 'Neck3', 'Head'):
        layer(a, j, ry=window(S(0.07, 1.6, 0.0), 1.0, 3.1))
    layer(a, 'Head', rx=window(S(0.03, 0.14), 1.0, 3.0))
    layer(a, 'Root', z=window(S(0.5, 0.12), 1.0, 3.0))
    sway(a, 1.8, 0.08)
    out.append(a)

    # falling stars (0.8 s): roar at the sky with the wings thrown up
    gather = P(neck(-0.22, -0.1), {'Jaw': R(-0.1), 'Root': R(y=-4.0), 'Chest': R(-0.1)}, legs(0.4),
               wings(-0.1, 0.25, 0.35))
    roar = P(neck(0.24, 0.3), {'Jaw': R(-0.85), 'Root': R(y=1.0, rx=0.14), 'Chest': R(0.18)},
             wings(0.75, -0.15, -0.1), legs(0.1, -0.14), both('Arm', rx=0.3, rz=0.2), both('Elbow', rx=0.5),
             tail(-0.05))
    a = timeline('meteor', 2.6, B, [(0, {}), (0.45, gather), (0.8, roar, 'back'), (2.0, roar),
                                    (2.55, {}, 'io'), (2.6, {})])
    layer(a, 'Head', rz=window(S(0.07, 0.11), 0.8, 1.9))
    layer(a, 'Jaw', rx=window(S(0.07, 0.16), 0.8, 1.9))
    out.append(a)

    # gust (0.9 s): wings up and back, one hard clap forward and down
    raise_ = P(wings(0.9, -0.35, -0.15), neck(0.12, -0.05), {'Root': R(y=-1.0, z=2.0, rx=0.12),
               'Chest': R(0.16), 'Jaw': R(-0.3)}, legs(0.24), both('Arm', rx=0.35), both('Elbow', rx=0.55),
               tail(0.05))
    slam = P(wings(-0.5, 0.85, 0.1), neck(-0.26, 0.3), {'Root': R(y=-4.0, z=-3.0, rx=-0.06),
             'Chest': R(-0.2), 'Jaw': R(-0.55)}, legs(0.45), both('Arm', rx=0.1), both('Elbow', rx=0.25),
             tail(0.22))
    a = timeline('gust', 1.75, B, [(0, {}), (0.7, raise_), (0.78, raise_), (0.95, slam, 'in3'),
                                   (1.2, slam), (1.7, {}, 'io'), (1.75, {})])
    out.append(a)

    # leap: crouch (to 0.6 s), take off, stay in the air flapping until it lands
    crouch = P(neck(-0.18, 0.2), legs(0.75), {'Root': R(y=-6.5, rx=-0.04), 'Chest': R(-0.14)},
               wings(0.7, -0.2, 0.0), both('Arm', rx=0.3), both('Elbow', rx=0.7), both('Paw', rx=-0.7),
               tail(0.2))
    air = P(neck(0.05, 0.05), {'Root': R(y=2.0, rx=0.2), 'Chest': R(0.05), 'Jaw': R(-0.4)},
            both('Thigh', rx=-0.45), both('Knee', rx=-0.5), both('Foot', rx=-0.3), both('Arm', rx=0.75),
            both('Elbow', rx=0.7), both('Paw', rx=-0.5), tail(-0.12))
    a = timeline('leap', 3.2, B, [(0, {}), (0.5, crouch), (0.6, crouch), (0.8, air, 'out3'), (3.2, air)])
    flap = lambda t: math.sin(2 * math.pi * (t - 0.6) / 0.62)
    for s, m in (('R', 1), ('L', -1)):
        layer(a, 'Wing1_' + s, rz=window(lambda t, m=m: m * (0.25 + 0.55 * flap(t)), 0.55, 9, 0.2))
        layer(a, 'Wing2_' + s, rz=window(lambda t, m=m: m * 0.3 * math.sin(2 * math.pi * (t - 0.72) / 0.62),
                                         0.6, 9, 0.2))
        layer(a, 'Wing3_' + s, rz=window(lambda t, m=m: m * 0.3 * math.sin(2 * math.pi * (t - 0.84) / 0.62),
                                         0.6, 9, 0.2))
    out.append(a)

    # landing: absorb the impact and rise
    impact = P(neck(-0.3, 0.35), legs(0.85), {'Root': R(y=-8.0, rx=-0.06), 'Chest': R(-0.16),
               'Jaw': R(-0.5)}, wings(-0.3, 0.35, 0.3), both('Arm', rx=0.55), both('Elbow', rx=0.6),
               both('Paw', rx=-0.9), tail(0.22))
    a = timeline('land', 0.9, B, [(0, P(neck(0.05, 0.05), legs(0.2), wings(0.4, 0.0, 0.0),
                                        both('Arm', rx=0.6), both('Elbow', rx=0.5))),
                                  (0.12, impact, 'out'), (0.35, impact), (0.85, {}, 'io'), (0.9, {})])
    out.append(a)

    # supernova (3.5 s): curl up and shake while it charges, then burst open
    curl = P(neck(-0.3, -0.35), legs(0.6), {'Root': R(y=-6.0, rx=-0.06), 'Chest': R(-0.2), 'Jaw': R(-0.05)},
             wings(0.35, 1.0, 0.45), both('Arm', rx=0.6, rz=-0.1), both('Elbow', rx=0.9), both('Paw', rx=-0.8),
             tail(0.0, 0.32))
    burst = P(neck(0.24, 0.3), legs(0.05, -0.1), {'Root': R(y=3.0, rx=0.22), 'Chest': R(0.22), 'Jaw': R(-0.9)},
              wings(0.95, -0.25, -0.2), both('Arm', rx=0.3, rz=0.5), both('Elbow', rx=0.25), tail(-0.1))
    a = timeline('nova', 4.6, B, [(0, {}), (1.0, curl), (3.3, P(curl, {'Root': R(y=-7.5)})),
                                  (3.52, burst, 'back'), (4.0, burst), (4.55, {}, 'io'), (4.6, {})])
    for j, amp in (('Root', 0.0), ('Chest', 0.03), ('Head', 0.06), ('Wing1_R', 0.04), ('Wing1_L', -0.04)):
        layer(a, j, rz=window(lambda t, amp=amp: amp * math.sin(t * 62) * min(1.0, t / 3.0), 1.0, 3.35))
    layer(a, 'Root', x=window(lambda t: 0.7 * math.sin(t * 55) * min(1.0, t / 3.0), 1.0, 3.35))
    out.append(a)

    # death: a last rear up, then it crumples
    rear = P(neck(0.24, 0.3), {'Jaw': R(-0.8), 'Root': R(y=1.0, rx=0.2)}, wings(0.6, 0.0, 0.0))
    down = P({'Root': R(y=-12.5, rx=-0.04, rz=0.12), 'Chest': R(-0.2), 'Jaw': R(-0.35),
              'Neck1': R(-0.55), 'Neck2': R(-0.3, 0.12), 'Neck3': R(0.1, 0.15), 'Head': R(0.6, 0.2)},
             legs(1.25), wings(-0.75, -0.1, 0.25), both('Arm', rx=1.0, rz=0.25), both('Elbow', rx=0.4),
             both('Paw', rx=0.1), tail(0.05, 0.12))
    a = timeline('death', 1.6, B, [(0, {}), (0.35, rear, 'out'), (0.95, down, 'in'),
                                   (1.1, P(down, {'Root': R(y=-11.3)}), 'out'), (1.3, down, 'in'), (1.6, down)])
    out.append(a)
    return out


# ------------------------------------------------------------------------------------------------ Pig Bob
PIG = Skeleton([
    ('Root', None, [0, 16, 0]), ('Spine', 'Root', [0, 19.5, 0]), ('Chest', 'Spine', [0, 24, 0]),
    ('Head', 'Chest', [0, 31, 0]),
    ('Cape1', 'Chest', [0, 29.5, 6]), ('Cape2', 'Cape1', [0, 22, 6.5]), ('Cape3', 'Cape2', [0, 15, 6.5]),
] + mirrored([
    ('Arm', 'Chest', (11.5, 28.5, 0)), ('Elbow', 'Arm', (13.5, 20.5, 0)), ('Hand', 'Elbow', (13.5, 13.5, 0)),
    ('Thigh', 'Root', (5, 16, 0)), ('Knee', 'Thigh', (5.5, 9, 0)), ('Foot', 'Knee', (5.5, 3, 0)),
]) + [('Sword', 'Hand_R', [13.5, 12.5, -1])], scale=1.45)


def pig_skin(c, p):
    x, y, z = p
    b = c.bone
    if b == 'body':
        if y <= 14.5:
            return {'Root': 1.0}
        return chain(y, [('Root', 0, 18.5), ('Spine', 18.5, 23.5), ('Chest', 23.5, 40)], 1.5)
    if b == 'head':
        return {'Head': 1.0}
    if b == 'cape':
        return chain(y, [('Cape1', 40, 22), ('Cape2', 22, 15), ('Cape3', 15, -5)], 3.0)
    if b == 'sword':
        return {'Sword': 1.0}
    if b.startswith('arm'):
        s = side_of(b)
        if c.o[1] >= 26:  # the pauldrons stay whole
            return {'Arm_' + s: 1.0}
        return chain(y, [('Arm_' + s, 40, 20.5), ('Elbow_' + s, 20.5, 14.5), ('Hand_' + s, 14.5, 0)], 1.5)
    if b.startswith('leg'):
        s = side_of(b)
        return chain(y, [('Thigh_' + s, 30, 9), ('Knee_' + s, 9, 3), ('Foot_' + s, 3, -5)], 1.5)
    raise ValueError(b)


def stance(crouch, spread=0.0, right=0.0, left=0.0):
    """Legs: crouch bends both knees, right/left step that leg forward; the root has to drop about 13*(1-cos)."""
    out = {}
    for s, m, step in (('R', 1, right), ('L', -1, left)):
        out['Thigh_' + s] = R(crouch + step, rz=m * spread)
        out['Knee_' + s] = R(-crouch * 2.0 - max(0.0, step) * 0.5)
        out['Foot_' + s] = R(crouch - step + max(0.0, step) * 0.5, rz=-m * spread)
    return out


def arm(side, rx=0.0, ry=0.0, rz=0.0, elbow=0.0, hand=0.0):
    return {'Arm_' + side: R(rx, ry, rz), 'Elbow_' + side: R(elbow), 'Hand_' + side: R(hand)}


def cape(lift, side=0.0):
    """lift blows the cape out behind."""
    return {'Cape1': R(-lift, rz=side), 'Cape2': R(-lift * 0.55, rz=side), 'Cape3': R(-lift * 0.4, rz=side)}


def cape_spring(a):
    for j, k, d in (('Cape1', 0.18, 0.28), ('Cape2', 0.14, 0.22), ('Cape3', 0.11, 0.18)):
        a.spring(j, 'rx', k, d, lambda fr, pv: (fr[('Root', 'z')] - pv[('Root', 'z')]) * 0.12
                 + (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.06)
    return a


PG_BASE = P(stance(0.14, 0.09), arm('R', rx=0.22, rz=0.1, elbow=0.55, hand=0.0), arm('L', rx=0.05, rz=-0.14,
            elbow=0.3), cape(0.08), {'Sword': R(-0.62, 0.0, 0.0), 'Root': R(rx=0.0, ry=0.0, y=-0.2, z=0.0),
            'Spine': R(0.0, 0.0), 'Chest': R(0.0, 0.0), 'Head': R(0.0, 0.0)})


def pig_anims():
    out = []
    B = PG_BASE

    L = 3.2
    a = timeline('idle', L, B, [(0, {}), (L, {})], True)
    br = S(1.0, L / 2)
    layer(a, 'Chest', rx=lambda t: 0.04 * br(t))
    layer(a, 'Root', y=lambda t: -0.25 * br(t))
    layer(a, 'Head', rx=lambda t: -0.035 * br(t), ry=S(0.14, L, 0.1))
    layer(a, 'Arm_L', rz=lambda t: -0.035 * br(t))
    layer(a, 'Arm_R', rz=lambda t: 0.035 * br(t))
    layer(a, 'Cape1', rx=S(-0.05, L, 0.0))
    layer(a, 'Cape2', rx=S(-0.06, L, -0.15))
    layer(a, 'Cape3', rx=S(-0.07, L, -0.3))
    out.append(a)

    L = 1.1
    a = timeline('walk', L, P(B, cape(0.42)), [(0, {}), (L, {})], True)

    def cyc(phase):
        return lambda t: math.sin(2 * math.pi * (t / L + phase))

    def up(phase):
        return lambda t: max(0.0, math.cos(2 * math.pi * (t / L + phase)))

    for s, ph in (('R', 0.0), ('L', 0.5)):
        sw, lf = cyc(ph), up(ph)
        layer(a, 'Thigh_' + s, rx=lambda t, f=sw, g=lf: 0.52 * f(t) + 0.2 * g(t))
        layer(a, 'Knee_' + s, rx=lambda t, g=lf: -0.85 * g(t))
        layer(a, 'Foot_' + s, rx=lambda t, f=sw, g=lf: -0.45 * f(t) + 0.55 * g(t))
    layer(a, 'Arm_L', rx=lambda t: 0.45 * math.sin(2 * math.pi * t / L))
    layer(a, 'Elbow_L', rx=lambda t: 0.25 * max(0.0, math.sin(2 * math.pi * t / L)))
    layer(a, 'Arm_R', rx=lambda t: -0.14 * math.sin(2 * math.pi * t / L))
    layer(a, 'Root', y=lambda t: 0.7 * math.cos(4 * math.pi * t / L), ry=S(0.09, L, 0.25))
    layer(a, 'Chest', ry=S(-0.16, L, 0.25), rx=C(-0.08))
    layer(a, 'Head', ry=S(0.08, L, 0.25))
    for i, j in enumerate(('Cape1', 'Cape2', 'Cape3')):
        layer(a, j, rx=S(-0.09, L / 2, -0.2 * i))
    out.append(a)

    # three cuts (at 0.5, 1.0 and 1.7 s): right to left, left to right, then from over the head
    w1 = P(stance(0.3, 0.1, right=-0.25, left=0.35), {'Root': R(y=-1.6, ry=-0.35), 'Spine': R(0.0, -0.3),
           'Chest': R(0.0, -0.35), 'Head': R(0.0, 0.8), 'Sword': R(-0.35)},
           arm('R', rx=1.45, ry=-1.15, rz=0.15, elbow=0.55, hand=-0.5), arm('L', rx=0.9, rz=-0.3, elbow=0.7),
           cape(0.2, -0.1))
    h1 = P(stance(0.4, 0.12, right=0.45, left=-0.2), {'Root': R(y=-2.6, ry=0.35, z=-2.0), 'Spine': R(-0.08, 0.35),
           'Chest': R(-0.08, 0.4), 'Head': R(0.1, -0.8), 'Sword': R(-0.15)},
           arm('R', rx=1.35, ry=0.95, elbow=0.1, hand=-1.25), arm('L', rx=-0.3, rz=-0.55, elbow=0.4),
           cape(0.75, 0.2))
    w2 = P(h1, {'Sword': R(-0.2), 'Root': R(ry=0.45), 'Chest': R(ry=0.45), 'Head': R(ry=-0.9)},
           arm('R', rx=1.6, ry=1.15, elbow=0.6, hand=-0.8))
    h2 = P(stance(0.4, 0.12, right=-0.2, left=0.45), {'Root': R(y=-2.6, ry=-0.35, z=-3.0), 'Spine': R(-0.08, -0.3),
           'Chest': R(-0.08, -0.4), 'Head': R(0.1, 0.8), 'Sword': R(-0.15)},
           arm('R', rx=1.45, ry=-1.1, rz=0.1, elbow=0.05, hand=-1.35), arm('L', rx=0.9, rz=-0.4, elbow=0.5),
           cape(0.75, -0.2))
    w3 = P(stance(0.12, 0.1), {'Root': R(y=0.4, z=-2.0), 'Spine': R(0.18), 'Chest': R(0.22), 'Head': R(-0.25),
           'Sword': R(0.15)}, arm('R', rx=2.95, rz=0.1, elbow=0.55, hand=0.1),
           arm('L', rx=2.8, ry=0.25, rz=-0.1, elbow=0.6), cape(0.15))
    h3 = P(stance(0.55, 0.12, right=0.4, left=-0.15), {'Root': R(y=-4.6, z=-5.0), 'Spine': R(-0.3),
           'Chest': R(-0.3), 'Head': R(0.45), 'Sword': R(-0.3)},
           arm('R', rx=0.95, rz=0.05, elbow=0.05, hand=-0.45), arm('L', rx=0.8, ry=0.35, elbow=0.3),
           cape(0.95))
    a = timeline('slash', 2.4, B, [(0, {}), (0.36, w1), (0.4, w1), (0.52, h1, 'in3'), (0.66, h1),
                                   (0.86, w2), (1.02, h2, 'in3'), (1.18, h2), (1.52, w3), (1.6, w3),
                                   (1.72, h3, 'in3'), (1.95, h3), (2.35, {}, 'io'), (2.4, {})])
    cape_spring(a)
    out.append(a)

    # dash (leaves at 0.8 s): sink low with the sword drawn back, then fly forward point first
    wind = P(stance(0.65, 0.14, right=-0.3, left=0.35), {'Root': R(y=-5.0, z=3.0, ry=-0.3), 'Spine': R(-0.18, -0.25),
             'Chest': R(-0.14, -0.3), 'Head': R(0.3, 0.6), 'Sword': R(0.05)},
             arm('R', rx=-0.55, rz=0.25, elbow=1.35, hand=-0.1), arm('L', rx=1.35, ry=0.3, elbow=0.2),
             cape(0.1))
    go = P({'Root': R(y=-3.0, z=-3.0, rx=-0.34), 'Spine': R(-0.2, 0.15), 'Chest': R(-0.14, 0.2),
            'Head': R(0.62, -0.2), 'Sword': R(-0.05)},
           arm('R', rx=1.95, ry=0.2, elbow=0.05, hand=-1.25), arm('L', rx=-0.9, rz=-0.35, elbow=0.25),
           {'Thigh_R': R(1.0), 'Knee_R': R(-1.15), 'Foot_R': R(0.25), 'Thigh_L': R(-0.55), 'Knee_L': R(-0.35),
            'Foot_L': R(0.5)}, cape(1.25))
    a = timeline('dash', 1.8, B, [(0, {}), (0.55, wind), (0.76, P(wind, {'Root': R(y=-5.6)})),
                                  (0.92, go, 'out3'), (1.5, go), (1.75, {}, 'io'), (1.8, {})])
    for i, j in enumerate(('Cape1', 'Cape2', 'Cape3')):
        layer(a, j, rz=window(S(0.12, 0.28, -0.2 * i), 0.85, 1.6))
    out.append(a)

    # vortex (slam at 2.6 s): sword to the sky, then into the ground
    raise_ = P(stance(0.1, 0.2), {'Root': R(y=0.0), 'Spine': R(0.1), 'Chest': R(0.14), 'Head': R(0.32),
               'Sword': R(-1.35)}, arm('R', rx=2.95, rz=0.12, elbow=0.1, hand=0.0),
               arm('L', rx=0.35, rz=-1.25, elbow=0.55, hand=0.3), cape(0.7))
    windup = P(raise_, stance(0.0, 0.2), {'Root': R(y=1.2), 'Chest': R(0.24), 'Sword': R(0.15)},
               arm('R', rx=3.05, rz=0.1, elbow=0.6, hand=0.15), arm('L', rx=2.7, ry=0.3, elbow=0.6))
    slam = P(stance(0.85, 0.16, right=0.3), {'Root': R(y=-7.5, z=-2.0), 'Spine': R(-0.34), 'Chest': R(-0.32),
             'Head': R(0.5), 'Sword': R(-1.25)}, arm('R', rx=0.95, elbow=0.1, hand=-0.45),
             arm('L', rx=0.85, ry=0.45, elbow=0.25), cape(1.1))
    a = timeline('vortex', 3.6, B, [(0, {}), (0.6, raise_), (2.1, raise_), (2.45, windup), (2.62, slam, 'in3'),
                                    (3.05, slam), (3.55, {}, 'io'), (3.6, {})])
    for i, j in enumerate(('Cape1', 'Cape2', 'Cape3')):
        layer(a, j, rx=window(S(-0.22, 0.45, -0.18 * i), 0.5, 2.3), rz=window(S(0.14, 0.7, -0.15 * i), 0.5, 2.3))
    layer(a, 'Arm_R', rz=window(S(0.04, 0.3), 0.7, 2.1))
    layer(a, 'Chest', ry=window(S(0.1, 0.9), 0.6, 2.1))
    out.append(a)

    # sword wave (at 0.9 s): a long rising swing to the right shoulder and a downward cut
    up_ = P(stance(0.22, 0.12, right=-0.3, left=0.3), {'Root': R(y=-0.8, ry=-0.3), 'Spine': R(0.14, -0.2),
            'Chest': R(0.18, -0.3), 'Head': R(-0.15, 0.6), 'Sword': R(0.1)},
            arm('R', rx=2.75, rz=0.35, elbow=0.6, hand=0.1), arm('L', rx=2.3, ry=0.45, elbow=0.75), cape(0.2))
    down = P(stance(0.6, 0.12, right=0.45, left=-0.2), {'Root': R(y=-5.0, z=-4.0, ry=0.2), 'Spine': R(-0.3, 0.2),
             'Chest': R(-0.28, 0.25), 'Head': R(0.45, -0.4), 'Sword': R(-0.1)},
             arm('R', rx=0.65, ry=0.35, elbow=0.05, hand=-0.5), arm('L', rx=-0.35, rz=-0.5, elbow=0.35),
             cape(1.0))
    a = timeline('wave', 2.4, B, [(0, {}), (0.68, up_), (0.78, up_), (0.92, down, 'in3'), (1.55, down),
                                  (2.35, {}, 'io'), (2.4, {})])
    cape_spring(a)
    out.append(a)

    # warp: wrap up and sink, then come out ready
    sink = P(stance(0.9, 0.05), {'Root': R(y=-8.0), 'Spine': R(-0.3), 'Chest': R(-0.3), 'Head': R(-0.25),
             'Sword': R(-0.5)}, arm('R', rx=0.9, ry=0.9, elbow=1.3), arm('L', rx=0.9, ry=-0.9, elbow=1.3),
             cape(-0.3))
    a = timeline('warp', 0.9, B, [(0, {}), (0.45, sink, 'in'), (0.6, sink), (0.85, {}, 'back'), (0.9, {})])
    out.append(a)

    # death: the sword drops, to the knees, then on its face
    stagger = P({'Root': R(y=-0.5, z=2.0), 'Chest': R(0.22), 'Head': R(0.35)}, arm('R', rx=-0.2, rz=0.35),
                arm('L', rx=0.9, rz=-0.4, elbow=0.8), stance(0.2, 0.1))
    kneel = P({'Root': R(y=-8.0), 'Spine': R(-0.12), 'Chest': R(-0.1), 'Head': R(-0.35), 'Sword': R(-0.2)},
              arm('R', rx=0.1, rz=0.15, elbow=0.15), arm('L', rx=0.1, rz=-0.15, elbow=0.2),
              {'Thigh_R': R(0.15), 'Knee_R': R(-1.65), 'Foot_R': R(0.4), 'Thigh_L': R(0.15),
               'Knee_L': R(-1.65), 'Foot_L': R(0.4)})
    fall = P({'Root': R(y=-11.5, z=-6.0, rx=-1.42), 'Spine': R(0.0), 'Chest': R(0.0), 'Head': R(0.55, 0.4),
              'Sword': R(-0.1)}, arm('R', rx=2.6, rz=0.3, elbow=0.2), arm('L', rx=2.5, rz=-0.35, elbow=0.3),
             {'Thigh_R': R(0.05), 'Knee_R': R(-0.2), 'Foot_R': R(-0.3), 'Thigh_L': R(0.0), 'Knee_L': R(-0.1),
              'Foot_L': R(-0.3)}, cape(0.05))
    a = timeline('death', 1.6, B, [(0, {}), (0.25, stagger, 'out'), (0.65, kneel, 'in'), (0.85, kneel),
                                   (1.25, fall, 'in'), (1.6, fall)])
    out.append(a)
    return out


# ------------------------------------------------------------------------------------------------ the muscle man
MAN = Skeleton([
    ('Root', None, [0, 12, 0]), ('Chest', 'Root', [0, 17, 0]), ('Head', 'Chest', [0, 24, 0]),
    ('Sweat', 'Head', [0, 29, -5]),
] + mirrored([
    ('Arm', 'Chest', (7.5, 22, 0)), ('Elbow', 'Arm', (10, 15, 0)),
    ('Thigh', 'Root', (3, 12, 0)), ('Knee', 'Thigh', (3, 6.5, 0)),
]), scale=1.1)


def man_skin(c, p):
    x, y, z = p
    b = c.bone
    if b == 'body':
        return chain(y, [('Root', 0, 15), ('Chest', 15, 30)], 2.0)
    if b == 'head':
        return {'Head': 1.0}
    if b == 'sweat':
        return {'Sweat': 1.0}
    s = side_of(b)
    if b.startswith('arm') or b.startswith('forearm'):
        return chain(y, [('Arm_' + s, 40, 14.5), ('Elbow_' + s, 14.5, -5)], 1.5)
    if b.startswith('leg'):
        return chain(y, [('Thigh_' + s, 30, 6.5), ('Knee_' + s, 6.5, -5)], 1.5)
    raise ValueError(b)


def limb(side, rx=0.0, ry=0.0, rz=0.0, elbow=0.0, turn=0.0):
    """An arm; turn and ry are given as for the right arm (positive = inward) and mirrored for the left."""
    m = 1 if side == 'R' else -1
    return {'Arm_' + side: R(rx, m * ry, m * rz), 'Elbow_' + side: R(elbow, m * turn)}


def arms(**kw):
    return P(limb('R', **kw), limb('L', **kw))


def feet(crouch=0.0, right=0.0, left=0.0, spread=0.0):
    out = {}
    for s, m, step in (('R', 1, right), ('L', -1, left)):
        out['Thigh_' + s] = R(crouch + step, rz=m * spread)
        out['Knee_' + s] = R(-crouch * 2.0 - max(0.0, step) * 0.4)
    return out


SHY = P(arms(rx=0.35, rz=0.04, elbow=0.75, turn=0.95), feet(0.0, spread=-0.02),
        {'Root': R(y=0.0, z=0.0, ry=0.0, rx=0.0), 'Chest': R(-0.08, 0.0), 'Head': R(-0.06, 0.0, 0.0)})
MAD = P(arms(rx=0.15, rz=0.34, elbow=0.55, turn=0.25), feet(0.12, spread=0.14),
        {'Root': R(y=-0.3, z=0.0, ry=0.0, rx=0.0), 'Chest': R(-0.16, 0.0), 'Head': R(0.14, 0.0, 0.0)})


def man_walk(name, base, L, swing):
    a = timeline(name, L, base, [(0, {}), (L, {})], True)

    def cyc(phase):
        return lambda t: math.sin(2 * math.pi * (t / L + phase))

    def up(phase):
        return lambda t: max(0.0, math.cos(2 * math.pi * (t / L + phase)))

    for s, ph in (('R', 0.0), ('L', 0.5)):
        sw, lf = cyc(ph), up(ph)
        layer(a, 'Thigh_' + s, rx=lambda t, f=sw, g=lf: 0.5 * f(t) + 0.2 * g(t))
        layer(a, 'Knee_' + s, rx=lambda t, g=lf: -0.9 * g(t))
        sw = cyc(ph + 0.5)
        layer(a, 'Arm_' + s, rx=lambda t, f=sw: swing * f(t))
        layer(a, 'Elbow_' + s, rx=lambda t, f=sw: swing * 0.5 * max(0.0, f(t)))
    layer(a, 'Root', y=lambda t: 0.4 * math.cos(4 * math.pi * t / L), ry=S(0.08, L, 0.25))
    layer(a, 'Chest', ry=S(-0.14, L, 0.25))
    layer(a, 'Sweat', y=S(0.3, L / 2))
    return a


def man_anims():
    out = []
    B = SHY

    L = 3.0
    a = timeline('idle', L, B, [(0, {}), (L, {})], True)
    br = S(1.0, L / 2)
    layer(a, 'Chest', rx=lambda t: 0.035 * br(t))
    # looks away, shifts its weight, fidgets with its hands
    layer(a, 'Head', ry=K((0, 0), (0.5, 0), (0.8, 0.45), (1.3, 0.45), (1.7, -0.35), (2.2, -0.35), (2.6, 0), (L, 0)),
          rz=S(0.05, L, 0.1))
    layer(a, 'Root', x=S(0.35, L), rz=S(0.02, L))
    layer(a, 'Elbow_R', rx=S(0.07, 0.6))
    layer(a, 'Elbow_L', rx=S(-0.07, 0.6))
    layer(a, 'Sweat', y=K((0, 0.5), (1.3, -1.2), (1.31, 0.5), (2.7, -1.2), (2.71, 0.5), (L, 0.5)))
    out.append(a)

    a = timeline('idle_angry', 2.4, MAD, [(0, {}), (2.4, {})], True)
    br = S(1.0, 1.2)
    layer(a, 'Chest', rx=lambda t: 0.07 * br(t))
    layer(a, 'Arm_R', rz=lambda t: 0.06 * br(t))
    layer(a, 'Arm_L', rz=lambda t: -0.06 * br(t))
    layer(a, 'Root', y=lambda t: -0.3 * br(t))
    layer(a, 'Head', ry=S(0.1, 2.4))
    out.append(a)

    out.append(man_walk('walk', SHY, 1.0, 0.28))
    out.append(man_walk('walk_angry', MAD, 0.9, 0.6))

    # sorry (hit at 1.4 s): a deep bow, a timid wind up, one terrible punch, another bow
    bow = P(arms(rx=0.55, elbow=0.6, turn=0.95), {'Root': R(y=-0.4, z=1.5), 'Chest': R(-0.85), 'Head': R(-0.3)})
    wind = P(limb('R', rx=-0.75, rz=0.15, elbow=1.9, turn=0.2), limb('L', rx=1.25, ry=0.35, elbow=0.3),
             feet(0.3, right=-0.35, left=0.45), {'Root': R(y=-1.8, z=1.0, ry=-0.55), 'Chest': R(-0.05, -0.55),
             'Head': R(0.0, 0.95)})
    punch = P(limb('R', rx=1.62, ry=0.2, elbow=0.0), limb('L', rx=-0.55, rz=0.2, elbow=1.7),
              feet(0.42, right=0.45, left=-0.3), {'Root': R(y=-2.8, z=-4.5, ry=0.45), 'Chest': R(-0.2, 0.55),
              'Head': R(0.1, -0.9)})
    sorry2 = P(arms(rx=0.5, elbow=0.7, turn=0.95), {'Chest': R(-0.6), 'Head': R(-0.25)})
    a = timeline('sorry', 2.3, B, [(0, {}), (0.38, bow), (0.68, bow), (1.15, wind), (1.28, wind),
                                   (1.4, punch, 'in3'), (1.68, punch), (1.98, sorry2), (2.3, {})])
    out.append(a)

    # flurry: eight punches, one every 0.2 s from 0.7 s
    guard = P(arms(rx=0.75, rz=0.12, elbow=1.75, turn=0.35), feet(0.3, right=-0.25, left=0.3),
              {'Root': R(y=-1.8), 'Chest': R(-0.2), 'Head': R(0.15)})
    keys = [(0, {}), (0.45, guard, 'out'), (0.6, guard)]
    for i in range(8):
        s, m = ('R', 1) if i % 2 == 0 else ('L', -1)
        t = 0.7 + i * 0.2
        keys.append((t, P(guard, limb(s, rx=1.55, ry=0.28, elbow=0.05),
                          {'Chest': R(-0.26, m * 0.34), 'Root': R(y=-2.0, z=-1.6, ry=m * 0.14),
                           'Head': R(0.18, -m * 0.4)}), 'in'))
        if i < 7:
            keys.append((t + 0.1, P(guard, {'Root': R(y=-1.8, z=-1.0)}), 'out'))
    keys += [(2.3, guard, 'out'), (2.8, {}, 'io'), (2.9, {})]
    a = timeline('flurry', 2.9, B, keys)
    layer(a, 'Head', rz=window(S(0.1, 0.4), 0.7, 2.2))
    out.append(a)

    # leap: crouch with arms back, jump with a double fist over the head, held until it lands
    crouch = P(arms(rx=-0.9, rz=0.2, elbow=0.45), feet(0.85, spread=0.05), {'Root': R(y=-4.6), 'Chest': R(-0.45),
               'Head': R(0.4)})
    air = P(arms(rx=2.85, ry=0.2, elbow=0.75, turn=0.3), {'Thigh_R': R(0.75), 'Knee_R': R(-1.35),
            'Thigh_L': R(0.15), 'Knee_L': R(-0.85), 'Root': R(y=0.5), 'Chest': R(0.22), 'Head': R(-0.15)})
    a = timeline('leap', 3.2, B, [(0, {}), (0.55, crouch), (0.7, crouch), (0.9, air, 'out3'), (3.2, air)])
    out.append(a)

    impact = P(arms(rx=0.7, ry=0.25, elbow=0.1), feet(0.95, spread=0.18), {'Root': R(y=-5.5, z=-1.5),
               'Chest': R(-0.6), 'Head': R(0.55)})
    a = timeline('land', 0.9, B, [(0, P(arms(rx=2.6, elbow=0.6), feet(0.3))), (0.1, impact, 'in'),
                                  (0.4, impact), (0.85, {}, 'io'), (0.9, {})])
    out.append(a)

    # clap (at 1.1 s): arms flung wide, then the palms meet in front
    open_ = P(arms(rx=1.35, ry=-1.25, rz=0.1, elbow=0.15), feet(0.3, spread=0.16), {'Root': R(y=-1.4, z=1.0),
              'Chest': R(0.25), 'Head': R(-0.12)})
    shut = P(arms(rx=1.5, ry=0.52, elbow=0.08, turn=0.1), feet(0.42, spread=0.16), {'Root': R(y=-2.4, z=-2.5),
             'Chest': R(-0.3), 'Head': R(0.22)})
    a = timeline('clap', 2.1, B, [(0, {}), (0.8, open_), (0.95, open_), (1.1, shut, 'in3'), (1.5, shut),
                                  (2.05, {}, 'io'), (2.1, {})])
    for s, m in (('R', 1), ('L', -1)):
        layer(a, 'Arm_' + s, ry=window(S(0.05 * m, 0.09), 1.1, 1.5, 0.05))
    out.append(a)

    # death: staggers and falls flat on its back
    stagger = P(arms(rx=0.9, rz=0.6, elbow=0.5), {'Root': R(y=-0.5, z=1.0), 'Chest': R(0.3), 'Head': R(0.35)},
                feet(0.25))
    flat_ = P(arms(rx=0.15, rz=1.15, elbow=0.2), {'Root': R(y=-9.3, z=7.0, rx=1.52), 'Chest': R(0.02),
              'Head': R(0.05, 0.45), 'Thigh_R': R(0.12, rz=0.18), 'Knee_R': R(-0.15),
              'Thigh_L': R(-0.02, rz=-0.14), 'Knee_L': R(0.0)})
    a = timeline('death', 1.6, B, [(0, {}), (0.3, stagger, 'out'), (0.95, flat_, 'in'),
                                   (1.12, P(flat_, {'Root': R(y=-8.2)}), 'out'), (1.3, flat_, 'in'), (1.6, flat_)])
    out.append(a)
    return out


BOSSES = {'dragerion': (DRAGON, dragon_skin, dragon_anims), 'pig_bob': (PIG, pig_skin, pig_anims),
          'weak_muscle': (MAN, man_skin, man_anims)}


def build(name):
    skel, _, anims = BOSSES[name]
    out = anims()
    for a in out:
        if name == 'dragerion':
            grounded(a, skel, HIND + FRONT)
        elif name == 'pig_bob' and a.name != 'death':
            grounded(a, skel, HIND)
    return out


def write_all():
    for name, (skel, skin, anims) in BOSSES.items():
        write_boss(name, skel, skin, build(name))


if __name__ == '__main__':
    write_all()
    print('boss epic fight meshes and animations written')
