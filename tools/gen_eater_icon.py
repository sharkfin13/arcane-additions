"""Spell icon of the Trait Eater: an open jaw biting a glowing orb."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
im = Image.new('RGBA', (64, 64), (34, 10, 16, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=(200, 60, 70, 255), width=3)
g.ellipse([23, 23, 41, 41], fill=(120, 230, 200), outline=(220, 255, 245))
g.ellipse([28, 27, 33, 32], fill=(230, 255, 250))
upper = [(8, 26), (14, 12), (20, 24), (26, 10), (32, 22), (38, 10), (44, 24), (50, 12), (56, 26)]
g.polygon(upper + [(56, 30), (8, 30)], fill=(235, 225, 215), outline=(90, 40, 40))
lower = [(8, 38), (14, 52), (20, 40), (26, 54), (32, 42), (38, 54), (44, 40), (50, 52), (56, 38)]
g.polygon(lower + [(56, 34), (8, 34)], fill=(235, 225, 215), outline=(90, 40, 40))
im.save(d + 'trait_eater.png')
