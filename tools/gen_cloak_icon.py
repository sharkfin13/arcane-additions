"""Spell icon of Soundless Cloak: a hooded cloak with a muted speaker on its chest."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (170, 150, 230)
im = Image.new('RGBA', (64, 64), (22, 18, 38, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# the cloak: a hood on top and a wide body that flares at the bottom
g.polygon([(32, 7), (44, 17), (46, 26), (18, 26), (20, 17)], fill=(90, 70, 160))
g.ellipse([25, 14, 39, 28], fill=(22, 18, 38))
g.polygon([(18, 26), (46, 26), (54, 57), (10, 57)], fill=(112, 90, 190))
g.polygon([(32, 26), (46, 26), (54, 57), (32, 57)], fill=(98, 78, 172))
g.line([32, 28, 32, 56], fill=(70, 52, 135), width=2)
# a small speaker on the chest, crossed out
g.rectangle([24, 36, 28, 43], fill=(235, 230, 245))
g.polygon([(28, 36), (34, 31), (34, 48), (28, 43)], fill=(235, 230, 245))
g.line([22, 49, 40, 30], fill=(255, 90, 110), width=3)
im.save(d + 'soundless_cloak.png')
