"""Generates the two player transformation models (Golem Form, Witch Form): a JSON part tree that the Java side
turns into a HumanoidModel, plus a 4x painted texture and a full-bright glow texture for each.
Same cube/texture machinery as the Minotaur (tools/gen_mobs.py). Run from the repo root."""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_mobs import Cube, Model, hsh, cl, mulc, mixc, only, combine, px, rnd, ROOT

# Coordinates below are Bedrock style (y up, feet at y=0, x- is the player's right, front is z-), in model pixels.
# A normal player is 32 px tall. The export converts to the vanilla model space (y down, feet at y=24).


def B(name, pivot, parent='', rot=None):
    return {'name': name, 'pivot': list(pivot), 'parent': parent, 'rot': list(rot or (0, 0, 0))}


# ---------------------------------------------------------------------------------------------------------------
# painters (all return (face, i, j, fw, fh) -> colour or None)
# ---------------------------------------------------------------------------------------------------------------
def speck(color, p, seed=1, faces='NSEWUD'):
    return lambda f, i, j, fw, fh: color if f in faces and hsh(i * 5 + ord(f) * 31, j * 3, seed) < p else None


def moss(c1, c2, depth=2.0, seed=3):
    def fn(f, i, j, fw, fh):
        if f == 'D':
            return None
        if f == 'U':
            return c1 if hsh(i, j, seed) < 0.75 else c2
        lim = depth * hsh(i * 3 + ord(f), 5, seed) * 1.6 + 0.4
        if j < lim:
            return c1 if hsh(i, j, seed + 1) < 0.6 else c2
        return None
    return fn


def hstripes(color, period, thick, faces='NSEW', off=0):
    return lambda f, i, j, fw, fh: color if f in faces and (j + off) % period < thick else None


def border(color, faces='NSEW', w=1):
    return lambda f, i, j, fw, fh: color if f in faces and (i < w or j < w or i >= fw - w or j >= fh - w) else None


def edge(color, where='bottom', faces='NSEW'):
    if where == 'bottom':
        return lambda f, i, j, fw, fh: color if f in faces and j == fh - 1 else None
    return lambda f, i, j, fw, fh: color if f in faces and j == 0 else None


def studs(color, step=3, faces='NSEW'):
    return lambda f, i, j, fw, fh: color if f in faces and i % step == 1 and j % step == 1 else None


GL = [{(1, 0), (1, 1), (1, 2), (1, 3), (2, 1)}, {(0, 1), (1, 1), (2, 1), (1, 2), (1, 3), (2, 3)},
      {(0, 0), (1, 1), (2, 2), (2, 0), (0, 2), (1, 3)}, {(1, 0), (2, 0), (1, 1), (1, 2), (2, 2), (1, 3)},
      {(0, 1), (1, 0), (2, 1), (1, 2), (1, 3)}, {(0, 0), (1, 0), (2, 0), (1, 1), (1, 2), (0, 3), (2, 3)}]


def glyphs(color, seed=1, faces='NSEW', density=0.55, cell=4):
    def fn(f, i, j, fw, fh):
        if f not in faces:
            return None
        ci, cj = i // cell, j // cell
        if (ci + 1) * cell > fw or (cj + 1) * cell > fh:
            return None
        if hsh(ci * 7 + ord(f), cj * 11, seed) > density:
            return None
        g = GL[int(hsh(ci, cj * 3 + ord(f), seed + 5) * len(GL))]
        return color if (i % cell, j % cell) in g else None
    return fn


def cracks(color, seed=1, faces='NSEW', n=2, p=0.8):
    def fn(f, i, j, fw, fh):
        if f not in faces:
            return None
        for k in range(n):
            if hsh(k, ord(f), seed + 2) > p:
                continue
            x = int(hsh(k, ord(f), seed) * fw)
            for jj in range(j + 1):
                x += int(hsh(jj, k + ord(f), seed + 1) * 3) - 1
            if i == x and j > 0:
                return color
        return None
    return fn


def solid(color, faces='NSEWUD'):
    return lambda f, i, j, fw, fh: color if f in faces else None


def gpix(face, pixels, color):
    s = set(pixels)
    return lambda f, i, j, fw, fh: color if f == face and (i, j) in s else None


def rounded(bone, o, s, base, noise, detail=None, glow=None, grad=0.0, c=1):
    """Rounded block (see gen_mobs.rnd); the detail/glow painter is applied to every face of every slice."""
    return rnd(bone, o, s, base, noise, ns=detail, ew=detail, glow_ns=glow, glow_ew=glow, grad=grad, c=c)


# ---------------------------------------------------------------------------------------------------------------
# GOLEM
# ---------------------------------------------------------------------------------------------------------------
STONE = (118, 122, 114)
STONE_D = (86, 90, 88)
STONE_L = (146, 150, 138)
ROCK = (62, 66, 68)
MOSS = (72, 116, 54)
MOSS2 = (102, 144, 62)
VINE = (46, 92, 42)
CYAN = (96, 232, 255)
CYAN2 = (200, 250, 255)
AMBER = (255, 178, 54)
METAL = (92, 98, 110)
METAL_D = (62, 66, 78)
RIVET = (160, 166, 180)


def golem():
    bones = [B('head', (0, 28, 0)), B('hat', (0, 28, 0)), B('body', (0, 13, 0)),
             B('right_arm', (-10.5, 27, 0)), B('left_arm', (10.5, 27, 0)),
             B('right_leg', (-4.5, 13, 0)), B('left_leg', (4.5, 13, 0))]
    cubes = []
    add = cubes.append

    # ---- legs -------------------------------------------------------------------------------------------------
    for sd, bone in ((-1, 'right_leg'), (1, 'left_leg')):
        cx = sd * 4.5
        s2 = 3 if sd < 0 else 11
        cubes += rounded(bone, (cx - 3.5, 7, -3.5), (7, 7, 7), STONE, 0.10,
                         combine(cracks(ROCK, 2 + s2), speck(STONE_D, 0.08, 3)), grad=0.12)
        add(Cube(bone, (cx - 3, 13, -3), (6, 2, 6), STONE_D, 0.08, moss(MOSS, MOSS2, 1.0, 4 + s2)))      # hip cap
        add(Cube(bone, (cx - 3, 5.5, -4.8), (6, 3, 2), STONE_L, 0.08,
                 combine(border(STONE_D), gpix('N', [(2, 1), (3, 1)], AMBER)),
                 gpix('N', [(2, 1), (3, 1)], AMBER)))                                                      # knee plate
        add(Cube(bone, (cx - 3, 2.5, -3), (6, 4, 6), STONE_D, 0.09, combine(cracks(ROCK, 5 + s2), speck(STONE, 0.1, 6))))
        add(Cube(bone, (cx - 3.5, 3, -3.5), (7, 2, 7), METAL, 0.05, studs(RIVET)))                         # greave band
        add(Cube(bone, (cx - 3.5, 0, -5), (7, 3, 8), STONE_L, 0.09, combine(moss(MOSS, MOSS2, 1.0, 8 + s2),
                                                                           speck(STONE_D, 0.08, 2))))      # foot
        for k in range(3):                                                                                # toes
            add(Cube(bone, (cx - 3.5 + k * 2.4, 0, -6.6), (2, 2, 2), STONE, 0.08, speck(STONE_D, 0.15, 7 + k)))
        add(Cube(bone, (cx - 3.5, 0, 3), (7, 2, 1), STONE_D, 0.08))                                       # heel
        add(Cube(bone, (cx + sd * 1.0 - 0.5, 4, 2.9), (1, 7, 1), VINE, 0.05))                              # vine down the back of the leg
        add(Cube(bone, (cx + sd * 1.0 - 1.5, 3, 3.1), (2, 1, 1), MOSS2, 0.05))

    # ---- hips and belly -------------------------------------------------------------------------------------------
    add(Cube('body', (-6, 12, -3.5), (12, 3, 7), ROCK, 0.08, cracks(STONE_D, 12)))
    add(Cube('body', (-6.5, 14, -4), (13, 2, 8), METAL, 0.05, studs(RIVET)))                                # belt
    add(Cube('body', (-1.5, 13.5, -4.9), (3, 3, 1), STONE_L, 0.05, None, solid(AMBER, 'N')))               # belt gem
    for k, (xx, h) in enumerate(((-5.5, 5), (-3, 4), (2, 4), (4.5, 5))):                                   # stone tassets
        add(Cube('body', (xx, 14 - h - 1, -4.6), (2, h, 1), STONE_D, 0.08, glyphs(AMBER, 20 + k, 'N', 0.9),
                 glyphs(AMBER, 20 + k, 'N', 0.9)))
    add(Cube('body', (-5.5, 16, -3.5), (11, 3, 7), STONE_D, 0.09, combine(cracks(ROCK, 13), speck(STONE, 0.1, 14))))
    add(Cube('body', (-5, 19, -3.4), (10, 2, 7), STONE, 0.09, hstripes(ROCK, 2, 1, 'N')))                    # ribs
    add(Cube('body', (-4, 15, -4.3), (8, 3, 1), STONE_L, 0.07, combine(border(STONE_D), glyphs(CYAN, 4)),
             glyphs(CYAN, 4)))                                                                              # belly runes

    # ---- chest ----------------------------------------------------------------------------------------------------
    cubes += rounded('body', (-8, 21, -4.5), (16, 6, 9), STONE, 0.10,
                     combine(moss(MOSS, MOSS2, 1.2, 15), cracks(ROCK, 16, n=3), speck(STONE_D, 0.07, 17)), grad=0.1, c=2)
    add(Cube('body', (-6, 21.5, -5.6), (12, 5, 1), STONE_L, 0.07, combine(border(STONE_D), speck(STONE, 0.1, 18))))  # chest plate
    add(Cube('body', (-2, 22, -6.6), (4, 4, 1), STONE_D, 0.04, None,
             lambda f, i, j, fw, fh: (AMBER if f == 'N' and 1 <= i <= 2 and 1 <= j <= 2 else CYAN) if f in 'NEWUD' else None))
    add(Cube('body', (-2.6, 21.6, -6.2), (5, 1, 1), METAL, 0.04, None))                                        # gem frame
    add(Cube('body', (-2.6, 26, -6.2), (5, 1, 1), METAL, 0.04, None))
    add(Cube('body', (-3, 27, -3.5), (6, 2, 7), STONE_D, 0.09, moss(MOSS, MOSS2, 1.0, 19)))
    for k, xx in enumerate((-5.5, -3.8, 3.4, 5.1)):                                                           # hanging vines
        add(Cube('body', (xx, 17 + (k % 2) * 2, -5.7), (1, 7 - (k % 2) * 2, 1), VINE, 0.05, speck(MOSS2, 0.2, 21)))
    add(Cube('body', (-7, 23, 1.5), (14, 5, 4), STONE_D, 0.10, combine(moss(MOSS, MOSS2, 1.5, 22), glyphs(CYAN, 23, 'S', 0.5)),
             glyphs(CYAN, 23, 'S', 0.5)))                                                                   # back hump
    for k, xx in enumerate((-5, -1, 3)):                                                                     # back spikes
        add(Cube('body', (xx, 28, 2.2), (2, 3, 2), STONE, 0.08, moss(MOSS, MOSS2, 1.0, 24 + k)))
        add(Cube('body', (xx + 0.5, 30.5, 2.7), (1, 2, 1), STONE_L, 0.06))
    add(Cube('body', (-4.5, 28, -3), (9, 2, 6), ROCK, 0.08))                                                 # neck base

    # ---- arms -------------------------------------------------------------------------------------------------------
    for sd, bone in ((-1, 'right_arm'), (1, 'left_arm')):
        ax = sd * 10.5
        s2 = 30 if sd < 0 else 40
        add(Cube(bone, (ax - 5, 24.5, -4.5), (10, 4, 9), STONE_L, 0.10, combine(moss(MOSS, MOSS2, 1.5, 31 + s2),
                                                                              cracks(ROCK, 32 + s2)), None, 0.0, 0.1))    # shoulder boulder
        add(Cube(bone, (ax - 4, 28.5, -3.5), (8, 2, 7), STONE, 0.10, moss(MOSS, MOSS2, 2.0, 33 + s2)))
        add(Cube(bone, (ax - 2.5, 30.5, -2), (4, 3, 4), STONE_D, 0.09, moss(MOSS, MOSS2, 2.0, 34 + s2)))
        add(Cube(bone, (ax - 1.5, 33.5, -1), (2, 2, 2), STONE_L, 0.07))
        add(Cube(bone, (ax + sd * 3.2 - 1, 27.5, -1.5), (2, 3, 3), STONE_D, 0.08, speck(STONE, 0.1, 35)))    # side chunk
        cubes += rounded(bone, (ax - 3.5, 18, -3.5), (7, 7, 7), STONE, 0.10,
                         combine(cracks(ROCK, 36 + s2), speck(STONE_D, 0.09, 37)), grad=0.12)                # upper arm
        add(Cube(bone, (ax - 4, 16.5, -4), (8, 2, 8), METAL, 0.05, studs(RIVET)))                            # elbow ring
        add(Cube(bone, (ax - 4.5, 12, -2), (1, 4, 4), STONE_D, 0.08))                                          # elbow stones
        add(Cube(bone, (ax + 3.5, 12, -2), (1, 4, 4), STONE_D, 0.08))
        add(Cube(bone, (ax - 3.5, 9, -3.5), (7, 8, 7), STONE_D, 0.09, combine(cracks(ROCK, 38 + s2), speck(STONE, 0.1, 39))))
        add(Cube(bone, (ax - 4.5, 8.5, -4.5), (9, 4, 9), METAL, 0.05, combine(border(METAL_D), studs(RIVET, 3))))  # gauntlet
        add(Cube(bone, (ax - 3.5, 4.5, -3.5), (7, 4, 7), STONE_L, 0.09, combine(moss(MOSS, MOSS2, 0.8, 41 + s2),
                                                                              speck(STONE_D, 0.1, 42))))        # back of the hand
        for k in range(4):                                                                                   # knuckles and fingers
            fx = ax - 3.5 + k * 1.75
            add(Cube(bone, (fx, 3.5, -4.6), (2, 2, 2), STONE, 0.08))
            add(Cube(bone, (fx + 0.1, 1.2, -4.0 + (k % 2) * 0.4), (1, 3, 1), STONE_D, 0.07))
        add(Cube(bone, (ax - sd * 3.6 - 0.5, 4, -1.5), (1, 3, 3), STONE_D, 0.07))                          # thumb
        add(Cube(bone, (ax - 3.5, 5.5, 3.5), (7, 3, 1), STONE_D, 0.08, glyphs(CYAN, 43 + s2, 'S', 0.6),
                 glyphs(CYAN, 43 + s2, 'S', 0.6)))
        add(Cube(bone, (ax - 3, 12.5, 3.5), (6, 4, 1), STONE_D, 0.08, glyphs(AMBER, 44 + s2, 'S', 0.7),
                 glyphs(AMBER, 44 + s2, 'S', 0.7)))
        add(Cube(bone, (ax - 0.5, 9, -4.0), (1, 6, 1), VINE, 0.05))                                          # vine around the arm

    # ---- head ---------------------------------------------------------------------------------------------------------
    eyes = {(1, 3), (2, 3), (1, 4), (2, 4), (6, 3), (7, 3), (6, 4), (7, 4)}
    head_glow = lambda f, i, j, fw, fh: (CYAN2 if (i, j) in ((2, 3), (6, 3)) else CYAN) if f == 'N' and (i, j) in eyes else None
    head_det = combine(only('N', lambda i, j: j == 2 and i not in (0, 8), ROCK),
                       only('N', lambda i, j: j == 5 and 3 <= i <= 5, STONE_D),
                       only('N', lambda i, j: j == 7 and i in (2, 4, 6), ROCK),
                       only('N', lambda i, j: (i, j) in {(0, 3), (0, 4), (8, 3), (8, 4), (3, 3), (3, 4), (5, 3), (5, 4)}, ROCK),
                       moss(MOSS, MOSS2, 0.6, 50), cracks(ROCK, 51, 'NSEW', 1, 0.5))
    add(Cube('head', (-4.5, 28, -5), (9, 8, 9), STONE_L, 0.10, head_det, head_glow))
    add(Cube('head', (-5.5, 33, -6.4), (11, 2, 3), STONE_D, 0.09, speck(ROCK, 0.1, 52)))                      # brow ridge
    add(Cube('head', (-1.5, 29.5, -6.5), (3, 3, 2), STONE, 0.08))                                              # nose
    add(Cube('head', (-3.5, 26.5, -5.5), (7, 2, 8), ROCK, 0.08, hstripes(STONE_D, 2, 1, 'N')))               # jaw
    add(Cube('head', (-5.5, 29, -3.5), (1, 4, 5), STONE_D, 0.08))                                              # cheek stones
    add(Cube('head', (4.5, 29, -3.5), (1, 4, 5), STONE_D, 0.08))
    add(Cube('head', (-4, 36, -4), (8, 2, 8), MOSS, 0.10, moss(MOSS, MOSS2, 3.0, 53)))                        # moss cap
    for k, (xx, zz, h) in enumerate(((-3, -2, 3), (1, 0, 4), (-1, 2, 3), (2, -3, 2), (-4, 1, 2))):
        add(Cube('head', (xx, 37.5, zz), (2, h, 2), MOSS2 if k % 2 else MOSS, 0.08, speck(VINE, 0.2, 54 + k)))
    add(Cube('head', (-4.5, 31, 3.5), (9, 4, 2), STONE_D, 0.09, glyphs(CYAN, 55, 'S', 0.7), glyphs(CYAN, 55, 'S', 0.7)))  # back of head

    return Model('form_golem', bones, cubes, [256, 512])


# ---------------------------------------------------------------------------------------------------------------
# WITCH
# ---------------------------------------------------------------------------------------------------------------
ROBE = (92, 54, 124)
ROBE2 = (62, 34, 86)
ROBE_L = (124, 78, 156)
HAT = (72, 44, 104)
HAT_P = (118, 92, 150)
TRIM = (206, 164, 66)
VOID = (14, 10, 22)
LEATHER = (84, 56, 38)
LEATHER_D = (54, 36, 26)
GLASS_G = (110, 255, 140)
GLASS_P = (255, 110, 190)
GLASS_B = (110, 190, 255)
SOCK = (40, 30, 56)
GLOVE = (36, 26, 48)
WOOD = (96, 68, 46)
WOOD_D = (66, 46, 32)
ORB = (255, 120, 220)
RED = (225, 60, 70)
CREAM = (250, 245, 235)


def witch():
    bones = [B('head', (0, 24, 0)), B('hat', (0, 24, 0)), B('body', (0, 12, 0)),
             B('right_arm', (-5, 22, 0)), B('left_arm', (5, 22, 0)),
             B('right_leg', (-2, 12, 0)), B('left_leg', (2, 12, 0)),
             B('tip1', (0, 42, 0), 'hat', (0.32, 0, 0.26)),
             B('tip2', (0, 45, 0), 'tip1', (0.42, 0, 0.30)),
             B('tip3', (0, 48, 0), 'tip2', (0.5, 0, 0.34))]
    cubes = []
    add = cubes.append

    # ---- legs and boots -------------------------------------------------------------------------------------------
    for sd, bone in ((-1, 'right_leg'), (1, 'left_leg')):
        cx = sd * 2
        add(Cube(bone, (cx - 2, 6, -2), (4, 6, 4), SOCK, 0.05, hstripes(ROBE2, 4, 2, 'NSEW')))               # striped stockings
        add(Cube(bone, (cx - 2.5, 4.5, -2.5), (5, 2, 5), LEATHER, 0.06, border(LEATHER_D)))                    # boot cuff
        add(Cube(bone, (cx - 2.5, 0.5, -2.5), (5, 4, 5), LEATHER, 0.07, speck(LEATHER_D, 0.12, 60), None, 0.0, 0.08))
        add(Cube(bone, (cx - 2.5, 0, -4.2), (5, 2, 2), LEATHER_D, 0.07))                                      # boot toe
        add(Cube(bone, (cx - 2, 0.8, -5.4), (4, 2, 1), LEATHER, 0.07))
        add(Cube(bone, (cx - 1.5, 2, -6.4), (3, 2, 1), LEATHER, 0.07))                                        # curled tip
        add(Cube(bone, (cx - 1, 1.5, -2.9), (2, 2, 1), TRIM, 0.03))                                            # buckle
        add(Cube(bone, (cx - 2.5, 0, 1.8), (5, 1, 1), LEATHER_D, 0.06))                                       # heel

    # ---- robe -----------------------------------------------------------------------------------------------------
    add(Cube('body', (-4, 14, -2.5), (8, 9, 5), ROBE, 0.09, combine(only('N', lambda i, j: i in (3, 4), ROBE2),
                                                                     speck(ROBE_L, 0.07, 61)), None, 0.0, 0.08))   # torso
    add(Cube('body', (-4.5, 21, -3), (9, 2, 6), ROBE_L, 0.07, edge(TRIM, 'top')))                                    # collar
    add(Cube('body', (-5.5, 22.5, -3.5), (11, 2, 7), ROBE2, 0.08, border(ROBE)))                               # mantle
    add(Cube('body', (-5, 11, -3), (10, 4, 6), ROBE, 0.09, speck(ROBE2, 0.1, 62)))                              # hips
    # tattered hem: strips of different lengths all around
    heights = (4, 6, 5, 7, 4, 6, 5, 7)
    for k in range(4):
        add(Cube('body', (-5 + k * 2.5, 8.5 - heights[k] / 2.0, -4), (3, heights[k] + 1, 1), ROBE if k % 2 == 0 else ROBE2,
                 0.09, edge(TRIM)))
    for k in range(4):
        add(Cube('body', (-5 + k * 2.5, 8.5 - heights[k + 4] / 2.0, 3), (3, heights[k + 4] + 1, 1), ROBE2 if k % 2 == 0 else ROBE,
                 0.09))
    for sx, hh, zz in ((-6, 5, -2), (-6, 3, 1), (5, 6, -2), (5, 4, 1)):
        add(Cube('body', (sx, 8.5 - hh / 2.0, zz), (1, hh + 1, 2), ROBE2, 0.09))
    add(Cube('body', (-4.5, 11.5, -3.6), (9, 2, 1), ROBE_L, 0.06, edge(TRIM)))                                # sash
    # belt, buckle and charms
    add(Cube('body', (-4.5, 13, -3), (9, 2, 6), LEATHER, 0.06, studs(TRIM, 4)))
    add(Cube('body', (-1.5, 12.8, -3.7), (3, 3, 1), TRIM, 0.03, border(WOOD_D)))                                # buckle
    for k, (xx, col) in enumerate(((2.6, GLASS_G), (4.4, GLASS_P), (-0.4, GLASS_B))):                          # potion bottles
        zz = -3.9 if k < 2 else -3.7
        add(Cube('body', (xx, 9.2, zz), (2, 3, 2), col, 0.02, None, solid(col)))
        add(Cube('body', (xx + 0.5, 12.2, zz + 0.5), (1, 1, 1), WOOD, 0.04))                                    # cork
        add(Cube('body', (xx + 0.6, 11.2, zz + 0.6), (1, 1, 1), LEATHER_D, 0.04))                              # string
    add(Cube('body', (-5.6, 8.5, -2), (2, 4, 5), LEATHER, 0.07, border(LEATHER_D)))                            # satchel
    add(Cube('body', (-5.9, 11.5, -2.2), (2, 2, 5), LEATHER_D, 0.07, only('W', lambda i, j: i == 2, TRIM)))
    add(Cube('body', (-6.1, 9.5, -0.2), (1, 1, 1), TRIM, 0.03))
    add(Cube('body', (-3, 12, 3), (6, 2, 2), WOOD, 0.07, hstripes(WOOD_D, 2, 1, 'NS')))                         # rolled scroll on the back
    add(Cube('body', (-3.4, 12, 3.2), (1, 2, 2), TRIM, 0.03))
    add(Cube('body', (2.4, 12, 3.2), (1, 2, 2), TRIM, 0.03))
    add(Cube('body', (-4, 16, 2.5), (8, 5, 1), ROBE2, 0.09, glyphs(ORB, 63, 'S', 0.6), glyphs(ORB, 63, 'S', 0.6)))  # back rune cloth
    add(Cube('body', (3, 9, -3.9), (2, 2, 2), (232, 228, 214), 0.05,                                           # little skull charm
             only('N', lambda i, j: (i, j) in ((0, 1), (1, 1)), (40, 30, 40))))

    # ---- arms -------------------------------------------------------------------------------------------------------
    for sd, bone in ((-1, 'right_arm'), (1, 'left_arm')):
        ax = sd * 5
        s2 = 70 if sd < 0 else 80
        add(Cube(bone, (ax - 2.5, 20.5, -2.5), (5, 3, 5), ROBE2, 0.08, edge(TRIM)))                           # shoulder pad
        add(Cube(bone, (ax - 2, 14, -2), (4, 7, 4), ROBE, 0.08, speck(ROBE_L, 0.07, 64 + s2), None, 0.0, 0.1))    # sleeve
        add(Cube(bone, (ax - 3, 11, -3), (6, 3, 6), ROBE2, 0.08, combine(edge(TRIM), glyphs(ORB, 65 + s2, 'NSEW', 0.5)),
                 glyphs(ORB, 65 + s2, 'NSEW', 0.5)))                                                           # bell cuff
        add(Cube(bone, (ax - 3.5, 10, -3.5), (7, 1, 7), ROBE, 0.08))
        add(Cube(bone, (ax - 1.5, 8, -1.5), (3, 3, 3), GLOVE, 0.06))                                            # hand
        for k in range(3):
            add(Cube(bone, (ax - 1.5 + k, 6.5, -2.0), (1, 2, 1), GLOVE, 0.05))                                # fingers
        add(Cube(bone, (ax - 0.5 - sd * 2.0, 8.5, -0.5), (1, 2, 1), GLOVE, 0.05))                              # thumb
    # staff in the right hand: twisted wood, a claw of prongs and a glowing orb
    st = 'right_arm'
    add(Cube(st, (-6.6, -0.5, -2.2), (2, 28, 2), WOOD, 0.10, hstripes(WOOD_D, 3, 1, 'NSEW', 1)))
    for k, yy in enumerate((6, 12, 18, 23)):
        add(Cube(st, (-7.1 + (k % 2) * 0.5, yy, -2.7 + (k % 2) * 0.5), (3, 1, 3), WOOD_D, 0.08))
    add(Cube(st, (-7.2, 27.5, -2.8), (4, 1, 4), TRIM, 0.04))
    for k, (dx, dz) in enumerate(((-1, -1), (2, -1), (-1, 2), (2, 2))):
        add(Cube(st, (-6.6 + dx, 28.5, -2.2 + dz), (1, 4, 1), WOOD_D, 0.06))
    add(Cube(st, (-6.1, 29.2, -1.7), (1, 3, 1), ORB, 0.02, None, solid(ORB)))
    add(Cube(st, (-6.6, 29.5, -2.2), (2, 2, 2), ORB, 0.02, None, solid(ORB), 0.4))

    # ---- hooded head -------------------------------------------------------------------------------------------------
    add(Cube('head', (-3, 24, -3.5), (6, 6, 7), VOID, 0.02, None,
             lambda f, i, j, fw, fh: (ORB if (i, j) in ((1, 2), (1, 3), (4, 2), (4, 3)) else
                                      (mulc(ORB, 0.55) if (i, j) in ((2, 5), (3, 5)) else None)) if f == 'N' else None,
             0.0, 0.0, True))
    add(Cube('head', (-4.5, 23.5, -1), (9, 8, 5), ROBE, 0.10, speck(ROBE2, 0.1, 66), None, 0.0, 0.1))           # hood back
    add(Cube('head', (-5, 24, -4), (2, 7, 6), ROBE, 0.10, speck(ROBE2, 0.1, 67)))                              # hood sides
    add(Cube('head', (3, 24, -4), (2, 7, 6), ROBE, 0.10, speck(ROBE2, 0.1, 68)))
    add(Cube('head', (-4.5, 30, -4.5), (9, 2, 8), ROBE_L, 0.10, border(ROBE2)))                                # hood top
    add(Cube('head', (-4, 29.5, -5), (8, 1, 1), ROBE2, 0.08))                                                  # brow shadow rim
    add(Cube('head', (-3.5, 23.5, -4.4), (7, 1, 1), ROBE2, 0.08))                                              # chin rim
    add(Cube('head', (-3, 21.5, -1), (6, 2, 3), ROBE2, 0.08))                                                  # hood neck fall
    add(Cube('head', (-2.5, 25, 3.5), (1, 5, 1), ROBE2, 0.08))                                                 # ragged ends
    add(Cube('head', (1.5, 24, 3.5), (1, 6, 1), ROBE2, 0.08))
    add(Cube('head', (-0.5, 26, 3.5), (1, 4, 1), ROBE, 0.08))

    # ---- hat ----------------------------------------------------------------------------------------------------------
    add(Cube('hat', (-9, 32, -9), (18, 1, 18), HAT, 0.10, combine(border(ROBE2, 'UD', 1), speck(HAT_P, 0.05, 69))))
    add(Cube('hat', (-8, 33, -8), (16, 1, 16), HAT, 0.09, speck(ROBE2, 0.08, 70)))
    add(Cube('hat', (-5.5, 34, -5.5), (11, 3, 11), HAT, 0.10,
             combine(only('N', lambda i, j: 2 <= i <= 4 and 1 <= j <= 2, HAT_P), only('E', lambda i, j: 5 <= i <= 7 and j == 1, HAT_P),
                     speck(ROBE2, 0.07, 71))))
    add(Cube('hat', (-5.9, 34.5, -5.9), (12, 1, 12), ROBE2, 0.07))                                              # band
    add(Cube('hat', (-2, 34, -6.3), (4, 2, 1), TRIM, 0.03, border(WOOD_D)))                                    # buckle
    add(Cube('hat', (-4.5, 37, -4.5), (9, 3, 9), HAT, 0.10,
             combine(only('N', lambda i, j: 5 <= i <= 7 and 0 <= j <= 1, HAT_P), speck(ROBE2, 0.07, 72))))
    add(Cube('hat', (-3.5, 40, -3.5), (7, 2, 7), HAT, 0.10, speck(ROBE2, 0.07, 73)))
    add(Cube('hat', (-2.5, 42, -2.5), (5, 1, 5), HAT, 0.09))
    add(Cube('hat', (-6, 36.5, -5.7), (1, 1, 1), CREAM, 0.04))                                                 # mushrooms on the hat
    add(Cube('hat', (-6.5, 37.5, -6.0), (2, 1, 2), RED, 0.04, speck(CREAM, 0.2, 74)))
    add(Cube('hat', (4.2, 37, -1), (1, 1, 1), CREAM, 0.04))
    add(Cube('hat', (3.6, 38, -1.3), (2, 1, 2), RED, 0.04, speck(CREAM, 0.2, 75)))
    for k, (xx, yy, zz) in enumerate(((-5.9, 38.5, -2), (5.0, 35.5, 3), (-1, 41, -3.3), (2, 38.5, -4.8))):
        add(Cube('hat', (xx, yy, zz), (1, 1, 1), (255, 232, 130), 0.02, None, solid((255, 232, 130))))        # little stars
    for k in range(5):                                                                                          # frayed brim ends
        add(Cube('hat', (-9.4 + k * 4.4, 31, -9.4), (3, 1, 1), HAT, 0.08))
    # bent tip (three sections, each tilted a bit more)
    add(Cube('tip1', (-2, 42, -2), (4, 3, 4), HAT, 0.09, speck(ROBE2, 0.07, 76)))
    add(Cube('tip2', (-1.5, 45, -1.5), (3, 3, 3), HAT, 0.09, speck(ROBE2, 0.07, 77)))
    add(Cube('tip3', (-1, 48, -1), (2, 3, 2), HAT, 0.09))
    add(Cube('tip3', (-0.5, 51, -0.5), (1, 1, 1), HAT_P, 0.05))

    return Model('form_witch', bones, cubes, [256, 512])


# ---------------------------------------------------------------------------------------------------------------
def export(model, path):
    """Writes the part tree in vanilla model space: y down, feet at y=24, pivots relative to the parent part."""
    pv = {b['name']: (b['pivot'][0], 24 - b['pivot'][1], b['pivot'][2]) for b in model.bones}
    out = []
    for b in model.bones:
        par = b.get('parent') or ''
        p = pv[b['name']]
        pp = pv[par] if par else (0, 0, 0)
        cs = []
        for c in model.cubes:
            if c.bone != b['name']:
                continue
            w, h, d = c.s
            assert w == int(w) and h == int(h) and d == int(d), (b['name'], c.s)
            cs.append({'o': [round(c.o[0] - b['pivot'][0], 3), round(b['pivot'][1] - c.o[1] - h, 3), round(c.o[2] - b['pivot'][2], 3)],
                       's': [int(w), int(h), int(d)], 'uv': [c.u, c.v], 'g': c.inflate})
        out.append({'name': b['name'], 'parent': par, 'pos': [round(p[i] - pp[i], 3) for i in range(3)],
                    'rot': b['rot'], 'cubes': cs})
    with open(path, 'w') as f:
        json.dump({'tex': model.size, 'parts': out}, f, separators=(',', ':'))


def write_all():
    os.makedirs(ROOT + 'textures/entity', exist_ok=True)
    os.makedirs(ROOT + 'forms', exist_ok=True)
    for model in (golem(), witch()):
        model.pack()
        model.k = 4 if model.size <= 256 else 2
        tex, glow = model.textures()
        tex.save(ROOT + 'textures/entity/%s.png' % model.ident)
        glow.save(ROOT + 'textures/entity/%s_glow.png' % model.ident)
        export(model, ROOT + 'forms/%s.json' % model.ident)
        print(model.ident, 'cubes', len(model.cubes), 'layout', model.size, 'k', model.k)


if __name__ == '__main__':
    write_all()
