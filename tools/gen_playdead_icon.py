"""Spell icon of Play Dead: a skull with crossed-out eyes and a few Z's."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (210, 190, 230)
im = Image.new('RGBA', (64, 64), (30, 18, 30, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# skull
g.ellipse([14, 12, 50, 44], fill=(236, 230, 214))
g.rectangle([22, 36, 42, 52], fill=(236, 230, 214))
for x in (26, 32, 38):
    g.line([x, 44, x, 52], fill=(120, 110, 100), width=1)
# crossed-out eyes
for ex in (24, 40):
    g.line([ex - 4, 24, ex + 4, 32], fill=(60, 30, 60), width=3)
    g.line([ex - 4, 32, ex + 4, 24], fill=(60, 30, 60), width=3)
# nose
g.polygon([(32, 34), (29, 40), (35, 40)], fill=(90, 70, 80))
# Z Z Z
for (x, y, s) in ((46, 6, 6), (52, 14, 5)):
    g.line([x, y, x + s, y], fill=(150, 220, 255), width=2)
    g.line([x + s, y, x, y + s], fill=(150, 220, 255), width=2)
    g.line([x, y + s, x + s, y + s], fill=(150, 220, 255), width=2)
im.save(d + 'play_dead.png')
