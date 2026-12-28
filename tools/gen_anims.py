"""Our own casting motions for the player (read by playerAnimator, played by Iron's Spells)."""
import json, os

D = 'src/main/resources/assets/arcane_additions/player_animation/'
os.makedirs(D, exist_ok=True)


def track(keys):
    return {('%.3f' % t): {'vector': v, 'easing': 'easeInOutSine'} for t, v in keys}


def anim(length, rot, pos=None):
    bones = {}
    for b, keys in rot.items():
        bones.setdefault(b, {})['rotation'] = track(keys)
    for b, keys in (pos or {}).items():
        bones.setdefault(b, {})['position'] = track(keys)
    return {'animation_length': length, 'bones': bones}


Z = [0, 0, 0]


def rasengan(c):
    """Right hand low at the side, the left hand shaping the ball over it, then the whole body drives it forward."""
    mid = [(c * k / 4, k) for k in range(1, 4)]
    hit = c + 0.15
    return anim(hit + 0.55, {
        'right_arm': [(0, Z), (0.15, [-35, 25, 10])] + [(t, [-35 + (k % 2) * 4, 25, 10]) for t, k in mid if t > 0.15] + [(c, [20, 30, 15]), (hit, [-92, 0, 0]), (hit + 0.3, [-92, 0, 0]), (hit + 0.55, Z)],
        'left_arm': [(0, Z), (0.15, [-55, 50, 0])] + [(t, [-55 + (k % 2) * 14, 50 - (k % 2) * 10, 0]) for t, k in mid if t > 0.15] + [(c, [-30, 30, 0]), (hit, [35, -10, -20]), (hit + 0.55, Z)],
        'torso': [(0, Z), (0.15, [8, 28, 0]), (c, [12, 35, 0]), (hit, [18, -28, 0]), (hit + 0.3, [18, -28, 0]), (hit + 0.55, Z)],
        'head': [(0, Z), (0.15, [6, -20, 0]), (c, [6, -25, 0]), (hit, [-8, 15, 0]), (hit + 0.55, Z)],
        'right_leg': [(0, Z), (0.15, [18, 0, 6]), (c, [18, 0, 6]), (hit, [32, 0, 4]), (hit + 0.55, Z)],
        'left_leg': [(0, Z), (0.15, [-20, 0, -6]), (c, [-20, 0, -6]), (hit, [-38, 0, -4]), (hit + 0.55, Z)],
    }, {
        'body': [(0, Z), (0.15, [0, -1.5, 0]), (c, [0, -2, 0]), (hit, [0, -1, 0]), (hit + 0.55, Z)],
    })


def chidori(c):
    """Crouched, right hand toward the ground and the left gripping the wrist, then a low run and a thrust."""
    shake = [(0.2 + i * 0.08, [-12 + (i % 2) * 6, -18, 0]) for i in range(int(max(0, c - 0.3) / 0.08))]
    hit = c + 0.12
    return anim(hit + 0.55, {
        'right_arm': [(0, Z), (0.18, [-12, -18, 0])] + shake + [(c, [30, -8, 8]), (hit, [-96, -4, 0]), (hit + 0.3, [-96, -4, 0]), (hit + 0.55, Z)],
        'left_arm': [(0, Z), (0.18, [-48, 48, 0]), (c, [-42, 48, 0]), (hit, [42, 0, -16]), (hit + 0.55, Z)],
        'torso': [(0, Z), (0.18, [30, -8, 0]), (c, [34, 12, 0]), (hit, [24, -22, 0]), (hit + 0.3, [24, -22, 0]), (hit + 0.55, Z)],
        'head': [(0, Z), (0.18, [-24, 6, 0]), (hit, [-18, 10, 0]), (hit + 0.55, Z)],
        'right_leg': [(0, Z), (0.18, [28, 0, 8]), (c, [28, 0, 8]), (hit, [42, 0, 4]), (hit + 0.55, Z)],
        'left_leg': [(0, Z), (0.18, [-34, 0, -8]), (c, [-34, 0, -8]), (hit, [-46, 0, -4]), (hit + 0.55, Z)],
    }, {
        'body': [(0, Z), (0.18, [0, -3, 0]), (c, [0, -3.5, 0]), (hit, [0, -1.5, 0]), (hit + 0.55, Z)],
    })


def shuriken(c):
    """The right arm raised straight overhead holding it, leaning back, then a big overarm throw."""
    a, b = c - 0.18, c + 0.14
    hum = [(0.3 + i * 0.1, [-178 + (i % 2) * 5, 4, 0]) for i in range(int(max(0, a - 0.35) / 0.1))]
    return anim(b + 0.55, {
        'right_arm': [(0, Z), (0.22, [-175, 6, 0])] + hum + [(a, [-180, 4, 0]), (c, [-225, 12, 0]), (b, [-55, -12, 0]), (b + 0.25, [-20, -18, 0]), (b + 0.55, Z)],
        'left_arm': [(0, Z), (0.22, [-30, 10, -35]), (a, [-40, 10, -40]), (c, [-85, 12, -10]), (b, [30, 0, -25]), (b + 0.55, Z)],
        'torso': [(0, Z), (0.22, [-6, 6, 0]), (c, [-16, 30, 0]), (b, [26, -30, 0]), (b + 0.25, [28, -30, 0]), (b + 0.55, Z)],
        'head': [(0, Z), (0.22, [-10, 0, 0]), (c, [-6, -20, 0]), (b, [-14, 18, 0]), (b + 0.55, Z)],
        'right_leg': [(0, Z), (0.22, [12, 0, 8]), (c, [24, 0, 8]), (b, [34, 0, 4]), (b + 0.55, Z)],
        'left_leg': [(0, Z), (0.22, [-14, 0, -8]), (c, [-18, 0, -8]), (b, [-36, 0, -4]), (b + 0.55, Z)],
    }, {
        'body': [(0, Z), (0.22, [0, -0.5, 0]), (b, [0, -2, 0]), (b + 0.55, Z)],
    })


ANIMS = {}
for ticks in (8, 10, 14):
    ANIMS['rasengan_%d' % ticks] = rasengan(ticks / 20)
for ticks in (12, 16):
    ANIMS['chidori_%d' % ticks] = chidori(ticks / 20)
for ticks in (14, 24, 30):
    ANIMS['shuriken_%d' % ticks] = shuriken(ticks / 20)

with open(D + 'jutsu.json', 'w') as f:
    json.dump({'format_version': '1.8.0', 'geckolib_format_version': 2, 'animations': ANIMS}, f)
