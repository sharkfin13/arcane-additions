"""Spell icon of Time Stop: a clock face stopped with a pause mark, in a gold frame."""
from PIL import Image, ImageDraw
import math
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

gold = (240, 200, 90)
im = Image.new('RGBA', (64, 64), (14, 20, 44, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=gold + (255,), width=3)
cx, cy, r = 32, 32, 21
g.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(150, 220, 255), width=3)
for i in range(12):
    a = math.radians(i * 30 - 90)
    r1 = r - (6 if i % 3 == 0 else 3)
    g.line([cx + math.cos(a) * r1, cy + math.sin(a) * r1, cx + math.cos(a) * (r - 2), cy + math.sin(a) * (r - 2)],
           fill=(190, 235, 255), width=2)
# hands frozen at 12:00 and 3:00... then a pause mark on top
g.line([cx, cy, cx, cy - 14], fill=gold, width=3)
g.line([cx, cy, cx + 10, cy], fill=gold, width=3)
g.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=gold)
g.rectangle([cx - 9, cy + 6, cx - 4, cy + 17], fill=(255, 255, 255))
g.rectangle([cx + 4, cy + 6, cx + 9, cy + 17], fill=(255, 255, 255))
for x, y in [(9, 10), (54, 11), (10, 54), (54, 53)]:
    g.line([x - 2, y, x + 2, y], fill=(200, 235, 255), width=1)
    g.line([x, y - 2, x, y + 2], fill=(200, 235, 255), width=1)
im.save(d + 'time_stop.png')
