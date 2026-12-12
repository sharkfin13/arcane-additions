"""Spell icon of Soundless Veil: a speaker with a slash through it and a calm ring around it."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (170, 150, 230)
im = Image.new('RGBA', (64, 64), (22, 18, 38, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# the veil: a ring
g.ellipse([6, 6, 57, 57], outline=(120, 100, 190, 255), width=2)
# speaker
g.rectangle([14, 25, 24, 39], fill=(230, 226, 240))
g.polygon([(24, 25), (36, 15), (36, 49), (24, 39)], fill=(230, 226, 240))
# sound waves
for r in (6, 11):
    g.arc([34 - r + 6, 32 - r - 4, 34 + r + 6, 32 + r + 4], -50, 50, fill=(150, 130, 210), width=2)
# the slash
g.line([12, 52, 52, 12], fill=(255, 90, 110), width=5)
im.save(d + 'soundless_veil.png')
