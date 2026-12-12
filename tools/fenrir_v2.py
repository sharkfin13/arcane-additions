"""Fuller Epic Fight walk and run for the Fenrir Cub (replace the ones gen_ef.py writes). Run after tools/gen_mobs.py
from the repo root.

Walk: a trot with long strides, the feet lifted and flicked, the back and shoulders rolling against the hips, a bounce
on every step, the head steadying itself against the body, the tail wagging with the second half lagging behind and
the ears and jaw following through.
Run: a bounding gallop with a moment in the air, the whole back flexing, the neck and head reaching out with each
stride, the jaw open while it pants, the ears laid back and the tail streaming out behind in a wave.
"""
import math

import gen_ef as g

pos = lambda x: max(0.0, x)
c, s = math.cos, math.sin


def springs(a, ears=1.0, tail=1.0):
    a.spring('Ear_L', 'rx', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'rx')] - pv[('Head', 'rx')]) * 2.5 * ears
             - (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.3 * ears)
    a.spring('Ear_R', 'rx', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'rx')] - pv[('Head', 'rx')]) * 2.5 * ears
             - (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.3 * ears)
    a.spring('Ear_L', 'rz', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'ry')] - pv[('Head', 'ry')]) * 2.0)
    a.spring('Ear_R', 'rz', 0.3, 0.3, lambda fr, pv: -(fr[('Head', 'ry')] - pv[('Head', 'ry')]) * 2.0)
    a.spring('Tail2', 'ry', 0.25, 0.22, lambda fr, pv: fr[('Tail1', 'ry')] * 0.9 * tail)
    a.spring('Tail2', 'rx', 0.25, 0.25, lambda fr, pv: (fr[('Root', 'y')] - pv[('Root', 'y')]) * 0.3 * tail)
    a.spring('Jaw', 'rx', 0.3, 0.3, lambda fr, pv: (fr[('Head', 'rx')] - pv[('Head', 'rx')]) * 1.2)
    return a


def walk():
    L = 21 / 30
    a = g.Anim('walk', L, loop=True)
    ph = lambda t: 2 * math.pi * t / L
    for leg, sg in (('FL', 1), ('BR', 1), ('FR', -1), ('BL', -1)):
        front = leg[0] == 'F'
        a.add('Leg_' + leg, rx=(lambda sg: lambda t: 0.62 * sg * c(ph(t)))(sg))
        a.add('Foot_' + leg, rx=(lambda sg, front: lambda t: (-0.95 if front else 0.7) * pos(-sg * s(ph(t)))
              + (0.15 if front else -0.1) * pos(sg * s(ph(t))))(sg, front))
    a.add('Root', y=lambda t: -0.55 * c(2 * ph(t) - 0.4), rz=lambda t: 0.05 * s(ph(t)), ry=lambda t: 0.04 * c(ph(t)),
          rx=lambda t: 0.03 * c(2 * ph(t) + 0.6))
    a.add('Chest', ry=lambda t: -0.08 * c(ph(t)), rz=lambda t: -0.04 * s(ph(t)), rx=lambda t: 0.04 * c(2 * ph(t) - 0.3),
          y=lambda t: 0.25 * c(2 * ph(t) - 0.9))
    a.add('Neck', rx=lambda t: -0.15 + 0.07 * c(2 * ph(t) + 0.6), ry=lambda t: 0.06 * c(ph(t)))
    a.add('Head', rx=lambda t: 0.12 - 0.06 * c(2 * ph(t) + 1.0), ry=lambda t: -0.07 * c(ph(t)), rz=lambda t: 0.03 * s(ph(t)))
    a.add('Jaw', rx=lambda t: -0.04 - 0.03 * c(2 * ph(t)))
    a.add('Tail1', rx=lambda t: -0.5 + 0.08 * c(2 * ph(t) - 1.0), ry=lambda t: 0.32 * s(ph(t)))
    springs(a)
    return a


def run():
    L = 12 / 30
    a = g.Anim('run', L, loop=True)
    ph = lambda t: 2 * math.pi * t / L
    for leg, off in (('FL', 0.0), ('FR', 0.12), ('BL', 0.5), ('BR', 0.62)):
        front = leg[0] == 'F'
        a.add('Leg_' + leg, rx=(lambda off, front: lambda t: (1.1 if front else 1.0) * c(ph(t) - off * 2 * math.pi))(off, front))
        a.add('Foot_' + leg, rx=(lambda off, front: lambda t: (-1.15 if front else 0.95)
              * pos(-s(ph(t) - off * 2 * math.pi)))(off, front))
    a.add('Root', y=lambda t: 1.0 - 2.0 * c(ph(t) - 0.9), rx=lambda t: 0.16 * c(ph(t) - 1.6), rz=lambda t: 0.03 * s(ph(t)),
          z=lambda t: 0.6 * c(ph(t) - 0.4))
    a.add('Chest', rx=lambda t: -0.3 * c(ph(t) - 1.6), y=lambda t: 0.3 * c(ph(t) - 1.2))
    a.add('Neck', rx=lambda t: -0.3 + 0.18 * c(ph(t) - 1.0), z=lambda t: -0.4 * c(ph(t) - 1.0))
    a.add('Head', rx=lambda t: 0.28 - 0.14 * c(ph(t) - 1.2), ry=lambda t: 0.04 * s(ph(t)))
    a.add('Jaw', rx=lambda t: -0.22 - 0.1 * c(2 * ph(t)))
    a.add('Ear_L', rx=0.8), a.add('Ear_R', rx=0.8)
    a.add('Tail1', rx=lambda t: -0.1 + 0.28 * c(ph(t) - 2.0), ry=lambda t: 0.12 * s(ph(t) - 0.5))
    springs(a, 0.4, 1.4)
    return a


if __name__ == '__main__':
    for anim in (walk(), run()):
        g.write_anim(g.FEN, anim, g.ROOT + 'animations/fenrir_cub/%s.json' % anim.name)
    print('fenrir walk and run rewritten')
