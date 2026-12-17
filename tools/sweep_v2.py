"""A cooler Epic Fight axe sweep for the Labyrinth Minotaur (replaces the two gen_ef.py writes: sweep and
sweep_double). Run after tools/gen_mobs.py from the repo root, like charge_v2.py.

Coil: the right foot steps back, the boss sinks deep and winds its whole upper body to the right with the flat axe far
behind, the left hand points at the target and the arm trembles with the strain. Release (hits at 0.85-1.2 s, ticks
17-24): a whip - the hips go first, then the spine, the chest, the shoulder and last the axe, with a lunge onto the left
foot. Follow-through: the body keeps turning and comes to a heavy stop. Enraged (sweep_double), the follow-through does
not stop: the swing carries the boss round in a full spinning slash (hits at 1.3-1.9 s, ticks 26-38) before it plants
its feet again.
"""
import math

import gen_ef as g


def sweep(enraged):
    L = 2.4
    a = g.Anim('sweep_double' if enraged else 'sweep', L)
    def bk(j, ch, *keys):
        a.add(j, **{ch: g.kb(j, ch, *keys)})
    lift, coil, go = 0.22, 0.62, 0.85
    hip, mid, hit, ft = 0.99, 1.06, 1.2, 1.32  # hips lead, the axe reaches the front at mid, the left at hit
    if not enraged:
        ry_root = [(0, 0), (lift, 0.06), (coil, -0.5), (go, -0.54), (hip, 0.42, 'in'), (hit, 0.5, 'out'),
                   (ft, 0.6, 'out'), (1.6, 0.55), (2.4, 0)]
        ry_spine = [(0, 0), (coil, -0.4), (go, -0.44), (hip, -0.1, 'in'), (mid, 0.3, 'in'), (ft, 0.45, 'out'),
                    (1.6, 0.4), (2.4, 0)]
        ry_chest = [(0, 0), (coil, -0.35), (go, -0.38), (mid, 0.0, 'in'), (hit, 0.3, 'out'), (ft, 0.38, 'out'),
                    (1.6, 0.32), (2.4, 0)]
        ry_sh = [(0, 0), (coil, -1.0), (go, -1.05), (mid, -0.5, 'in3'), (hit, 0.35, 'out'), (ft, 0.55, 'out'),
                 (1.6, 0.45), (2.4, 0)]
    else:
        tau = 2 * math.pi
        # the same release, then the turn never stops: one full spin, axe held out, then the brakes
        ry_root = [(0, 0), (lift, 0.06), (coil, -0.5), (go, -0.54), (hip, 0.42, 'in'), (hit, 0.5, 'out'),
                   (1.28, 0.7, 'out'), (1.6, 0.7 + tau * 0.45, 'in'), (1.9, 0.6 + tau, 'out'),
                   (2.0, 0.5 + tau, 'out'), (2.4, tau)]
        ry_spine = [(0, 0), (coil, -0.4), (go, -0.44), (hip, -0.1, 'in'), (mid, 0.3, 'in'), (hit, 0.4, 'out'),
                    (1.3, 0.3), (1.85, 0.35), (2.0, 0.4, 'out'), (2.4, 0)]
        ry_chest = [(0, 0), (coil, -0.35), (go, -0.38), (mid, 0.0, 'in'), (hit, 0.3, 'out'), (1.3, 0.2),
                    (1.85, 0.25), (2.0, 0.3, 'out'), (2.4, 0)]
        ry_sh = [(0, 0), (coil, -1.0), (go, -1.05), (mid, -0.5, 'in3'), (hit, 0.35, 'out'), (1.3, 0.1),
                 (1.85, 0.15), (2.0, 0.45, 'out'), (2.4, 0)]
    bk('Root', 'ry', *ry_root)
    bk('Spine', 'ry', *ry_spine)
    bk('Chest', 'ry', *ry_chest)
    bk('Shoulder_R', 'ry', *ry_sh)
    # the strained arm trembles while it waits
    a.add('Shoulder_R', ry=lambda t: 0.025 * math.sin(t * 75) * (1.0 if 0.5 < t < go else 0.0))
    a.add('Chest', rz=lambda t: 0.012 * math.sin(t * 60) * (1.0 if 0.5 < t < go else 0.0))
    end_arm = 2.0 if enraged else 1.6
    bk('Shoulder_R', 'rx', (0, None), (coil, 1.25), (go, 1.28), (mid, 1.45), (hit, 1.5), (end_arm, 1.35),
       (2.4, None))
    bk('Shoulder_R', 'rz', (0, None), (coil, 0.15), (mid, -0.05), (end_arm, 0.0), (2.4, None))
    # the elbow is loaded in the coil and snaps straight in the swing, so the axe reaches out
    bk('Elbow_R', 'rx', (0, None), (coil, 0.7), (go, 0.75), (mid, 0.02, 'out3'), (end_arm, 0.15), (2.4, None))
    bk('Tool_R', 'rx', (0, None), (coil, -3.1), (hit, -3.2), (end_arm, -3.05), (2.4, None))
    bk('Tool_R', 'rz', (0, None), (coil, 0.0), (end_arm + 0.15, 0.0), (2.4, None))
    bk('Axe', 'ry', (0, None), (0.5, 1.57), (end_arm + 0.15, 1.57), (2.4, None))  # flat, edge leading
    bk('Hand_R', 'rx', (0, None), (coil, 0.25), (mid, -0.15, 'out'), (end_arm, 0.0), (2.4, None))
    # the left hand aims at the target, then is flung back for balance as the axe comes round
    if not enraged:
        bk('Shoulder_L', 'rx', (0, None), (coil, 1.35), (go, 1.38), (hit, 0.35, 'out'), (1.6, 0.4), (2.4, None))
        bk('Shoulder_L', 'ry', (0, 0), (coil, 0.35), (go, 0.35), (hit, -0.45, 'out'), (1.6, -0.3), (2.4, 0))
        bk('Shoulder_L', 'rz', (0, None), (coil, -0.12), (go, -0.12), (hit, -1.0, 'out'), (1.6, -0.75),
           (2.4, None))
    else:
        bk('Shoulder_L', 'rx', (0, None), (coil, 1.35), (go, 1.38), (hit, 0.35, 'out'), (1.85, 0.3), (2.0, 0.45),
           (2.4, None))
        bk('Shoulder_L', 'ry', (0, 0), (coil, 0.35), (go, 0.35), (hit, -0.45, 'out'), (1.85, -0.4), (2.4, 0))
        bk('Shoulder_L', 'rz', (0, None), (coil, -0.12), (go, -0.12), (hit, -1.15, 'out'), (1.85, -1.2),
           (2.05, -0.7), (2.4, None))
    bk('Elbow_L', 'rx', (0, None), (coil, 0.08), (go, 0.08), (hit, 0.45), (2.4, None))
    # hips: rise a little, then sink deep with the weight back; the lunge drives them forward and down
    if not enraged:
        bk('Root', 'y', (0, None), (lift, 0.3), (coil, -2.7), (go, -2.8), (hit, -2.1, 'out'), (ft, -3.0),
           (1.6, -2.7), (2.4, None))
        bk('Root', 'z', (0, 0), (lift, 0.2), (coil, 1.0), (go, 1.05), (hit, -1.8, 'out'), (ft, -2.0),
           (1.7, -1.6), (2.4, 0))
        bk('Root', 'rz', (0, 0), (coil, 0.1), (go, 0.1), (hit, -0.12, 'out'), (1.6, -0.06), (2.4, 0))
    else:
        bk('Root', 'y', (0, None), (lift, 0.3), (coil, -2.7), (go, -2.8), (hit, -2.1, 'out'), (1.35, -3.1),
           (1.85, -3.1), (2.0, -3.5, 'out'), (2.15, -3.2), (2.4, None))
        bk('Root', 'z', (0, 0), (lift, 0.2), (coil, 1.0), (go, 1.05), (hit, -1.8, 'out'), (1.35, -0.6),
           (1.9, 0.0), (2.4, 0))
        bk('Root', 'rz', (0, 0), (coil, 0.1), (go, 0.1), (hit, -0.12, 'out'), (1.35, -0.16), (1.85, -0.16),
           (2.05, 0.05), (2.4, 0))
    # the body leans back in the coil and forward over the swing
    bk('Spine', 'rx', (0, None), (coil, 0.08), (go, 0.1), (hit, -0.22, 'out'), (end_arm, -0.15), (2.4, None))
    bk('Chest', 'rx', (0, None), (coil, 0.05), (hit, -0.12), (end_arm, -0.1), (2.4, None))
    # the head stays locked on the target until the last moment, then whips round with the swing
    bk('Head', 'ry', (0, 0), (coil, 0.8), (go, 0.82), (mid, 0.35, 'in'), (hit, -0.3, 'out'),
       (end_arm, -0.2), (2.4, 0))
    bk('Neck', 'rx', (0, None), (lift, -0.1), (coil, 0.3), (go, 0.32), (hit, 0.12), (2.4, None))
    bk('Head', 'rx', (0, None), (lift, -0.2), (coil, 0.05), (hit, -0.05), (2.4, None))
    # legs: the right foot steps back for the coil; the left knee drives forward into the lunge and the right
    # leg stretches out behind, pushing off
    bk('Thigh_R', 'rx', (0, None), (lift, 0.0), (coil, -0.5), (go, -0.52), (hit, -0.7, 'out'), (end_arm, -0.5),
       (2.4, None))
    bk('Shin_R', 'rx', (0, None), (coil, -0.55), (go, -0.58), (hit, -0.15, 'out'), (end_arm, -0.3), (2.4, None))
    bk('Hoof_R', 'rx', (0, None), (coil, 0.45), (hit, 0.65), (end_arm, 0.45), (2.4, None))
    bk('Thigh_L', 'rx', (0, None), (coil, 0.45), (go, 0.47), (hit, 0.85, 'out'), (end_arm, 0.7), (2.4, None))
    bk('Shin_L', 'rx', (0, None), (coil, -0.75), (go, -0.78), (hit, -1.05, 'out'), (end_arm, -0.9),
       (2.4, None))
    bk('Hoof_L', 'rx', (0, None), (coil, 0.25), (hit, 0.3), (end_arm, 0.25), (2.4, None))
    if enraged:  # in the spin the right leg swings out wide
        bk('Thigh_R', 'rz', (0, None), (hit, None), (1.5, 0.45), (1.85, 0.4), (2.05, None), (2.4, None))
        bk('Thigh_L', 'rz', (0, None), (hit, None), (1.5, -0.15), (2.05, None), (2.4, None))
    for j in ('Hoof_L', 'Thigh_L', 'Thigh_R', 'Shin_L', 'Shin_R', 'Hoof_R', 'Elbow_L', 'Hand_L', 'Hand_R',
              'Chest', 'Neck', 'Head', 'Spine', 'Root', 'Shoulder_L', 'Shoulder_R', 'Elbow_R', 'Tool_R'):
        for ch, v in g.M_BASE.get(j, {}).items():
            if (j, ch) not in a.tracks:
                a.add(j, **{ch: v})
    g.m_common(a)
    return a


if __name__ == '__main__':
    for en in (False, True):
        g.write_anim(g.MINO, sweep(en), g.ROOT + 'animations/labyrinth_minotaur/%s.json' % ('sweep_double' if en else 'sweep'))
    print('sweep animations rewritten')
