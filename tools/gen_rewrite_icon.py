"""Spell icon of Rewrite: an open purple book with a circling arrow above it."""
from PIL import Image, ImageDraw
import math
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (170, 110, 230)
im = Image.new('RGBA', (64, 64), (26, 16, 40, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# open book: two pages and a spine
g.polygon([(10, 34), (31, 38), (31, 56), (10, 52)], fill=(120, 70, 190))
g.polygon([(54, 34), (33, 38), (33, 56), (54, 52)], fill=(140, 90, 210))
g.polygon([(13, 37), (29, 40), (29, 53), (13, 50)], fill=(236, 226, 205))
g.polygon([(51, 37), (35, 40), (35, 53), (51, 50)], fill=(246, 238, 220))
g.rectangle([31, 38, 33, 56], fill=(80, 40, 140))
for i in range(3):
    g.line([16, 41 + i * 3, 27, 43 + i * 3], fill=(150, 120, 190), width=1)
    g.line([48, 41 + i * 3, 37, 43 + i * 3], fill=(150, 120, 190), width=1)
# circling arrow above the book (three quarters of a ring with an arrow head)
cx, cy, r = 32, 19, 11
g.arc([cx - r, cy - r, cx + r, cy + r], 40, 320, fill=(255, 215, 120), width=3)
a = math.radians(320)
tx, ty = cx + r * math.cos(a), cy + r * math.sin(a)
g.polygon([(tx + 1, ty - 7), (tx + 7, ty + 3), (tx - 5, ty + 2)], fill=(255, 215, 120))
# sparkles
for x, y in [(8, 12), (55, 10), (52, 26), (10, 28)]:
    g.line([x - 2, y, x + 2, y], fill=(220, 190, 255), width=1)
    g.line([x, y - 2, x, y + 2], fill=(220, 190, 255), width=1)
im.save(d + 'rewrite.png')
