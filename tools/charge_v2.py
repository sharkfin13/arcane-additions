"""A fuller Epic Fight charge gallop for the Labyrinth Minotaur (replaces the one gen_ef.py writes).

The boss runs at about 10 blocks per second in a charge, so the cycle is short (11 frames, 0.37 s). Compared to a plain gallop it
has: a bounce on every footfall (two per cycle), the whole spine rolling and twisting with the stride, the head
nodding with each step while the horns stay lowered, hips and shoulders turning against each other, the free arm
pumping, the axe arm braced and swaying with the axe, the hooves kicking up behind and the loincloth and horns following
through on springs. Run after tools/gen_mobs.py from the repo root.
"""
import math

import gen_ef as g

L = 11 / 30  # 11 frames at 30 fps, so the loop closes exactly


def charge():
    a = g.Anim('charge', L, loop=True)
    ph = lambda t: 2 * math.pi * t / L
    pos = lambda x: max(0.0, x)
    c, s = math.cos, math.sin

    # hips: a bounce on every footfall, pitching, yawing and rolling with the stride
    a.add('Root', y=lambda t: -1.8 - 1.9 * c(2 * ph(t) - 0.6),
          z=lambda t: 0.5 * c(2 * ph(t) - 1.0),
          rx=lambda t: -0.1 + 0.07 * c(2 * ph(t)),
          ry=lambda t: 0.15 * c(ph(t)),
          rz=lambda t: 0.08 * s(ph(t)))
    # legs: long strides, knees lifted high, hooves flicked back, a little splay
    a.add('Thigh_R', rx=lambda t: 0.3 + 1.0 * c(ph(t)), rz=0.06)
    a.add('Thigh_L', rx=lambda t: 0.3 - 1.0 * c(ph(t)), rz=-0.06)
    a.add('Shin_R', rx=lambda t: -0.4 - 1.35 * pos(-s(ph(t))) ** 1.1)
    a.add('Shin_L', rx=lambda t: -0.4 - 1.35 * pos(s(ph(t))) ** 1.1)
    a.add('Hoof_R', rx=lambda t: 0.25 + 0.65 * pos(-s(ph(t))) - 0.25 * pos(s(ph(t))))
    a.add('Hoof_L', rx=lambda t: 0.25 + 0.65 * pos(s(ph(t))) - 0.25 * pos(-s(ph(t))))
    # spine and chest: bent far forward, rolling and twisting against the hips
    a.add('Spine', rx=lambda t: -0.45 + 0.08 * c(2 * ph(t) - 1.0),
          ry=lambda t: -0.14 * c(ph(t)), rz=lambda t: -0.06 * s(ph(t)))
    a.add('Chest', rx=lambda t: -0.22 + 0.07 * c(2 * ph(t) - 1.3),
          ry=lambda t: -0.18 * c(ph(t) - 0.4), rz=lambda t: 0.04 * s(ph(t) - 0.3))
    # head: lowered, horns first, nodding with every step
    a.add('Neck', rx=lambda t: -0.12 + 0.08 * c(2 * ph(t) + 0.3), ry=lambda t: 0.1 * c(ph(t)))
    a.add('Head', rx=lambda t: -0.45 + 0.1 * c(2 * ph(t) + 0.8), ry=lambda t: 0.08 * c(ph(t)),
          rz=lambda t: 0.05 * s(ph(t)))
    # free arm pumps, axe arm braced behind with the axe swaying
    a.add('Shoulder_L', rx=lambda t: 0.35 + 0.9 * c(ph(t) - 0.25), rz=lambda t: -0.2 - 0.05 * s(ph(t)))
    a.add('Elbow_L', rx=lambda t: 0.9 + 0.4 * c(ph(t)))
    a.add('Shoulder_R', rx=lambda t: -0.55 + 0.08 * c(ph(t) - 0.3), rz=0.25)
    a.add('Elbow_R', rx=lambda t: 0.4 + 0.04 * c(2 * ph(t) - 0.5))
    a.add('Tool_R', rx=lambda t: 1.9 + 0.07 * c(ph(t) - 0.8), rz=lambda t: -0.2 + 0.04 * s(ph(t) - 0.4))
    a.add('Axe', ry=lambda t: -0.6 + 0.08 * s(ph(t)))
    g.m_common(a)
    return a


if __name__ == '__main__':
    g.write_anim(g.MINO, charge(), g.ROOT + 'animations/labyrinth_minotaur/charge.json')
    print('charge animation rewritten (%.2f s cycle)' % L)
