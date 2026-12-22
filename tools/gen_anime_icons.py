"""Spell icons of the ten anime style spells (our own simple drawings)."""
from PIL import Image, ImageDraw
import math, os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

def icon(name, bg, edge, draw):
    im = Image.new('RGBA', (64, 64), bg + (255,))
    g = ImageDraw.Draw(im)
    draw(g)
    g.rectangle([0, 0, 63, 63], outline=edge + (255,), width=3)
    im.save(d + name + '.png')

def star(g, r1, r2, n, fill):
    g.polygon([(32 + (r1 if i % 2 == 0 else r2) * math.cos(math.pi * i / n),
                32 + (r1 if i % 2 == 0 else r2) * math.sin(math.pi * i / n)) for i in range(2 * n)], fill=fill)

icon('blast', (40, 14, 6), (240, 130, 40), lambda g: (star(g, 27, 12, 9, (250, 120, 30)), star(g, 17, 8, 9, (255, 220, 90))))
icon('half_hot_cold', (20, 20, 34), (200, 200, 220), lambda g: (
    g.pieslice([10, 10, 54, 54], 90, 270, fill=(140, 210, 250)), g.pieslice([10, 10, 54, 54], 270, 90, fill=(240, 90, 40)),
    g.line([32, 8, 32, 56], fill=(245, 245, 200), width=2)))
icon('black_whip', (20, 48, 42), (80, 220, 170), lambda g: [g.arc([x, 8, x + 34, 56], a, a + 210, fill=(8, 8, 12), width=5)
    for x, a in ((8, 60), (22, 240))])
icon('zero_gravity', (44, 20, 44), (240, 150, 210), lambda g: (
    g.rectangle([22, 14, 42, 34], fill=(240, 160, 215)), [g.line([x, 54, x, 42], fill=(255, 225, 245), width=3) for x in (20, 32, 44)]))
icon('erasure', (26, 8, 8), (220, 40, 40), lambda g: (
    g.ellipse([8, 20, 56, 44], fill=(235, 225, 225)), g.ellipse([23, 23, 41, 41], fill=(200, 30, 30)),
    g.ellipse([29, 29, 35, 35], fill=(20, 0, 0))))
icon('decay', (48, 40, 38), (150, 120, 110), lambda g: [g.line([32, 32, 32 + 26 * math.cos(a), 32 + 26 * math.sin(a),
    32 + 30 * math.cos(a + .35), 32 + 30 * math.sin(a + .35)], fill=(20, 10, 10), width=3) for a in (0, 1.1, 2.3, 3.4, 4.3, 5.4)])
icon('warp_gate', (14, 8, 30), (130, 80, 220), lambda g: (
    g.ellipse([8, 12, 32, 52], outline=(170, 110, 250), width=5), g.ellipse([34, 12, 58, 52], outline=(90, 60, 180), width=5)))
icon('permeation', (40, 40, 20), (245, 225, 120), lambda g: (
    g.rectangle([28, 6, 40, 58], fill=(120, 110, 90)), g.line([8, 32, 52, 32], fill=(255, 245, 170), width=5),
    g.polygon([(46, 22), (58, 32), (46, 42)], fill=(255, 245, 170))))
icon('rewind', (10, 30, 44), (90, 200, 240), lambda g: (
    g.arc([13, 13, 51, 51], 200, 520, fill=(190, 240, 255), width=5), g.polygon([(8, 20), (24, 18), (14, 34)], fill=(190, 240, 255)),
    g.line([32, 32, 32, 20], fill=(255, 255, 210), width=3), g.line([32, 32, 42, 36], fill=(255, 255, 210), width=3)))
icon('double_self', (30, 30, 36), (180, 180, 200), lambda g: [(g.ellipse([x, 12, x + 16, 28], fill=c),
    g.rectangle([x - 2, 30, x + 18, 54], fill=c)) for x, c in ((14, (120, 120, 150)), (32, (215, 215, 235)))])

BOLT = [(36, 6), (16, 36), (30, 36), (26, 58), (48, 26), (34, 26)]
icon('railgun', (20, 14, 40), (250, 170, 60), lambda g: (
    g.line([4, 46, 60, 18], fill=(255, 150, 40), width=11), g.line([4, 46, 60, 18], fill=(255, 245, 200), width=4),
    g.ellipse([40, 16, 58, 34], fill=(240, 200, 70), outline=(255, 240, 160))))
icon('spark_spear', (10, 20, 44), (110, 190, 255), lambda g: g.polygon(BOLT, fill=(170, 225, 255), outline=(60, 130, 255)))
icon('iron_sand_sword', (34, 34, 40), (130, 130, 150), lambda g: (
    g.polygon([(50, 8), (56, 14), (26, 46), (18, 38)], fill=(20, 20, 26), outline=(170, 170, 190)),
    g.line([12, 40, 24, 52], fill=(200, 200, 210), width=4), g.line([18, 46, 8, 56], fill=(120, 90, 60), width=5)))
icon('thunderfall', (30, 30, 52), (255, 230, 90), lambda g: (
    g.ellipse([8, 6, 56, 26], fill=(90, 90, 120)), g.polygon([(34, 22), (20, 44), (30, 44), (26, 60), (46, 36), (35, 36), (42, 22)], fill=(255, 235, 100))))
icon('em_radar', (8, 34, 34), (90, 230, 210), lambda g: (
    [g.ellipse([32 - r, 32 - r, 32 + r, 32 + r], outline=(120, 240, 220), width=3) for r in (10, 18, 26)],
    g.ellipse([28, 28, 36, 36], fill=(230, 255, 250))))

R = (200, 20, 40)
icon('blood_mold', (30, 6, 10), (230, 60, 70), lambda g: (g.polygon([(32, 6), (50, 34), (44, 52), (32, 58), (20, 52), (14, 34)], fill=R, outline=(255, 150, 150)), g.ellipse([24, 28, 32, 40], fill=(255, 140, 150))))
icon('blood_fist', (30, 6, 10), (230, 60, 70), lambda g: (g.rounded_rectangle([14, 20, 50, 50], 8, fill=R, outline=(255, 150, 150)), [g.line([x, 20, x, 32], fill=(110, 5, 20), width=3) for x in (23, 32, 41)]))
icon('blood_armor', (30, 6, 10), (230, 60, 70), lambda g: g.polygon([(10, 12), (54, 12), (54, 34), (32, 58), (10, 34)], fill=R, outline=(255, 150, 150)))
icon('blood_lance', (30, 6, 10), (230, 60, 70), lambda g: (g.line([6, 58, 50, 14], fill=(110, 5, 20), width=6), g.polygon([(44, 6), (60, 4), (58, 20), (50, 18)], fill=R, outline=(255, 150, 150))))
icon('flower_shield', (30, 6, 20), (240, 120, 160), lambda g: ([g.ellipse([32 + 14 * math.cos(a) - 9, 32 + 14 * math.sin(a) - 9, 32 + 14 * math.cos(a) + 9, 32 + 14 * math.sin(a) + 9], fill=(235, 70, 110)) for a in (0, 1.256, 2.513, 3.77, 5.026)], g.ellipse([26, 26, 38, 38], fill=(255, 220, 120))))
icon('curse_blood', (20, 6, 24), (170, 70, 220), lambda g: (g.ellipse([14, 12, 50, 52], fill=R), g.line([22, 24, 42, 44], fill=(20, 0, 30), width=5), g.line([42, 24, 22, 44], fill=(20, 0, 30), width=5)))
icon('hate_light', (10, 6, 10), (230, 60, 70), lambda g: (g.ellipse([8, 8, 56, 56], fill=(255, 235, 150)), g.ellipse([16, 16, 48, 48], fill=(60, 4, 10)), g.ellipse([26, 26, 38, 38], fill=R)))
icon('blood_slash', (30, 6, 10), (230, 60, 70), lambda g: [g.arc([x, 8, x + 40, 56], 250, 350, fill=c, width=5) for x, c in ((6, R), (14, (255, 120, 130)), (22, (110, 5, 20)))])
