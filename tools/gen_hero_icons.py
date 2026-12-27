"""Icons of the hero style spells: element colour and a simple shape for what the spell does."""
from PIL import Image, ImageDraw
import math, os, zlib
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
COL = {'FIRE': (255, 120, 40), 'ICE': (140, 215, 255), 'ELEC': (255, 235, 80), 'WIND': (190, 235, 220), 'EARTH': (170, 120, 70), 'WATER': (70, 140, 255),
       'DARK': (130, 80, 190), 'LIGHT': (255, 245, 170), 'BLOOD': (210, 30, 50), 'POISON': (110, 210, 70), 'SONIC': (240, 150, 220), 'PLANT': (80, 200, 100),
       'MAGIC': (190, 110, 255), 'BODY': (235, 190, 120)}
SHAPE = {'bolt': 'BO', 'beam': 'BO', 'aoe': 'BU', 'cone': 'CO', 'near': 'AU', 'target': 'DB', 'self': 'SB', 'dash': 'DA', 'leap': 'DA', 'blink': 'DA',
         'fly': 'DA', 'wall': 'BA', 'heal': 'HE', 'healall': 'HE', 'allyfx': 'HE', 'invis': 'SB', 'double': 'SB', 'detect': 'AU'}
for line in open('tools/hero_table.txt', encoding='utf-8').readlines() + open('tools/naruto_table.txt', encoding='utf-8').readlines():
    if not line.strip() or line.startswith('#'):
        continue
    i, n, r, cd, desc, ops = line.strip().split('|')
    first = ops.split(';')
    e = 'BODY'
    t = 'SB'
    for o in first:
        nm = o.split(':')[0]
        if nm == 'particle':
            e = o.split(':')[1]
        elif nm in SHAPE:
            t = SHAPE[nm]
            break
    c = COL[e]
    bg = tuple(v // 6 for v in c)
    im = Image.new('RGBA', (64, 64), bg + (255,))
    g = ImageDraw.Draw(im)
    h = zlib.crc32(i.encode()) % 360
    a0 = math.radians(h)
    if t == 'BO':
        g.line([6, 52, 54, 14], fill=c, width=7); g.ellipse([44, 6, 62, 24], fill=(255, 255, 255), outline=c, width=3)
    elif t == 'BU':
        g.polygon([(32 + (28 if k % 2 == 0 else 13) * math.cos(a0 + math.pi * k / 8), 32 + (28 if k % 2 == 0 else 13) * math.sin(a0 + math.pi * k / 8)) for k in range(16)], fill=c)
    elif t == 'CO':
        g.polygon([(8, 32), (56, 8), (56, 56)], fill=c)
    elif t == 'SB':
        g.polygon([(32, 6), (52, 30), (40, 30), (40, 58), (24, 58), (24, 30), (12, 30)], fill=c)
    elif t == 'AU':
        for rr in (10, 18, 26):
            g.ellipse([32 - rr, 32 - rr, 32 + rr, 32 + rr], outline=c, width=3)
    elif t == 'DA':
        for k in range(3):
            g.polygon([(6 + k * 10, 12 + k * 14), (40 + k * 10, 32), (6 + k * 10, 52 - k * 14)], fill=c if k == 2 else tuple(v * 2 // 3 for v in c))
    elif t == 'DB':
        g.ellipse([14, 14, 50, 50], outline=c, width=5); g.line([20, 20, 44, 44], fill=c, width=5)
    elif t == 'HE':
        g.rectangle([26, 10, 38, 54], fill=c); g.rectangle([10, 26, 54, 38], fill=c)
    else:  # BA
        g.polygon([(10, 12), (54, 12), (54, 34), (32, 58), (10, 34)], fill=c)
    g.rectangle([0, 0, 63, 63], outline=c + (255,), width=3)
    if r in 'EL':
        g.rectangle([3, 3, 60, 60], outline=(255, 255, 255, 255), width=1)
    im.save(d + i + '.png')
