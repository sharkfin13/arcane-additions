"""Spell icon of Amanojaku: two arrows chasing each other in a circle (up and down swapped), in a violet frame."""
from PIL import Image, ImageDraw
import math
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (200, 120, 230)
im = Image.new('RGBA', (64, 64), (30, 14, 38, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
cx, cy, r = 32, 32, 17
# the green (raised) half turns into the red (lowered) half and the other way round
g.arc([cx - r, cy - r, cx + r, cy + r], 200, 340, fill=(110, 220, 130), width=5)
g.arc([cx - r, cy - r, cx + r, cy + r], 20, 160, fill=(235, 90, 110), width=5)
# arrow heads at the ends of the two halves
a = math.radians(340)
tx, ty = cx + r * math.cos(a), cy + r * math.sin(a)
g.polygon([(tx + 9, ty - 1), (tx - 3, ty - 9), (tx - 5, ty + 5)], fill=(110, 220, 130))
a = math.radians(160)
tx, ty = cx + r * math.cos(a), cy + r * math.sin(a)
g.polygon([(tx - 9, ty + 1), (tx + 3, ty + 9), (tx + 5, ty - 5)], fill=(235, 90, 110))
# a plus above and a minus below, swapped sides
g.line([cx - 5, cy - 4, cx + 5, cy - 4], fill=(110, 220, 130), width=3)
g.line([cx, cy - 9, cx, cy + 1], fill=(110, 220, 130), width=3)
g.line([cx - 5, cy + 6, cx + 5, cy + 6], fill=(235, 90, 110), width=3)
for x, y in [(9, 11), (54, 12), (10, 53), (54, 52)]:
    g.line([x - 2, y, x + 2, y], fill=(225, 190, 245), width=1)
    g.line([x, y - 2, x, y + 2], fill=(225, 190, 245), width=1)
im.save(d + 'amanojaku.png')
