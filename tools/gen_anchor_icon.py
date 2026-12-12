"""Spell icon of Chrono Anchor: a clock face whose hand runs backwards, with a small anchor below."""
from PIL import Image, ImageDraw
import math, os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (190, 170, 255)
im = Image.new('RGBA', (64, 64), (26, 20, 46, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
cx, cy, r = 32, 28, 18
g.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(46, 36, 84), outline=(150, 230, 255, 255), width=3)
for k in range(12):
    a = k / 12 * math.tau
    g.line([cx + math.sin(a) * (r - 5), cy - math.cos(a) * (r - 5), cx + math.sin(a) * (r - 2), cy - math.cos(a) * (r - 2)], fill=(210, 240, 255), width=1)
# hands
g.line([cx, cy, cx, cy - 12], fill=(255, 255, 255), width=2)
g.line([cx, cy, cx - 8, cy + 4], fill=(255, 200, 90), width=2)
g.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(255, 255, 255))
# arrow that runs counter-clockwise along the top-left of the dial
g.arc([cx - r - 4, cy - r - 4, cx + r + 4, cy + r + 4], 200, 285, fill=(255, 130, 220), width=3)
g.polygon([(cx - 12, cy - r - 8), (cx - 3, cy - r - 8), (cx - 5, cy - r + 0)], fill=(255, 130, 220))
# anchor
ax, ay = 32, 56
g.line([ax, 47, ax, ay], fill=(150, 230, 255), width=2)
g.arc([ax - 8, ay - 8, ax + 8, ay + 4], 10, 170, fill=(150, 230, 255), width=2)
g.line([ax - 4, 50, ax + 4, 50], fill=(150, 230, 255), width=2)
im.save(d + 'chrono_anchor.png')
